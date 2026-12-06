#!/usr/bin/env python3
"""
update_blocklists.py — Compiles curated upstream DNS blocklists into three separate
category files (`ads.txt`, `trackers.txt`, `malware.txt`) and writes `manifest.json`
with SHA-256 checksums, domain counts, and timestamps.

Usage:
    python3 scripts/update_blocklists.py
    python3 scripts/update_blocklists.py --sync-assets /path/to/app/src/main/assets/blocklists
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
import urllib.request
from pathlib import Path
from typing import Dict, Iterable, List, Set

REPO_ROOT = Path(__file__).resolve().parent.parent
BLOCKLISTS_DIR = REPO_ROOT / "blocklists"

# Curated upstream feeds partitioned by category
UPSTREAM_FEEDS: Dict[str, List[str]] = {
    "ads": [
        "https://v.firebog.net/hosts/Easylist.txt",
        "https://adaway.org/hosts.txt",
    ],
    "trackers": [
        "https://v.firebog.net/hosts/Easyprivacy.txt",
    ],
    "malware": [
        "https://phishing.army/download/phishing_army_blocklist_extended.txt",
    ],
}

# Excluded non-routable / local hostnames that must never enter a DNS blocklist
EXCLUDED_DOMAINS: Set[str] = {
    "localhost",
    "localhost.localdomain",
    "local",
    "broadcasthost",
    "ip6-localhost",
    "ip6-loopback",
    "ip6-localnet",
    "ip6-mcastprefix",
    "ip6-allnodes",
    "ip6-allrouters",
    "ip6-allhosts",
    "0.0.0.0",
}

# Strict RFC-1123 hostname validation (lowercase ASCII labels, at least one dot)
DOMAIN_REGEX = re.compile(
    r"^(?=.{4,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$"
)

CATEGORY_HEADERS: Dict[str, str] = {
    "ads": "# AIA Sentinel Blocklist — Category: Ads",
    "trackers": "# AIA Sentinel Blocklist — Category: Trackers",
    "malware": "# AIA Sentinel Blocklist — Category: Malware",
}

ASSET_FILENAMES: Dict[str, str] = {
    "ads": "sentinel_ads.txt",
    "trackers": "sentinel_trackers.txt",
    "malware": "sentinel_malware.txt",
}


def extract_domains(raw_text: str) -> Set[str]:
    """Extracts canonical lowercase FQDNs from hosts-format or plain-domain text."""
    domains: Set[str] = set()
    for raw_line in raw_text.splitlines():
        line = raw_line.split("#", 1)[0].strip()
        if not line or line.startswith("!"):
            continue
        parts = line.split()
        candidate = (parts[1] if len(parts) >= 2 else parts[0]).lower().rstrip(".")
        if candidate in EXCLUDED_DOMAINS:
            continue
        if candidate.startswith("127.0.0.") or candidate.startswith("0.0.0.0") or candidate.startswith("::"):
            continue
        if DOMAIN_REGEX.match(candidate):
            domains.add(candidate)
    return domains


def fetch_feed(url: str, timeout: int = 25) -> Set[str]:
    """Downloads a single HTTPS upstream feed and extracts valid domains."""
    if not url.startswith("https://"):
        raise ValueError(f"Refusing non-HTTPS feed URL: {url}")
    req = urllib.request.Request(url, headers={"User-Agent": "AIA-Sentinel-Blocklist-Compiler/3.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        raw = resp.read().decode("utf-8", errors="ignore")
    return extract_domains(raw)


def atomic_write_text(target: Path, content: str) -> None:
    """Writes UTF-8 text atomically via a temp file + os.replace()."""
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
            handle.write(content)
            handle.flush()
            os.fsync(handle.fileno())
            tmp_path = Path(handle.name)
        os.replace(str(tmp_path), str(target))
    except Exception:
        if tmp_path is not None:
            tmp_path.unlink(missing_ok=True)
        raise


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def render_category_file(category: str, domains: Iterable[str], updated_at: str) -> str:
    sorted_domains = sorted(domains)
    lines = [
        CATEGORY_HEADERS[category],
        f"# Updated: {updated_at}",
        f"# Domains: {len(sorted_domains)}",
        "",
    ]
    lines.extend(sorted_domains)
    lines.append("")
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description="Compile Sentinel categorized DNS blocklists.")
    parser.add_argument(
        "--sync-assets",
        type=Path,
        default=None,
        help="Optional Android app assets/blocklists directory to copy sentinel_{ads,trackers,malware}.txt into.",
    )
    args = parser.parse_args()

    fetched: Dict[str, Set[str]] = {}
    for category, urls in UPSTREAM_FEEDS.items():
        cat_domains: Set[str] = set()
        for url in urls:
            print(f"[{category}] Fetching {url} ...")
            try:
                extracted = fetch_feed(url)
                print(f"  -> {len(extracted)} valid domains")
                cat_domains.update(extracted)
            except Exception as exc:
                print(f"  !! Failed to fetch {url}: {exc}", file=sys.stderr)
        if not cat_domains:
            print(f"ERROR: Category '{category}' produced 0 domains. Aborting fail-closed.", file=sys.stderr)
            return 1
        fetched[category] = cat_domains

    # Deduplication priority: malware > trackers > ads
    malware_domains = fetched["malware"]
    tracker_domains = fetched["trackers"] - malware_domains
    ads_domains = fetched["ads"] - malware_domains - tracker_domains

    partitioned = {
        "ads": ads_domains,
        "trackers": tracker_domains,
        "malware": malware_domains,
    }

    updated_at = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    manifest_categories: Dict[str, Dict[str, object]] = {}

    for category in ("ads", "trackers", "malware"):
        filename = f"{category}.txt"
        content = render_category_file(category, partitioned[category], updated_at)
        encoded = content.encode("utf-8")
        target_file = BLOCKLISTS_DIR / filename
        atomic_write_text(target_file, content)

        manifest_categories[category] = {
            "file": filename,
            "sha256": sha256_bytes(encoded),
            "domain_count": len(partitioned[category]),
            "byte_size": len(encoded),
            "updated_at": updated_at,
        }
        print(
            f"Wrote {target_file} ({len(partitioned[category])} domains, {len(encoded)} bytes, sha256={manifest_categories[category]['sha256'][:12]}...)"
        )

    manifest = {
        "schema_version": 1,
        "updated_at": updated_at,
        "categories": manifest_categories,
    }
    manifest_path = BLOCKLISTS_DIR / "manifest.json"
    atomic_write_text(manifest_path, json.dumps(manifest, indent=2) + "\n")
    print(f"Wrote {manifest_path}")

    if args.sync_assets is not None:
        args.sync_assets.mkdir(parents=True, exist_ok=True)
        for category, asset_name in ASSET_FILENAMES.items():
            src = BLOCKLISTS_DIR / f"{category}.txt"
            dst = args.sync_assets / asset_name
            shutil.copy2(src, dst)
            print(f"Synced asset {dst}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
