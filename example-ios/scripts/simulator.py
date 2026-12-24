#!/usr/bin/env python3
"""新建一台 iPhone Pro 模拟器，输出它的 UDID。用法：simulator.py <名称>"""

import json
import subprocess
import sys

info = json.loads(subprocess.check_output(["xcrun", "simctl", "list", "-j"]))
runtime = [r for r in info["runtimes"] if r["isAvailable"] and r["name"].startswith("iOS")][-1]
phones = [
    d["identifier"]
    for d in runtime["supportedDeviceTypes"]
    if d["name"].startswith("iPhone") and d["name"].endswith(" Pro")
]
print(subprocess.check_output(["xcrun", "simctl", "create", sys.argv[1], phones[-1], runtime["identifier"]], text=True).strip())
