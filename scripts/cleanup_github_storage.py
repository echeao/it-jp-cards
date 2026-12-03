#!/usr/bin/env python3
"""
GitHub Actions storage guardian for IT JP Cards.

Cleans up superseded/expired GitHub Actions caches and older workflow artifacts
using the official GitHub REST API (zero third-party dependencies).
Designed to keep repository storage well under GitHub Free limits:
  - Actions Cache limit: 10 GB / repo
  - Actions Artifacts limit: 500 MB / month
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
from typing import Any

API_BASE = "https://api.github.com"
API_VERSION = "2022-11-28"
BYTES_PER_MB = 1024 * 1024


def parse_iso8601(ts: str | None) -> datetime:
    if not ts:
        return datetime.fromtimestamp(0, tz=timezone.utc)
    normalized = ts.strip()
    if normalized.endswith("Z"):
        normalized = normalized[:-1] + "+00:00"
    try:
        dt = datetime.fromisoformat(normalized)
        return dt if dt.tzinfo is not None else dt.replace(tzinfo=timezone.utc)
    except ValueError:
        return datetime.fromtimestamp(0, tz=timezone.utc)


def format_bytes(num_bytes: int) -> str:
    if num_bytes < 1024:
        return f"{num_bytes} B"
    if num_bytes < BYTES_PER_MB:
        return f"{num_bytes / 1024:.1f} KB"
    if num_bytes < 1024 * BYTES_PER_MB:
        return f"{num_bytes / BYTES_PER_MB:.1f} MB"
    return f"{num_bytes / (1024 * BYTES_PER_MB):.2f} GB"


def is_default_branch_ref(ref: str | None, default_branch: str) -> bool:
    if not ref:
        return False
    allowed = {
        f"refs/heads/{default_branch}",
        "refs/heads/main",
        "refs/heads/master",
    }
    return ref in allowed


def select_artifacts_to_delete(
    artifacts: list[dict[str, Any]],
    keep_latest: int,
    max_age_days: int | None,
    now: datetime,
) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    """Return (to_delete, to_keep) among active (non-expired) artifacts."""
    active = [a for a in artifacts if not a.get("expired", False)]
    active.sort(
        key=lambda a: (parse_iso8601(a.get("created_at")), int(a.get("id", 0))),
        reverse=True,
    )

    keep_count = max(0, keep_latest)
    cutoff = now - timedelta(days=max_age_days) if max_age_days is not None and max_age_days >= 0 else None

    to_keep: list[dict[str, Any]] = []
    to_delete: list[dict[str, Any]] = []

    for idx, artifact in enumerate(active):
        created_at = parse_iso8601(artifact.get("created_at"))
        is_too_old = cutoff is not None and created_at < cutoff
        if idx < keep_count and not is_too_old:
            to_keep.append(artifact)
        else:
            to_delete.append(artifact)

    return to_delete, to_keep


def cache_key_family(key: str | None) -> str:
    """Group caches created by the same setup-gradle component so older revisions are pruned."""
    if not key:
        return "default"
    # setup-gradle v4 keys commonly look like:
    #   setup-gradle|Linux-X64|...|<hash>  or  gradle-home-v1|Linux-X64-...-<hash>
    if "|" in key:
        parts = key.split("|")
        # Keep the first two structural segments (component + OS/scope) as family
        return "|".join(parts[:2]) if len(parts) >= 2 else parts[0]
    parts = key.rsplit("-", 1)
    if len(parts) == 2 and len(parts[1]) >= 6:
        return parts[0]
    return key


def select_caches_to_delete(
    caches: list[dict[str, Any]],
    default_branch: str,
    keep_main_caches: int,
    max_age_days: int | None,
    max_total_bytes: int | None,
    purge_all: bool,
    now: datetime,
) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    """Return (to_delete, to_keep) for Actions caches."""
    sorted_caches = sorted(
        caches,
        key=lambda c: (
            parse_iso8601(c.get("last_accessed_at") or c.get("created_at")),
            parse_iso8601(c.get("created_at")),
            int(c.get("id", 0)),
        ),
        reverse=True,
    )

    if purge_all:
        return sorted_caches, []

    keep_limit = max(0, keep_main_caches)
    cutoff = now - timedelta(days=max_age_days) if max_age_days is not None and max_age_days >= 0 else None

    to_keep: list[dict[str, Any]] = []
    to_delete: list[dict[str, Any]] = []
    kept_per_family: dict[str, int] = {}
    kept_bytes = 0

    for cache in sorted_caches:
        ref = cache.get("ref")
        last_used = parse_iso8601(cache.get("last_accessed_at") or cache.get("created_at"))
        size_bytes = int(cache.get("size_in_bytes") or 0)
        family = cache_key_family(cache.get("key"))

        # Always prune non-default-branch caches and aged caches
        if not is_default_branch_ref(ref, default_branch):
            to_delete.append(cache)
            continue

        if cutoff is not None and last_used < cutoff:
            to_delete.append(cache)
            continue

        if kept_per_family.get(family, 0) >= keep_limit:
            to_delete.append(cache)
            continue

        # Enforce total size cap, while still keeping the single freshest cache if keep_limit >= 1
        # unless max_total_bytes == 0
        if max_total_bytes is not None:
            if max_total_bytes <= 0:
                to_delete.append(cache)
                continue
            if len(to_keep) > 0 and (kept_bytes + size_bytes) > max_total_bytes:
                to_delete.append(cache)
                continue

        to_keep.append(cache)
        kept_per_family[family] = kept_per_family.get(family, 0) + 1
        kept_bytes += size_bytes

    return to_delete, to_keep


class GitHubApiClient:
    def __init__(self, repo: str, token: str) -> None:
        self.repo = repo
        self.token = token

    def _request(self, method: str, path: str) -> tuple[int, Any]:
        url = f"{API_BASE}{path}"
        req = urllib.request.Request(
            url=url,
            method=method,
            headers={
                "Accept": "application/vnd.github+json",
                "Authorization": f"Bearer {self.token}",
                "X-GitHub-Api-Version": API_VERSION,
                "User-Agent": "it-jp-cards-storage-guardian",
            },
        )
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                body = resp.read().decode("utf-8")
                return resp.status, json.loads(body) if body else None
        except urllib.error.HTTPError as exc:
            if exc.code == 404 and method == "DELETE":
                return 404, None
            err_body = exc.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"GitHub API {method} {path} failed ({exc.code}): {err_body}") from exc

    def list_paginated(self, path: str, item_key: str) -> list[dict[str, Any]]:
        results: list[dict[str, Any]] = []
        page = 1
        while True:
            sep = "&" if "?" in path else "?"
            _, data = self._request("GET", f"{path}{sep}per_page=100&page={page}")
            if not isinstance(data, dict):
                break
            items = data.get(item_key, [])
            if not items:
                break
            results.extend(items)
            if len(items) < 100:
                break
            page += 1
        return results

    def list_caches(self) -> list[dict[str, Any]]:
        return self.list_paginated(f"/repos/{self.repo}/actions/caches", "actions_caches")

    def delete_cache(self, cache_id: int) -> bool:
        status, _ = self._request("DELETE", f"/repos/{self.repo}/actions/caches/{cache_id}")
        return status in (200, 204)

    def list_artifacts(self) -> list[dict[str, Any]]:
        return self.list_paginated(f"/repos/{self.repo}/actions/artifacts", "artifacts")

    def delete_artifact(self, artifact_id: int) -> bool:
        status, _ = self._request("DELETE", f"/repos/{self.repo}/actions/artifacts/{artifact_id}")
        return status in (200, 204)


def parse_non_negative_int(value: str, default: int) -> int:
    try:
        parsed = int(str(value).strip())
        return max(0, parsed)
    except (TypeError, ValueError):
        return default


def append_step_summary(markdown: str) -> None:
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if not summary_path:
        return
    with open(summary_path, "a", encoding="utf-8") as fh:
        fh.write(markdown)
        if not markdown.endswith("\n"):
            fh.write("\n")


def run_cleanup(args: argparse.Namespace) -> int:
    repo = args.repo or os.environ.get("GITHUB_REPOSITORY", "")
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN", "")
    if not repo or not token:
        print("Error: GITHUB_REPOSITORY and GITHUB_TOKEN must be set.", file=sys.stderr)
        return 1

    now = datetime.now(timezone.utc)
    client = GitHubApiClient(repo=repo, token=token)

    keep_artifacts = parse_non_negative_int(args.keep_latest_artifacts, 1)
    keep_main_caches = parse_non_negative_int(args.keep_main_caches, 1)
    max_cache_age_days = (
        parse_non_negative_int(args.max_cache_age_days, 7)
        if args.max_cache_age_days not in (None, "", "-1")
        else None
    )
    max_artifact_age_days = (
        parse_non_negative_int(args.max_artifact_age_days, 3)
        if args.max_artifact_age_days not in (None, "", "-1")
        else None
    )
    max_cache_bytes = (
        parse_non_negative_int(args.max_cache_mb, 1500) * BYTES_PER_MB
        if args.max_cache_mb not in (None, "", "-1")
        else None
    )

    caches = client.list_caches()
    artifacts = client.list_artifacts()
    active_artifacts = [a for a in artifacts if not a.get("expired", False)]

    caches_before_bytes = sum(int(c.get("size_in_bytes") or 0) for c in caches)
    artifacts_before_bytes = sum(int(a.get("size_in_bytes") or 0) for a in active_artifacts)

    caches_to_delete, caches_to_keep = select_caches_to_delete(
        caches=caches,
        default_branch=args.default_branch,
        keep_main_caches=keep_main_caches,
        max_age_days=max_cache_age_days,
        max_total_bytes=max_cache_bytes,
        purge_all=args.purge_all_caches,
        now=now,
    )
    artifacts_to_delete, artifacts_to_keep = select_artifacts_to_delete(
        artifacts=artifacts,
        keep_latest=keep_artifacts,
        max_age_days=max_artifact_age_days,
        now=now,
    )

    deleted_cache_count = 0
    deleted_cache_bytes = 0
    cache_errors = 0
    for cache in caches_to_delete:
        cid = int(cache["id"])
        size_b = int(cache.get("size_in_bytes") or 0)
        key = cache.get("key", "")
        if args.dry_run:
            print(f"[DRY-RUN] Would delete cache #{cid} ({format_bytes(size_b)}): {key}")
            deleted_cache_count += 1
            deleted_cache_bytes += size_b
            continue
        try:
            if client.delete_cache(cid):
                deleted_cache_count += 1
                deleted_cache_bytes += size_b
                print(f"Deleted cache #{cid} ({format_bytes(size_b)}): {key}")
        except Exception as exc:
            cache_errors += 1
            print(f"Warning: failed to delete cache #{cid}: {exc}", file=sys.stderr)

    deleted_artifact_count = 0
    deleted_artifact_bytes = 0
    artifact_errors = 0
    for artifact in artifacts_to_delete:
        aid = int(artifact["id"])
        size_b = int(artifact.get("size_in_bytes") or 0)
        name = artifact.get("name", "")
        if args.dry_run:
            print(f"[DRY-RUN] Would delete artifact #{aid} ({format_bytes(size_b)}): {name}")
            deleted_artifact_count += 1
            deleted_artifact_bytes += size_b
            continue
        try:
            if client.delete_artifact(aid):
                deleted_artifact_count += 1
                deleted_artifact_bytes += size_b
                print(f"Deleted artifact #{aid} ({format_bytes(size_b)}): {name}")
        except Exception as exc:
            artifact_errors += 1
            print(f"Warning: failed to delete artifact #{aid}: {exc}", file=sys.stderr)

    caches_after_bytes = max(0, caches_before_bytes - deleted_cache_bytes)
    artifacts_after_bytes = max(0, artifacts_before_bytes - deleted_artifact_bytes)
    mode_label = "演练模式 (Dry-Run)" if args.dry_run else ("全量清空缓存" if args.purge_all_caches else "自动精简清理")

    summary = f"""### 🧹 GitHub Actions 空间清理报告（{mode_label}）

