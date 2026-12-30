#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""检查 IDE 导入时各模块的 commonMain 能解析到 Compose。

先运行 ./gradlew -Didea.sync.active=true :模块:resolveIdeDependencies，再把模块名传进来。
"""
import pathlib
import re
import sys

REQUIRED = {
    "": ["ui", "runtime", "foundation", "animation-core"],
    "mochi-compose": ["backdrop"],
    "mochi-material3": ["material3"],
    "mochi-markdown": ["markdown"],
}

failed = False
for module in sys.argv[1:]:
    root = pathlib.Path(module, "build", "ide")
    reports = [p for p in root.rglob("commonMain*") if p.is_file() and p.suffix == ".json"]
    if not reports:
        print(f"::error::{module}: no IDE dependency report for commonMain under {root}")
        print("\n".join(str(p) for p in list(root.rglob("*"))[:40]))
        failed = True
        continue
    text = "\n".join(p.read_text(encoding="utf-8") for p in reports)
    names = set(re.findall(r"([\w.-]+)\.(?:jar|klib|aar)", text))
    missing = [
        name
        for name in REQUIRED[""] + REQUIRED.get(module, [])
        if not any(re.fullmatch(rf"{re.escape(name)}(-desktop|-jvm|-android|-metadata)?(-[\d.].*)?", n) for n in names)
    ]
    print(f"{module}: {len(names)} libraries")
    if missing:
        print(f"::error::{module}: the IDE cannot resolve {', '.join(missing)} in commonMain")
        print("  found: " + ", ".join(sorted(names)))
        failed = True
sys.exit(failed)
