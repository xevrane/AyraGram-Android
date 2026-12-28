#!/usr/bin/env python3
"""Quick checks for the repository: secrets, broken links and damaged files. Needs only Python."""
import json
import posixpath
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OWN = ROOT / "TMessagesProj/src/main/java/com/ayragram"
# Telegram publishes this key and these Firebase files itself
PUBLIC_KEYS = {"TMessagesProj/config/release.keystore"}
errors = []


def tracked():
    out = subprocess.run(["git", "ls-files", "-z"], cwd=ROOT, capture_output=True, check=True).stdout
    return [name for name in out.decode("utf-8").split("\0") if name]


def error(name, text):
    errors.append(f"{name}: {text}")


def check_secrets(files):
    for name in files:
        base = name.rsplit("/", 1)[-1]
        if base in ("local.properties", ".env") or "adminsdk" in base:
            error(name, "private file")
        if base.endswith((".jks", ".keystore", ".p12")) and name not in PUBLIC_KEYS:
            error(name, "signing key")
        if base == "google-services.json" and "tmessages2" not in read(name):
            error(name, "personal Firebase file")
        path = ROOT / name
        if path.suffix in (".java", ".gradle", ".properties", ".json", ".md", ".xml", ".yml", ".py") and path.is_file():
            text = read(name)
            if re.search(r"-----BEGIN (RSA |EC )?PRIVATE KEY-----\s*\n[A-Za-z0-9+/=]{40}", text):
                error(name, "private key")
            if re.search(r"AYRA_API_HASH\s*=\s*[0-9a-f]{32}", text):
                error(name, "API hash")


def check_strays(files):
    for name in files:
        if "/" not in name and name.lower().endswith((".jpg", ".jpeg", ".png", ".webp", ".gif", ".mp4", ".pdf", ".zip", ".apk", ".txt", ".log")):
            error(name, "does not belong in the main folder")


def read(name):
    return (ROOT / name).read_text(encoding="utf-8", errors="replace")


def anchors(text):
    found = set()
    for title in re.findall(r"^#{1,6} +(.+?) *$", re.sub(r"```.*?```", "", text, flags=re.S), flags=re.M):
        found.add(re.sub(r"[^\w\- ]", "", title.lower()).replace(" ", "-"))
    return found


def check_pages(files):
    known = set(files)
    for name in files:
        if "/" in name and not name.startswith((".github/", "docs/")) or not name.endswith(".md"):
            continue
        text = read(name)
        links = re.findall(r"\]\(([^)\s]+)\)", text) + re.findall(r'(?:src|href)="([^"]+)"', text)
        for link in links:
            if re.match(r"[a-z]+:", link):
                continue
            target, _, anchor = link.partition("#")
            full = posixpath.normpath(posixpath.join(posixpath.dirname(name), target)) if target else name
            if full not in known and not any(f.startswith(full.rstrip("/") + "/") for f in known):
                error(name, f"broken link {link}")
            elif anchor and full.endswith(".md") and anchor not in anchors(read(full)):
                error(name, f"broken heading {link}")


def check_formats(files):
    for name in files:
        try:
            if name.endswith(".json") and name.startswith("TMessagesProj_App"):
                json.loads(read(name))
            elif name.endswith(".xml") and "/src/main/" in name:
                ET.fromstring((ROOT / name).read_bytes())
            elif name.startswith("docs/") and name.endswith(".png") and (ROOT / name).read_bytes()[:8] != b"\x89PNG\r\n\x1a\n":
                error(name, "not a PNG picture")
        except (ValueError, ET.ParseError) as e:
            error(name, f"damaged: {e}")


def check_code(files):
    for name in files:
        if not name.endswith(".java"):
            continue
        text = read(name)
        if "AyraDemo" in text or "AYRATEST" in text:
            error(name, "code that is only for tests")
        if OWN in (ROOT / name).parents:
            if not text.startswith("package com.ayragram;"):
                error(name, "wrong package")
            if re.search(r"^(<{7}|>{7}|={7})", text, flags=re.M):
                error(name, "unfinished merge")
    values = dict(re.findall(r"^(APP_VERSION_\w+)=(\S+)$", read("gradle.properties"), flags=re.M))
    if not values.get("APP_VERSION_CODE", "").isdigit():
        error("gradle.properties", "APP_VERSION_CODE is not a number")
    elif f"({values['APP_VERSION_CODE']})" not in read("CHANGELOG.md"):
        error("CHANGELOG.md", f"build {values['APP_VERSION_CODE']} is missing")


def main():
    files = tracked()
    for check in (check_secrets, check_strays, check_pages, check_formats, check_code):
        check(files)
    if errors:
        print("\n".join(errors))
        print(f"{len(errors)} problems")
        return 1
    print(f"{len(files)} files checked, no problems")
    return 0


if __name__ == "__main__":
    sys.exit(main())
