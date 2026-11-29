#!/usr/bin/env python3
"""
IT 日语随身卡 — 离线大词库批量生成与全库质量门禁校验脚本（零第三方依赖，仅用 Python 3 标准库）

用法示例：
  1) 全量校验所有内置词库（主库 + assets/decks/*.json，跨包查重、场景白名单、假名纯度、简体字防漏、答案均衡）：
     python3 scripts/generate_offline_deck.py --validate-all-builtin

  2) 仅校验单个本地 JSON 词库文件（可选联动校验是否与内置库重词）：
     python3 scripts/generate_offline_deck.py --validate-only my_pack.json

  3) 批量生成新专题/扩展词库（按分类全量传入已有词条防撞词，支持断点续跑）：
     export GEMINI_API_KEY="你的_Gemini_API_Key"
     python3 scripts/generate_offline_deck.py --target 100 --model gemini-3.8-flash --output new_pack.json
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

# 四大主场景白名单（必须与 Android 端 OfflineCardRepository.matchesScenarioCategory 严格对应）
ALLOWED_CATEGORIES = (
    "仕様書読解",
    "コードコメント・設計書",
    "障害報告・原因分析",
    "Teams 仕様確認",
)

# 12 大日本 IT 职场细分主题，轮询均匀覆盖
TOPIC_MATRIX = [
    ("仕様書読解", "要件定義・条件分岐・境界値判定（〜以上/未満/に限り/を除く/原則/例外）"),
    ("仕様書読解", "画面仕様・入力バリデーション・権限・状態遷移（活性/非活性/必須/相関チェック）"),
    ("仕様書読解", "バッチ処理・帳票・CSV/外部IF連携・金額/端数/日時仕様"),
    ("コードコメント・設計書", "基本設計・詳細設計・アーキテクチャ・非機能要件（疎結合/冪等性/可用性/拡張性）"),
    ("コードコメント・設計書", "PR レビュー・リファクタリング・コード品質（責務/可読性/副作用/考慮漏れ/命名）"),
    ("コードコメント・設計書", "DB設計・SQL・トランザクション・排他制御・キャッシュ・性能チューニング"),
    ("障害報告・原因分析", "障害検知・一次回答・切り分け・ログ調査・再現手順・影響範囲特定"),
    ("障害報告・原因分析", "暫定対応・恒久対策・切り戻し・データリカバリ・再発防止策（ポストモーテム）"),
    ("障害報告・原因分析", "インフラ・クラウド運用・リリース・監視・リソース逼迫・ネットワーク/証明書障害"),
    ("Teams 仕様確認", "PM/SE との仕様確認・認識合わせ・すり合わせ・前提確認・曖昧仕様の言語化"),
    ("Teams 仕様確認", "進捗報告・スケジュール調整・前倒し/遅延相談・優先度調整・エスカレーション"),
    ("Teams 仕様確認", "QA/テスト・受入試験・保守運用・改修依頼・お客様向け丁寧表現とクッション言葉"),
]

REQUIRED_CARD_FIELDS = [
    "category",
    "target_term",
    "kana_reading",
    "meaning_cn",
    "example_sentence",
    "example_kana",
    "example_translation",
    "logic_breakdown",
    "quiz",
]

def _is_jis_safe_kanji(ch: str) -> bool:
    try:
        ch.encode("cp932")
        return True
    except UnicodeEncodeError:
        return False


# 绝大多数纯简体中文汉字无法编码为 Shift-JIS (cp932)，此检测对日语正字准确率极高且零误报！
CJK_KANJI_RE = re.compile(r"[\u4e00-\u9fff]")


def find_non_jp_kanji(text: str) -> list[str]:
    """检测日语文本中混入的非日语 Shift-JIS（常见为简体中文）汉字。"""
    bad: list[str] = []
    for ch in text:
        if "\u4e00" <= ch <= "\u9fff" and not _is_jis_safe_kanji(ch):
            if ch not in bad:
                bad.append(ch)
    return bad


def normalize_term(term: str) -> str:
    return re.sub(r"\s+", " ", term.strip()).lower()


def load_sample_provider_terms(repo_root: Path) -> set[str]:
    """扫描 SampleTestDataProvider.kt 中的示例词条，防止新扩充内置词库与示例卡重词。"""
    sample_file = repo_root / "app/src/main/java/com/example/data/SampleTestDataProvider.kt"
    if not sample_file.is_file():
        return set()
    content = sample_file.read_text(encoding="utf-8")
    terms: set[str] = set()
    for match in re.finditer(r'targetTerm\s*=\s*"([^"]+)"', content):
        terms.add(normalize_term(match.group(1)))
    return terms


def load_existing_builtin_cards_by_category(repo_root: Path) -> tuple[set[str], dict[str, list[str]]]:
    """扫描主词库与 assets/decks/*.json，返回全量归一化词条及按场景分组的原词列表。"""
    terms: set[str] = set()
    by_category: dict[str, list[str]] = {cat: [] for cat in ALLOWED_CATEGORIES}
    candidates = [repo_root / "app/src/main/assets/offline_it_jp_deck.json"]
    decks_dir = repo_root / "app/src/main/assets/decks"
    if decks_dir.is_dir():
        candidates.extend(sorted(decks_dir.glob("*.json")))

    for path in candidates:
        if not path.is_file():
            continue
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
            cards = data.get("cards", data) if isinstance(data, dict) else data
            if isinstance(cards, list):
                for item in cards:
                    if isinstance(item, dict):
                        t = str(item.get("target_term") or item.get("targetTerm") or "").strip()
                        cat = str(item.get("category") or "").strip()
                        if t:
                            key = normalize_term(t)
                            if key not in terms:
                                terms.add(key)
                                by_category.setdefault(cat, []).append(t)
        except Exception as exc:
            print(f"[warn] 读取内置词库 {path.name} 失败: {exc}", file=sys.stderr)
    return terms, by_category


def load_output_cards(output_path: Path) -> list[dict[str, Any]]:
    if not output_path.is_file():
        return []
    raw = json.loads(output_path.read_text(encoding="utf-8"))
    if isinstance(raw, dict):
        cards = raw.get("cards", [])
    elif isinstance(raw, list):
        cards = raw
    else:
        cards = []
    return [c for c in cards if isinstance(c, dict)]


def save_output_cards(output_path: Path, cards: list[dict[str, Any]], pack_name: str) -> None:
    payload = {
        "version": 1,
        "pack_name": pack_name,
        "exported_at": int(time.time() * 1000),
        "count": len(cards),
        "cards": cards,
    }
    output_path.parent.mkdir(parents=True, exist_ok=True)
    tmp = output_path.with_suffix(output_path.suffix + ".tmp")
    tmp.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    tmp.replace(output_path)


def validate_card(card: dict[str, Any], strict_quality: bool = True) -> tuple[bool, str]:
    for field in REQUIRED_CARD_FIELDS:
        if field not in card:
            return False, f"缺少字段 {field}"
        if field != "quiz" and not str(card[field]).strip():
            return False, f"字段 {field} 为空"

    cat = str(card["category"]).strip()
    if strict_quality and cat not in ALLOWED_CATEGORIES:
        return False, f"非法 category: {cat}"

    quiz = card.get("quiz")
    if not isinstance(quiz, dict):
        return False, "quiz 不是对象"
    options = quiz.get("options")
    if not isinstance(options, list) or len(options) != 3 or any(not str(x).strip() for x in options):
        return False, "quiz.options 必须包含 3 个非空选项"
    norm_opts = [re.sub(r"\s+", " ", str(x).strip()) for x in options]
    if strict_quality and len(set(norm_opts)) != 3:
        return False, "quiz.options 存在重复选项"
    correct_index = quiz.get("correct_index")
    if not isinstance(correct_index, int) or correct_index not in (0, 1, 2):
        return False, "quiz.correct_index 必须是 0/1/2"
    if not str(quiz.get("question", "")).strip() or not str(quiz.get("explanation", "")).strip():
        return False, "quiz.question 或 explanation 为空"

    if strict_quality:
        # 1) 假名读音纯度检查：不应混入汉字
        kana_reading = str(card["kana_reading"])
        example_kana = str(card["example_kana"])
        if CJK_KANJI_RE.search(kana_reading):
            return False, f"kana_reading 混入汉字: {kana_reading}"
        if CJK_KANJI_RE.search(example_kana):
            return False, f"example_kana 混入汉字: {example_kana}"

        # 2) 日语字段防简体中文误混检查
        bad_term = find_non_jp_kanji(str(card["target_term"]))
        if bad_term:
            return False, f"target_term 含非日语/简体汉字 {bad_term}: {card['target_term']}"
        bad_example = find_non_jp_kanji(str(card["example_sentence"]))
        if bad_example:
            return False, f"example_sentence 含非日语/简体汉字 {bad_example}: {card['example_sentence']}"

    return True, ""


def build_response_schema() -> dict[str, Any]:
    return {
        "type": "OBJECT",
        "properties": {
            "cards": {
                "type": "ARRAY",
                "items": {
                    "type": "OBJECT",
                    "properties": {
                        "category": {"type": "STRING"},
                        "target_term": {"type": "STRING"},
                        "kana_reading": {"type": "STRING"},
                        "meaning_cn": {"type": "STRING"},
                        "example_sentence": {"type": "STRING"},
                        "example_kana": {"type": "STRING"},
                        "example_translation": {"type": "STRING"},
                        "logic_breakdown": {"type": "STRING"},
                        "quiz": {
                            "type": "OBJECT",
                            "properties": {
                                "question": {"type": "STRING"},
                                "options": {"type": "ARRAY", "items": {"type": "STRING"}},
                                "correct_index": {"type": "INTEGER"},
                                "explanation": {"type": "STRING"},
                            },
                            "required": ["question", "options", "correct_index", "explanation"],
                        },
                    },
                    "required": REQUIRED_CARD_FIELDS,
                },
            }
        },
        "required": ["cards"],
    }


def call_gemini_batch(
    api_key: str,
    model: str,
    category: str,
    subtopic: str,
    batch_size: int,
    avoid_terms: list[str],
) -> list[dict[str, Any]]:
    # 全量传入当前场景已有词条（单场景通常 <= 350 词），彻底杜绝撞词浪费额度
    avoid_sample = "、".join(avoid_terms) if avoid_terms else "无"
    prompt = f"""你是深耕日本 IT 现场（SIer / Web 后端 / 金融与企业系统开发）的资深双语技术导师，正在构建一份 N2–N1 级别的高质量「在日软件工程师 IT 日语离线词库」。

请严格按要求生成 {batch_size} 张全新的学习卡片：
1. 所属主场景标签（category 必须严格填写此值）：{category}
2. 本批聚焦细分主题：{subtopic}
3. 严禁与以下同场景已有词条重复或仅做微小变形：
   {avoid_sample}
4. 每张卡片的严格质量要求：
   - target_term：日本 IT 职场真实高频中高级词汇、专业术语、动词搭配或规格书语法表达（严禁混入简体中文）。
   - kana_reading：纯平假名/片假名准确读音（严禁含汉字，便于 TTS 朗读）。
   - meaning_cn：简洁精准的中文职场技术释义。
   - example_sentence：自然、真实的日本开发现场例句，且必须包含 target_term（严禁混入简体中文）。
   - example_kana：example_sentence 的完整纯假名读音（严禁含汉字）。
   - example_translation：自然中文翻译。
   - logic_breakdown：60~140 字干货剖析，讲清边界条件、自他动词区分、近义词辨析或华人工程师常见误区。
   - quiz：紧扣实战场景的 3 选 1 题目，3 个选项互不重复，correct_index 在 0/1/2 之间均匀随机分布，附简明 explanation。
5. 严格输出合法 JSON（顶层对象包含 cards 数组，长度严格为 {batch_size}）。"""

    body = {
        "contents": [{"role": "user", "parts": [{"text": prompt}]}],
        "generationConfig": {
            "responseMimeType": "application/json",
            "responseSchema": build_response_schema(),
            "temperature": 0.75,
        },
    }

    url = (
        f"https://generativelanguage.googleapis.com/v1beta/models/"
        f"{urllib.parse.quote(model, safe='')}:generateContent"
    )
    req = urllib.request.Request(
        url=url,
        data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
        headers={
            "Content-Type": "application/json; charset=utf-8",
            "Accept": "application/json",
            "x-goog-api-key": api_key,
        },
        method="POST",
    )

    with urllib.request.urlopen(req, timeout=120) as resp:
        resp_data = json.loads(resp.read().decode("utf-8"))

    parts = resp_data["candidates"][0]["content"]["parts"]
    text = "\n".join(p.get("text", "") for p in parts if p.get("text")).strip()
    text = re.sub(r"^```(?:json)?\s*", "", text)
    text = re.sub(r"\s*```$", "", text)
    parsed = json.loads(text)
    cards = parsed.get("cards", []) if isinstance(parsed, dict) else parsed
    return [c for c in cards if isinstance(c, dict)]


def run_validate_only(path: Path) -> int:
    if not path.is_file():
        print(f"错误：文件不存在 -> {path}", file=sys.stderr)
        return 1
    cards = load_output_cards(path)
    seen: set[str] = set()
    dup_count = 0
    invalid_count = 0
    categories: dict[str, int] = {}
    quiz_index_dist: dict[int, int] = {0: 0, 1: 0, 2: 0}

    for idx, card in enumerate(cards):
        ok, err = validate_card(card, strict_quality=True)
        if not ok:
            invalid_count += 1
            print(f"  [无效 #{idx + 1}] {card.get('target_term', '?')}: {err}")
            continue
        key = normalize_term(card["target_term"])
        if key in seen:
            dup_count += 1
            print(f"  [重复 #{idx + 1}] {card['target_term']}")
        else:
            seen.add(key)
            cat = card["category"]
            categories[cat] = categories.get(cat, 0) + 1
            qi = card["quiz"]["correct_index"]
            quiz_index_dist[qi] = quiz_index_dist.get(qi, 0) + 1

    print(f"\n校验完成：{path}")
    print(f"  总条数：{len(cards)} | 有效唯一：{len(seen)} | 重复：{dup_count} | 格式/质量异常：{invalid_count}")
    print(f"  自测答案索引分布：0 -> {quiz_index_dist[0]} | 1 -> {quiz_index_dist[1]} | 2 -> {quiz_index_dist[2]}")
    for cat, count in sorted(categories.items(), key=lambda kv: -kv[1]):
        print(f"  - {cat}: {count} 张")
    return 0 if invalid_count == 0 and dup_count == 0 else 2


def run_validate_all_builtin(repo_root: Path) -> int:
    """全量校验主内置词库 + assets/decks/*.json，涵盖跨包去重、质量门禁、场景分布与示例卡冲突检测。"""
    deck_files = [repo_root / "app/src/main/assets/offline_it_jp_deck.json"]
    decks_dir = repo_root / "app/src/main/assets/decks"
    if decks_dir.is_dir():
        deck_files.extend(sorted(decks_dir.glob("*.json")))

    sample_terms = load_sample_provider_terms(repo_root)
    seen_terms: dict[str, str] = {}
    total_raw = 0
    dup_count = 0
    invalid_count = 0
    sample_collisions: list[tuple[str, str]] = []
    categories: dict[str, int] = {cat: 0 for cat in ALLOWED_CATEGORIES}
    quiz_index_dist: dict[int, int] = {0: 0, 1: 0, 2: 0}

    print("开始全量校验内置词库：")
    for path in deck_files:
        if not path.is_file():
            continue
        cards = load_output_cards(path)
        pack_valid = 0
        pack_issues = 0
        is_legacy_pack = path.name in (
            "offline_it_jp_deck.json",
            "core_it_jp_expansion_40.json",
            "it_jp_master_expansion_489.json",
        )
        for idx, card in enumerate(cards):
            total_raw += 1
            ok, err = validate_card(card, strict_quality=True)
            if not ok:
                invalid_count += 1
                pack_issues += 1
                print(f"  [异常] {path.name} #{idx + 1} ({card.get('target_term', '?')}): {err}")
                continue
            key = normalize_term(card["target_term"])
            if key in seen_terms:
                dup_count += 1
                pack_issues += 1
                print(f"  [跨包重复] {path.name} #{idx + 1}: {card['target_term']}（已存在于 {seen_terms[key]}）")
                continue
            seen_terms[key] = path.name
            if not is_legacy_pack and key in sample_terms:
                sample_collisions.append((path.name, card["target_term"]))
            pack_valid += 1
            cat = card["category"]
            categories[cat] = categories.get(cat, 0) + 1
            qi = card["quiz"]["correct_index"]
            quiz_index_dist[qi] = quiz_index_dist.get(qi, 0) + 1

        status = "OK" if pack_issues == 0 else f"ISSUES({pack_issues})"
        print(f"  - {path.name}: {pack_valid}/{len(cards)} [{status}]")

    print("\n全库汇总：")
    print(f"  总读取：{total_raw} | 有效唯一：{len(seen_terms)} | 重复：{dup_count} | 质量异常：{invalid_count}")
    print(f"  自测答案分布：0 -> {quiz_index_dist[0]} | 1 -> {quiz_index_dist[1]} | 2 -> {quiz_index_dist[2]}")
    print("  四大场景分布：")
    for cat, count in sorted(categories.items(), key=lambda kv: -kv[1]):
        pct = (count / len(seen_terms) * 100.0) if seen_terms else 0.0
        print(f"    - {cat}: {count} 张 ({pct:.1f}%)")

    if sample_collisions:
        print(f"\n  [警告] 新增专题包与 SampleTestDataProvider 撞词 {len(sample_collisions)} 条：")
        for fname, term in sample_collisions:
            print(f"    - {fname}: {term}")

    return 0 if invalid_count == 0 and dup_count == 0 and not sample_collisions else 2


def rebalance_pack_quizzes(path: Path) -> int:
    cards = load_output_cards(path)
    if not cards:
        print(f"错误：未读取到有效卡片 -> {path}", file=sys.stderr)
        return 1
    changed = 0
    for idx, card in enumerate(cards):
        quiz = card.get("quiz")
        if not isinstance(quiz, dict):
            continue
        options = quiz.get("options")
        cur_idx = quiz.get("correct_index")
        if not isinstance(options, list) or len(options) != 3 or cur_idx not in (0, 1, 2):
            continue
        target_idx = idx % 3
        if cur_idx != target_idx:
            new_options = list(options)
            new_options[cur_idx], new_options[target_idx] = new_options[target_idx], new_options[cur_idx]
            quiz["options"] = new_options
            quiz["correct_index"] = target_idx
            changed += 1
    save_output_cards(path, cards, path.stem)
    print(f"已均衡重排 {path.name}: 共 {len(cards)} 张，调整 {changed} 道题的选项顺序")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="IT 日语随身卡 离线大词库批量生成与全库质量门禁工具")
    parser.add_argument("--target", type=int, default=500, help="目标词卡总数（默认 500）")
    parser.add_argument("--batch-size", type=int, default=20, help="每批生成张数（默认 20，建议 15~25）")
    parser.add_argument("--model", type=str, default="gemini-3.8-flash", help="Gemini 模型 ID")
    parser.add_argument("--output", type=str, default="offline_500_it_jp_deck.json", help="输出 JSON 文件路径")
    parser.add_argument("--api-key", type=str, default=os.environ.get("GEMINI_API_KEY", ""), help="Gemini API Key（也可通过 GEMINI_API_KEY 环境变量提供）")
    parser.add_argument("--delay", type=float, default=2.0, help="每批之间等待秒数（默认 2.0s，防限流）")
    parser.add_argument("--validate-only", type=str, default="", help="仅校验指定 JSON 文件，不调用 API")
    parser.add_argument("--validate-all-builtin", action="store_true", help="全量校验所有内置词库（主库 + assets/decks/*.json）")
    parser.add_argument("--rebalance-quizzes", nargs="+", default=[], help="按 0/1/2 均衡轮换指定词库包的自测选项位置")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent

    if args.rebalance_quizzes:
        rc = 0
        for p in args.rebalance_quizzes:
            rc = max(rc, rebalance_pack_quizzes(Path(p)))
        return rc

    if args.validate_all_builtin:
        return run_validate_all_builtin(repo_root)

    if args.validate_only:
        return run_validate_only(Path(args.validate_only))

    api_key = args.api_key.strip()
    if not api_key:
        print("错误：请通过 --api-key 或环境变量 GEMINI_API_KEY 提供你的 Gemini API Key。", file=sys.stderr)
        return 1

    output_path = Path(args.output)
    builtin_terms, builtin_by_category = load_existing_builtin_cards_by_category(repo_root)
    sample_terms = load_sample_provider_terms(repo_root)
    collected_cards = load_output_cards(output_path)

    seen_terms: set[str] = set(builtin_terms) | set(sample_terms)
    deduped_existing: list[dict[str, Any]] = []
    for card in collected_cards:
        ok, _ = validate_card(card, strict_quality=True)
        if not ok:
            continue
        key = normalize_term(card["target_term"])
        if key not in seen_terms:
            seen_terms.add(key)
            deduped_existing.append(card)
    collected_cards = deduped_existing

    print(f"内置词库及示例卡已排除 {len(builtin_terms) + len(sample_terms)} 条；当前断点已有 {len(collected_cards)} 条；目标 {args.target} 条。")

    topic_cursor = len(collected_cards) // max(args.batch_size, 1)
    consecutive_failures = 0

    while len(collected_cards) < args.target:
        remaining = args.target - len(collected_cards)
        batch_n = min(args.batch_size, remaining)
        category, subtopic = TOPIC_MATRIX[topic_cursor % len(TOPIC_MATRIX)]
        topic_cursor += 1

        category_avoid = list(builtin_by_category.get(category, [])) + [
            c["target_term"] for c in collected_cards if c.get("category") == category
        ]

        print(f"[{len(collected_cards)}/{args.target}] 正在生成 {batch_n} 张 -> {category} | {subtopic} ...")
        try:
            raw_batch = call_gemini_batch(
                api_key=api_key,
                model=args.model,
                category=category,
                subtopic=subtopic,
                batch_size=batch_n,
                avoid_terms=category_avoid,
            )
            added = 0
            for card in raw_batch:
                ok, _ = validate_card(card, strict_quality=True)
                if not ok:
                    continue
                key = normalize_term(card["target_term"])
                if key in seen_terms:
                    continue
                seen_terms.add(key)
                collected_cards.append(card)
                added += 1

            save_output_cards(output_path, collected_cards, output_path.stem)
            consecutive_failures = 0
            print(f"  ✓ 本批新增 {added} 张（累计 {len(collected_cards)}/{args.target}），已安全落盘至 {output_path}")
        except urllib.error.HTTPError as exc:
            consecutive_failures += 1
            err_body = exc.read().decode("utf-8", errors="replace")[:200]
            print(f"  ✗ HTTP {exc.code}: {err_body}", file=sys.stderr)
            if exc.code == 429:
                wait_sec = min(30, 5 * consecutive_failures)
                print(f"  触发限流，等待 {wait_sec}s 后重试...")
                time.sleep(wait_sec)
        except Exception as exc:
            consecutive_failures += 1
            print(f"  ✗ 本批失败: {exc}", file=sys.stderr)

        if consecutive_failures >= 5:
            print("连续失败 5 次，已保留当前进度并退出；可稍后重新运行命令断点续跑。", file=sys.stderr)
            return 1

        if len(collected_cards) < args.target and args.delay > 0:
            time.sleep(args.delay)

    print(f"\n🎉 全部完成！共生成 {len(collected_cards)} 张高质量 IT 日语卡片 -> {output_path}")
    print("现在可以将该 JSON 文件传到手机，在 App「设置 / 备份」->「导入离线词库包」一键导入离线学习！")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
