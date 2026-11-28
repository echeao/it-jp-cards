#!/usr/bin/env python3
"""
Automated Offline Bundled Japanese Audio Generator for「IT 日语随身卡」.

Collects all unique Japanese terms & example sentences from:
  - app/src/main/assets/offline_it_jp_deck.json
  - app/src/main/assets/decks/*.json (549 built-in cards)
  - app/src/main/java/com/example/data/SampleTestDataProvider.kt (16 sample cards)
  - Settings audition sentence

Synthesizes authentic human-like Tokyo Japanese audio via:
  1) Gemini Native Human TTS (`gemini-2.5-flash-preview-tts`, recommended, BYOK)
  2) Microsoft Edge Neural TTS (`ja-JP-NanamiNeural` / `ja-JP-KeitaNeural`, zero-key free via `edge-tts`)

Then post-processes with `ffmpeg` (silence trim + loudness norm + 28 kbps mono 24 kHz AAC `.m4a`)
and saves deterministic hash-named files directly into `app/src/main/assets/audio/b_<hash>.m4a`
matching `CloudJapaneseTtsClient.findBundledAsset()` 100% identically.

Usage:
  # Check coverage & exact clip count without making API calls:
  python3 scripts/generate_bundled_audio.py --verify-only

  # Generate with Gemini Native Human TTS (highest naturalness for IT kanji + English-JP):
  GEMINI_API_KEY="AIza..." python3 scripts/generate_bundled_audio.py --engine gemini --voice Kore --rpm 15

  # Generate for free with Microsoft Neural Japanese voice (requires `pip install edge-tts`):
  python3 scripts/generate_bundled_audio.py --engine edge --edge-voice ja-JP-NanamiNeural --workers 4
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import concurrent.futures
import glob
import hashlib
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Dict, List, Optional, Tuple

PROJECT_ROOT = Path(__file__).resolve().parent.parent
PRIMARY_DECK = PROJECT_ROOT / "app/src/main/assets/offline_it_jp_deck.json"
EXPANSION_DECKS_GLOB = str(PROJECT_ROOT / "app/src/main/assets/decks/*.json")
SAMPLE_PROVIDER_KT = PROJECT_ROOT / "app/src/main/java/com/example/data/SampleTestDataProvider.kt"
DEFAULT_OUTPUT_DIR = PROJECT_ROOT / "app/src/main/assets/audio"
SETTINGS_SAMPLE_SENTENCE = "仕様書の前提条件を確認し、影響範囲を洗い出します。"

GEMINI_TTS_MODELS = [
    "gemini-2.5-flash-preview-tts",
    "gemini-2.5-flash-tts",
]
GEMINI_VOICES = ["Kore", "Aoede", "Zephyr", "Puck", "Charon"]
DEFAULT_EDGE_VOICE = "ja-JP-NanamiNeural"


def preprocess_for_natural_prosody(raw: str) -> str:
    """MUST match `JapaneseTtsManager.preprocessForNaturalProsody()` character-for-character."""
    text = (
        raw.replace("／", "、")
        .replace(" / ", "、")
        .replace("/", "、")
        .replace("・", "、")
    )
    return re.sub(r"\s+", " ", text).strip()


def bundled_hash_key(normalized_text: str) -> str:
    """MUST match `CloudJapaneseTtsClient.bundledHashKey()` character-for-character."""
    digest = hashlib.sha256(f"bundled|{normalized_text}".encode("utf-8")).digest()
    return digest[:16].hex()


def normalize_term_key(term: str) -> str:
    return re.sub(r"\s+", " ", term.strip()).lower()


def collect_target_texts(scope: str, include_samples: bool) -> List[Tuple[str, str]]:
    """
    Returns ordered list of `(normalized_text, label)` for every unique Japanese clip.
    """
    ordered: Dict[str, str] = {}

    def add_text(raw: str, label: str) -> None:
        norm = preprocess_for_natural_prosody(raw)
        if norm and norm not in ordered:
            ordered[norm] = label

    # 1. Settings audition sample sentence
    add_text(SETTINGS_SAMPLE_SENTENCE, "settings_audition")

    # 2. All built-in offline decks (mirroring OfflineCardRepository.loadBuiltInDeck)
    deck_files: List[Path] = []
    if PRIMARY_DECK.exists():
        deck_files.append(PRIMARY_DECK)
    for fp in sorted(glob.glob(EXPANSION_DECKS_GLOB)):
        deck_files.append(Path(fp))

    seen_terms = set()
    for fp in deck_files:
        with fp.open("r", encoding="utf-8") as f:
            payload = json.load(f)
        cards = payload["cards"] if isinstance(payload, dict) else payload
        for card in cards:
            term = str(card.get("target_term", "")).strip()
            sentence = str(card.get("example_sentence", "")).strip()
            if not term:
                continue
            key = normalize_term_key(term)
            if key in seen_terms:
                continue
            seen_terms.add(key)
            if scope in ("all", "terms"):
                add_text(term, f"term:{term}")
            if scope in ("all", "examples") and sentence:
                add_text(sentence, f"example:{term}")

    # 3. Built-in 16 sample test cards from SampleTestDataProvider.kt
    if include_samples and SAMPLE_PROVIDER_KT.exists():
        kt_source = SAMPLE_PROVIDER_KT.read_text(encoding="utf-8")
        if scope in ("all", "terms"):
            for m in re.finditer(r'targetTerm\s*=\s*"([^"]+)"', kt_source):
                add_text(m.group(1), f"sample_term:{m.group(1)}")
        if scope in ("all", "examples"):
            for m in re.finditer(r'exampleSentence\s*=\s*"([^"]+)"', kt_source):
                add_text(m.group(1), "sample_example")

    return list(ordered.items())


def wrap_pcm16_mono_to_wav(pcm_bytes: bytes, sample_rate: int = 24000) -> bytes:
    channels = 1
    bits_per_sample = 16
    byte_rate = sample_rate * channels * bits_per_sample // 8
    block_align = channels * bits_per_sample // 8
    header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF",
        len(pcm_bytes) + 36,
        b"WAVE",
        b"fmt ",
        16,
        1,
        channels,
        sample_rate,
        byte_rate,
        block_align,
        bits_per_sample,
        b"data",
        len(pcm_bytes),
    )
    return header + pcm_bytes


def parse_sample_rate(mime_type: str) -> int:
    m = re.search(r"rate=(\d+)", mime_type)
    if not m:
        return 24000
    rate = int(m.group(1))
    return max(8000, min(48000, rate))


def synthesize_gemini_wav(text: str, api_key: str, voice: str) -> bytes:
    prompt = (
        "以下の日本語を、日本のIT企業で働くネイティブスピーカーのように、"
        "自然な東京標準語のイントネーションと聞き取りやすい語感でそのまま一度だけ読み上げてください。"
        "前置きや補足は一切言わないでください。\n"
        f"{text}"
    )
    payload = {
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {
            "responseModalities": ["AUDIO"],
            "speechConfig": {
                "voiceConfig": {
                    "prebuiltVoiceConfig": {"voiceName": voice},
                }
            },
        },
    }
    body_bytes = json.dumps(payload, ensure_ascii=False).encode("utf-8")

    last_err: Optional[Exception] = None
    for model in GEMINI_TTS_MODELS:
        url = (
            f"https://generativelanguage.googleapis.com/v1beta/models/"
            f"{urllib.parse.quote(model, safe='')}:generateContent?key={urllib.parse.quote(api_key, safe='')}"
        )
        req = urllib.request.Request(
            url,
            data=body_bytes,
            headers={"Content-Type": "application/json; charset=UTF-8"},
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=35) as resp:
                raw_json = resp.read().decode("utf-8")
            root = json.loads(raw_json)
            parts = root["candidates"][0]["content"]["parts"]
            for part in parts:
                inline = part.get("inlineData")
                if not inline or not inline.get("data"):
                    continue
                raw_audio = base64.b64decode(inline["data"])
                mime = str(inline.get("mimeType", "")).lower()
                if raw_audio[:4] == b"RIFF" or "wav" in mime:
                    return raw_audio
                return wrap_pcm16_mono_to_wav(raw_audio, parse_sample_rate(mime))
            raise RuntimeError("Gemini TTS response contained no inlineData audio")
        except urllib.error.HTTPError as e:
            err_body = ""
            try:
                err_body = e.read().decode("utf-8", errors="ignore")[:300]
            except Exception:
                pass
            last_err = RuntimeError(f"HTTP {e.code}: {err_body}")
            if e.code == 429:
                raise last_err
        except Exception as e:
            last_err = e

    raise last_err or RuntimeError("Gemini TTS failed")


def synthesize_edge_mp3(text: str, edge_voice: str, dst_mp3: Path) -> None:
    try:
        import edge_tts  # type: ignore
    except ImportError as exc:
        raise RuntimeError(
            "未安装 edge-tts，请先运行 `pip install edge-tts` 或改用 `--engine gemini`"
        ) from exc

    async def _run() -> None:
        comm = edge_tts.Communicate(text=text, voice=edge_voice)
        await comm.save(str(dst_mp3))

    asyncio.run(_run())


def transcode_to_compact_m4a(src_audio: Path, dst_m4a: Path, bitrate: str = "28k") -> None:
    ffmpeg_bin = shutil.which("ffmpeg")
    if not ffmpeg_bin:
        raise RuntimeError("未找到 ffmpeg，请先安装 ffmpeg（macOS: brew install ffmpeg / Ubuntu: apt install ffmpeg）")

    tmp_out = dst_m4a.with_suffix(".tmp.m4a")
    cmd = [
        ffmpeg_bin,
        "-y",
        "-hide_banner",
        "-loglevel",
        "error",
        "-i",
        str(src_audio),
        "-af",
        "silenceremove=start_periods=1:start_silence=0.04:start_threshold=-48dB,dynaudnorm=f=150:g=11",
        "-ac",
        "1",
        "-ar",
        "24000",
        "-c:a",
        "aac",
        "-b:a",
        bitrate,
        "-movflags",
        "+faststart",
        str(tmp_out),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0 or not tmp_out.exists() or tmp_out.stat().st_size < 512:
        if tmp_out.exists():
            tmp_out.unlink()
        raise RuntimeError(f"ffmpeg 转码失败: {res.stderr.strip()}")
    tmp_out.replace(dst_m4a)


class RateLimiter:
    def __init__(self, rpm: float) -> None:
        self.min_interval = 60.0 / rpm if rpm > 0 else 0.0
        self._lock = threading.Lock()
        self._next_allowed = 0.0

    def wait(self) -> None:
        if self.min_interval <= 0:
            return
        with self._lock:
            now = time.monotonic()
            if now < self._next_allowed:
                sleep_for = self._next_allowed - now
                self._next_allowed += self.min_interval
            else:
                sleep_for = 0.0
                self._next_allowed = now + self.min_interval
        if sleep_for > 0:
            time.sleep(sleep_for)


def verify_directory(clips: List[Tuple[str, str]], output_dir: Path) -> int:
    existing = 0
    total_bytes = 0
    missing_examples: List[str] = []

    for norm_text, label in clips:
        key = bundled_hash_key(norm_text)
        found = None
        for ext in (".m4a", ".ogg", ".mp3", ".wav"):
            cand = output_dir / f"b_{key}{ext}"
            if cand.exists() and cand.stat().st_size > 512:
                found = cand
                break
        if found:
            existing += 1
            total_bytes += found.stat().st_size
        elif len(missing_examples) < 5:
            missing_examples.append(f"{label} -> b_{key}.m4a")

    total = len(clips)
    pct = (existing / total * 100.0) if total else 100.0
    mb = total_bytes / (1024 * 1024)
    print(f"离线语音包校验：{output_dir}")
    print(f"  目标音频总数：{total} 条 | 已就绪：{existing} 条 ({pct:.1f}%) | 缺失：{total - existing} 条")
    print(f"  当前占用体积：{mb:.2f} MB（预计全量 28kbps .m4a 约 10–13 MB）")
    if missing_examples:
        print("  缺失示例（前 5 条）：")
        for item in missing_examples:
            print(f"    - {item}")
    return 0 if existing == total else 1


def main() -> int:
    parser = argparse.ArgumentParser(
        description="批量自动化生成并压缩「IT 日语随身卡」内置离线真人日语语音包（assets/audio/）"
    )
    parser.add_argument(
        "--engine",
        choices=["gemini", "edge"],
        default="gemini",
        help="合成引擎：gemini（最高拟真，需 GEMINI_API_KEY）或 edge（免费微软神经日语，需 pip install edge-tts）",
    )
    parser.add_argument(
        "--voice",
        choices=GEMINI_VOICES,
        default="Kore",
        help="Gemini 真人音色（默认 Kore）",
    )
    parser.add_argument(
        "--edge-voice",
        default=DEFAULT_EDGE_VOICE,
        help=f"Edge Neural 日语音色（默认 {DEFAULT_EDGE_VOICE}，男声可用 ja-JP-KeitaNeural）",
    )
    parser.add_argument(
        "--scope",
        choices=["all", "terms", "examples"],
        default="all",
        help="打包范围：all（词条+例句，约 1131 条 ~12MB）、terms（仅词条，约 2MB）、examples（仅例句）",
    )
    parser.add_argument(
        "--no-samples",
        action="store_true",
        help="不额外生成 16 张示例测试卡的音频",
    )
    parser.add_argument(
        "--bitrate",
        default="28k",
        help="AAC 压缩码率（默认 28k，兼顾清晰度与体积）",
    )
    parser.add_argument(
        "--rpm",
        type=float,
        default=15.0,
        help="Gemini 引擎每分钟最大请求数（默认 15 RPM；免费层可调低至 8，付费层可调至 60+）",
    )
    parser.add_argument(
        "--workers",
        type=int,
        default=3,
        help="并发工作线程数（默认 3）",
    )
    parser.add_argument(
        "--max-retries",
        type=int,
        default=4,
        help="单条失败/限流最大重试次数（默认 4）",
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=0,
        help="仅生成前 N 条待生成音频（用于小批量试听验证，0 表示全量）",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=DEFAULT_OUTPUT_DIR,
        help=f"输出目录（默认 {DEFAULT_OUTPUT_DIR}）",
    )
    parser.add_argument(
        "--verify-only",
        action="store_true",
        help="仅统计覆盖率与体积，不发起任何网络合成请求",
    )

    args = parser.parse_args()
    clips = collect_target_texts(scope=args.scope, include_samples=not args.no_samples)

    if args.verify_only:
        return verify_directory(clips, args.output_dir)

    if not shutil.which("ffmpeg"):
        print("错误：未检测到 ffmpeg，请先安装 ffmpeg 后再执行。", file=sys.stderr)
        return 2

    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if args.engine == "gemini" and not api_key:
        print(
            "错误：使用 --engine gemini 需要设置环境变量 GEMINI_API_KEY。\n"
            "  示例：GEMINI_API_KEY='你的Key' python3 scripts/generate_bundled_audio.py\n"
            "  若希望零 Key 免费批量生成，可使用：`pip install edge-tts` 后运行 `--engine edge`。",
            file=sys.stderr,
        )
        return 2

    args.output_dir.mkdir(parents=True, exist_ok=True)

    pending: List[Tuple[str, str, Path]] = []
    already_done = 0
    for norm_text, label in clips:
        key = bundled_hash_key(norm_text)
        dst = args.output_dir / f"b_{key}.m4a"
        if dst.exists() and dst.stat().st_size > 512:
            already_done += 1
        else:
            pending.append((norm_text, label, dst))

    if args.limit > 0:
        pending = pending[: args.limit]

    print(
        f"准备生成离线真人语音包：引擎={args.engine} | 总目标={len(clips)} | "
        f"已完成={already_done} | 本次待生成={len(pending)} | 码率={args.bitrate}"
    )
    if not pending:
        verify_directory(clips, args.output_dir)
        return 0

    limiter = RateLimiter(args.rpm if args.engine == "gemini" else 0.0)
    progress_lock = threading.Lock()
    stats = {"ok": 0, "fail": 0}
    start_ts = time.monotonic()

    def process_one(item: Tuple[str, str, Path]) -> Optional[str]:
        norm_text, label, dst = item
        for attempt in range(1, args.max_retries + 1):
            try:
                limiter.wait()
                with tempfile.TemporaryDirectory() as tmpdir:
                    if args.engine == "gemini":
                        wav_bytes = synthesize_gemini_wav(norm_text, api_key, args.voice)
                        raw_path = Path(tmpdir) / "raw.wav"
                        raw_path.write_bytes(wav_bytes)
                    else:
                        raw_path = Path(tmpdir) / "raw.mp3"
                        synthesize_edge_mp3(norm_text, args.edge_voice, raw_path)
                    transcode_to_compact_m4a(raw_path, dst, bitrate=args.bitrate)

                with progress_lock:
                    stats["ok"] += 1
                    done_now = stats["ok"] + stats["fail"]
                    elapsed = max(0.1, time.monotonic() - start_ts)
                    rate = done_now / elapsed * 60.0
                    print(
                        f"[{done_now}/{len(pending)}] OK  {dst.name} ({dst.stat().st_size // 1024} KB) "
                        f"<- {label}  ({rate:.1f} 条/分)"
                    )
                return None
            except Exception as err:
                is_last = attempt == args.max_retries
                backoff = min(30.0, (2.2 ** attempt))
                if "429" in str(err):
                    backoff = min(60.0, 8.0 * attempt)
                if not is_last:
                    time.sleep(backoff)
                else:
                    with progress_lock:
                        stats["fail"] += 1
                        done_now = stats["ok"] + stats["fail"]
                        print(f"[{done_now}/{len(pending)}] FAIL {label}: {err}", file=sys.stderr)
                    return f"{label}: {err}"
        return None

    workers = max(1, min(args.workers, len(pending)))
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as executor:
        futures = [executor.submit(process_one, item) for item in pending]
        try:
            for fut in concurrent.futures.as_completed(futures):
                fut.result()
        except KeyboardInterrupt:
            print("\n检测到中断，已完成文件已自动保存，重新运行相同命令即可断点续跑。", file=sys.stderr)
            return 130

    print(f"\n本次执行完成：成功 {stats['ok']} 条，失败 {stats['fail']} 条。")
    verify_directory(clips, args.output_dir)
    return 0 if stats["fail"] == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
