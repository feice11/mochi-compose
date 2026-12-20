# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0

"""Check local Markdown links, bilingual page pairs, README coverage and code snippets from the repo root."""

import posixpath
import re
import subprocess
from functools import cache
from pathlib import Path
from urllib.parse import unquote, urlsplit

# Match Git's spelling on Windows and include newly captured assets before staging.
paths = subprocess.check_output(["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"])
files = {name for name in paths.decode().split("\0") if name and Path(name).is_file()}
directories = {str(parent.as_posix()) for name in files for parent in Path(name).parents}
errors = []


@cache
def body(name):
    source = Path(name).read_text(encoding="utf-8")
    return re.sub(r"^```[^\n]*\n.*?^```\s*$", "", source, flags=re.M | re.S)


@cache
def anchors(name):
    ids = set(re.findall(r'<a\s+(?:name|id)="([^"]+)"', body(name)))
    for title in re.findall(r"^#{1,6} (.+)$", body(name), re.M):
        title = re.sub(r"\[([^]]+)]\([^)]+\)", r"\1", title)
        base = re.sub(r"[^\w -]", "", title.lower().strip()).replace(" ", "-")
        slug = base
        index = 0
        while slug in ids:
            index += 1
            slug = f"{base}-{index}"
        ids.add(slug)
    return ids


def check_links(name):
    links = []
    for match in re.finditer(r'\]\(([^)\s]+)\)|(?:href|src)="([^"]+)"', body(name)):
        raw = match[1] or match[2]
        url = urlsplit(raw)
        if url.scheme or url.netloc:
            continue
        path = unquote(url.path)
        target = posixpath.normpath(posixpath.join(posixpath.dirname(name), path)) if path else name
        links.append(target)
        if target not in files and target not in directories:
            errors.append(f"{name}: missing {raw}")
        elif url.fragment and target.endswith(".md") and unquote(url.fragment) not in anchors(target):
            errors.append(f"{name}: unknown heading in {raw}")
    return links


pages = {f for f in files if re.fullmatch(r"docs/(zh_CN/)?(guide|components)/.+\.md", f)}
sources = pages | {f for f in files if "/" not in f and f.endswith(".md")} | {"llms.txt"}
links = {name: check_links(name) for name in sorted(sources)}
for page in sorted(pages):
    zh = page.startswith("docs/zh_CN/")
    other = page.replace("docs/zh_CN/", "docs/", 1) if zh else page.replace("docs/", "docs/zh_CN/", 1)
    index = "README.zh-CN.md" if zh else "README.md"
    if other not in pages or other not in links[page]:
        errors.append(f"{page}: missing translation or link to {other}")
    if page not in links[index] or index not in links[page]:
        errors.append(f"{page}: check both links between this page and {index}")


# Code after "<!-- snippet: name -->" must match the compiled source. Text and comments may be translated.
def normalize(code):
    return re.sub(r"\s*//.*", "", re.sub(r'"[^"]*"', '""', code)).strip()


def dedent(match):
    return re.sub(f"^{match[1]}", "", match[3], flags=re.M)


SNIPPETS = "example/src/main/java/ui/feice/mochi/starter"
snippets = {}
for name in sorted(f for f in files if f.startswith(SNIPPETS) and f.endswith(".kt")):
    source = Path(name).read_text(encoding="utf-8")
    for match in re.finditer(r"^( *)// snippet: (\S+)\n(.*?)^ *// end snippet", source, re.M | re.S):
        snippets[match[2]] = normalize(dedent(match))
used = set()
for name in sorted(sources):
    source = Path(name).read_text(encoding="utf-8")
    for match in re.finditer(r"<!-- snippet: (\S+) -->\n```kotlin\n(.*?)\n```", source, re.S):
        used.add((match[1], name.startswith("docs/zh_CN/") or name.endswith(".zh-CN.md")))
        if snippets.get(match[1]) != normalize(match[2]):
            errors.append(f"{name}: snippet {match[1]} differs from the source in {SNIPPETS}")
for name in snippets:
    if not {(name, True), (name, False)} <= used:
        errors.append(f"snippet {name}: use it in both languages or remove it")

if errors:
    raise SystemExit("\n".join(errors))
print(f"Checked {len(pages) // 2} page pairs and {sum(map(len, links.values()))} local references.")