| 存储类型 | 清理前 | 本次清理 | 清理后留存 | 免费限额参考 |
| --- | --- | --- | --- | --- |
| **Actions Cache** | {len(caches)} 项 · {format_bytes(caches_before_bytes)} | -{deleted_cache_count} 项 · -{format_bytes(deleted_cache_bytes)} | {len(caches_to_keep)} 项 · {format_bytes(caches_after_bytes)} | 10 GB / 仓库 |
| **Workflow Artifacts** | {len(active_artifacts)} 项 · {format_bytes(artifacts_before_bytes)} | -{deleted_artifact_count} 项 · -{format_bytes(deleted_artifact_bytes)} | {len(artifacts_to_keep)} 项 · {format_bytes(artifacts_after_bytes)} | 500 MB / 月 |

> 清理时间（UTC）：`{now.strftime('%Y-%m-%d %H:%M:%S')}` · 主分支热缓存保留上限：`{0 if args.purge_all_caches else keep_main_caches}` 份 · 产物保留上限：`{keep_artifacts}` 份
"""
    if cache_errors or artifact_errors:
        summary += f"\n> ⚠️ 部分条目跳过（缓存失败 {cache_errors} / 产物失败 {artifact_errors}），下次巡检将自动重试。\n"

    print(summary)
    append_step_summary(summary)
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Prune GitHub Actions caches and artifacts.")
    parser.add_argument("--repo", default="", help="owner/repo (defaults to GITHUB_REPOSITORY)")
    parser.add_argument("--default-branch", default="main", help="Primary branch name (default: main)")
    parser.add_argument("--keep-main-caches", default="1", help="Number of newest primary-branch caches to keep")
    parser.add_argument("--max-cache-age-days", default="7", help="Delete caches not accessed within N days (-1 to disable)")
    parser.add_argument("--max-cache-mb", default="1500", help="Soft cap for total retained cache size in MB")
    parser.add_argument("--keep-latest-artifacts", default="1", help="Number of newest active artifacts to keep")
    parser.add_argument("--max-artifact-age-days", default="-1", help="Delete artifacts older than N days (-1 to disable)")
    parser.add_argument("--purge-all-caches", action="store_true", help="Delete ALL Actions caches regardless of branch/age")
    parser.add_argument("--dry-run", action="store_true", help="Preview deletions without calling DELETE")
    return parser


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()
    return run_cleanup(args)


if __name__ == "__main__":
    raise SystemExit(main())
