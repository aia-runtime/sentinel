#!/usr/bin/env python3
"""
publish_apk.py — Updates `updates/manifest.json` with a signed Sentinel APK's metadata
(version_code, version_name, SHA-256, byte_size, release notes) and optionally uploads
the APK as a GitHub Release asset (`release-latest` or `experimental-latest`).

Usage:
    python3 scripts/publish_apk.py \
        --channel release \
        --apk /path/to/app-production-release.apk \
        --version-code 1250 \
        --version-name "1250" \
        --notes-en "Offline-first release." \
        --notes-de "Offline-First-Release." \
        --upload
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Dict

REPO_ROOT = Path(__file__).resolve().parent.parent
MANIFEST_PATH = REPO_ROOT / "updates" / "manifest.json"
GITHUB_REPO = "aia-runtime/sentinel"

CHANNEL_SPEC: Dict[str, Dict[str, str]] = {
    "release": {
        "tag": "release-latest",
        "asset_name": "sentinel-release.apk",
        "title": "Sentinel Release (Latest)",
        "prerelease": "false",
    },
    "experimental": {
        "tag": "experimental-latest",
        "asset_name": "sentinel-experimental.apk",
        "title": "Sentinel Experimental (Testing)",
        "prerelease": "true",
    },
}


def compute_sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def atomic_write_json(target: Path, payload: dict) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    tmp_path: Path | None = None
    try:
        with tempfile.NamedTemporaryFile(
            mode="w",
            encoding="utf-8",
            newline="\n",
            dir=str(target.parent),
            prefix=f".{target.name}.",
            suffix=".tmp",
            delete=False,
        ) as handle:
            json.dump(payload, handle, indent=2, ensure_ascii=False)
            handle.write("\n")
            handle.flush()
            os.fsync(handle.fileno())
            tmp_path = Path(handle.name)
        os.replace(str(tmp_path), str(target))
    except Exception:
        if tmp_path is not None:
            tmp_path.unlink(missing_ok=True)
        raise


def upload_github_release_asset(channel: str, apk_path: Path, version_name: str, notes_en: str) -> None:
    spec = CHANNEL_SPEC[channel]
    tag = spec["tag"]
    asset_name = spec["asset_name"]

    if shutil.which("gh") is None:
        raise RuntimeError("GitHub CLI ('gh') is not installed or not in PATH.")

    with tempfile.TemporaryDirectory(prefix="sentinel_apk_upload_") as tmp_dir:
        staged_apk = Path(tmp_dir) / asset_name
        shutil.copy2(apk_path, staged_apk)

        view_cmd = ["gh", "release", "view", tag, "--repo", GITHUB_REPO]
        exists = subprocess.run(view_cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0

        if not exists:
            create_cmd = [
                "gh",
                "release",
                "create",
                tag,
                str(staged_apk),
                "--repo",
                GITHUB_REPO,
                "--title",
                f"{spec['title']} ({version_name})",
                "--notes",
                notes_en or f"Sentinel {channel} build {version_name}",
            ]
            if spec["prerelease"] == "true":
                create_cmd.append("--prerelease")
            subprocess.run(create_cmd, check=True)
        else:
            upload_cmd = [
                "gh",
                "release",
                "upload",
                tag,
                str(staged_apk),
                "--repo",
                GITHUB_REPO,
                "--clobber",
            ]
            subprocess.run(upload_cmd, check=True)
            edit_cmd = [
                "gh",
                "release",
                "edit",
                tag,
                "--repo",
                GITHUB_REPO,
                "--title",
                f"{spec['title']} ({version_name})",
                "--notes",
                notes_en or f"Sentinel {channel} build {version_name}",
            ]
            subprocess.run(edit_cmd, check=True)


def main() -> int:
    parser = argparse.ArgumentParser(description="Publish a Sentinel APK update to updates/manifest.json.")
    parser.add_argument("--channel", required=True, choices=("release", "experimental"))
    parser.add_argument("--apk", required=True, type=Path, help="Path to the signed APK file.")
    parser.add_argument("--version-code", required=True, type=int)
    parser.add_argument("--version-name", required=True, type=str)
    parser.add_argument("--notes-en", default="", type=str)
    parser.add_argument("--notes-de", default="", type=str)
    parser.add_argument("--notes-es", default="", type=str)
    parser.add_argument("--notes-fr", default="", type=str)
    parser.add_argument("--upload", action="store_true", help="Upload APK to GitHub Releases via 'gh'.")
    args = parser.parse_args()

    if not args.apk.is_file():
        print(f"ERROR: APK file not found: {args.apk}", file=sys.stderr)
        return 1
    if args.version_code <= 0:
        print("ERROR: --version-code must be > 0.", file=sys.stderr)
        return 1

    sha256 = compute_sha256(args.apk)
    byte_size = args.apk.stat().st_size
    published_at = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    spec = CHANNEL_SPEC[args.channel]
    apk_url = f"https://github.com/{GITHUB_REPO}/releases/download/{spec['tag']}/{spec['asset_name']}"

    if MANIFEST_PATH.is_file():
        manifest = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    else:
        manifest = {"schema_version": 1, "channels": {}}

    manifest.setdefault("channels", {})[args.channel] = {
        "version_code": args.version_code,
        "version_name": args.version_name,
        "apk_url": apk_url,
        "sha256": sha256,
        "byte_size": byte_size,
        "published_at": published_at,
        "notes": {
            "en": args.notes_en,
            "de": args.notes_de or args.notes_en,
            "es": args.notes_es or args.notes_en,
            "fr": args.notes_fr or args.notes_en,
        },
    }

    if args.upload:
        print(f"Uploading {args.apk} as {spec['asset_name']} to release tag '{spec['tag']}'...")
        upload_github_release_asset(args.channel, args.apk, args.version_name, args.notes_en)

    atomic_write_json(MANIFEST_PATH, manifest)
    print(f"Updated {MANIFEST_PATH} [{args.channel}]: version={args.version_name} ({args.version_code}), sha256={sha256}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
