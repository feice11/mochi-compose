#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
Runs gradlew.bat inside the goo-menu-native worktree while holding .handoff/gradle.lock
and verifying C: drive free space stays >= 3 GB.
"""

from __future__ import annotations

import msvcrt
import shutil
import subprocess
import sys
import time
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parents[2]
LOCK_FILE = ROOT_DIR / ".handoff" / "gradle.lock"
GRADLEW = ROOT_DIR / "gradlew.bat"
MIN_FREE_GB = 3.0


def check_disk() -> None:
    free_gb = shutil.disk_usage(ROOT_DIR.anchor).free / (1024 ** 3)
    print(f"[gradle-wrapper] Free space on {ROOT_DIR.anchor}: {free_gb:.2f} GB", flush=True)
    if free_gb < MIN_FREE_GB:
        raise RuntimeError(f"C: free space {free_gb:.2f} GB < {MIN_FREE_GB} GB floor!")


def main() -> int:
    check_disk()
    LOCK_FILE.parent.mkdir(parents=True, exist_ok=True)
    with open(LOCK_FILE, "a+b") as lf:
        lf.seek(0)
        if lf.tell() == 0:
            lf.write(b"lock\n")
            lf.flush()
        while True:
            try:
                lf.seek(0)
                msvcrt.locking(lf.fileno(), msvcrt.LK_NBLCK, 1)
                break
            except OSError:
                print("[gradle-wrapper] Waiting for .handoff/gradle.lock...", flush=True)
                time.sleep(2.0)

        try:
            cmd = [str(GRADLEW), *sys.argv[1:]]
            print(f"[gradle-wrapper] Running: {' '.join(cmd)}", flush=True)
            proc = subprocess.run(cmd, cwd=str(ROOT_DIR))
            check_disk()
            return proc.returncode
        finally:
            try:
                lf.seek(0)
                msvcrt.locking(lf.fileno(), msvcrt.LK_UNLCK, 1)
            except OSError:
                pass


if __name__ == "__main__":
    sys.exit(main())
