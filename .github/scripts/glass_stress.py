# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0

"""Exercise the debug catalog on a 1080x2400, 420 dpi AOSP emulator. Lifecycle and split need Pillow."""

import argparse
import os
import re
import shutil
import struct
import subprocess
import time
from pathlib import Path


PKG = "ui.feice.mochi.demo"
SEED = 359186
EVENTS = 400


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("case", choices=["lifecycle", "split", "monkey"])
    parser.add_argument("--full", action="store_true")
    args = parser.parse_args()
    if not re.fullmatch(r"emulator-\d+", args.serial):
        parser.error("Select an Android emulator")
    sdk = Path(os.environ.get("ANDROID_HOME", "")) / "platform-tools"
    adb = shutil.which("adb") or str(sdk / ("adb.exe" if os.name == "nt" else "adb"))
    prefix = [adb, "-s", args.serial]
    folder = Path("artifacts/glsl/tiers") / args.serial / (args.case + ("-full" if args.full else ""))
    folder.mkdir(parents=True, exist_ok=True)
    trace = folder / "commands.txt"
    trace.write_text("", encoding="utf-8")

    def shell(command, timeout=90):
        with trace.open("a", encoding="utf-8") as log:
            print("$ adb -s", args.serial, "shell", command, file=log, flush=True)
            data = subprocess.check_output(prefix + ["shell", command], timeout=timeout)
            result = data.decode(errors="replace").strip()
            print(result, file=log)
            return result

    api = int(shell("getprop ro.build.version.sdk"))
    assert api in (31, 34)
    assert "1080x2400" in shell("wm size") and "420" in shell("wm density")
    start = shell("date '+%m-%d %H:%M:%S.000'")
    activity = f"{PKG}/.ReferenceActivity"
    extras = " --ez fullGlass true" if args.full else ""

    def launch(scene="tracking", flags=""):
        if flags == "--activity-single-top":
            # Bringing an existing task forward may never report a new launch to am start -W.
            # The caller checks the original PID, focus and rendered frame in snapshot().
            result = shell(f"am start {flags} -n {activity} --es start {scene}" + extras)
            assert "Starting: Intent" in result and "Error:" not in result, result
        else:
            result = shell(f"am start -W {flags} -n {activity} --es start {scene}" + extras)
            assert "Status: ok" in result, result

    def snapshot(name, split=False):
        for attempt in range(7):
            time.sleep(1.4)
            pid = shell("pidof " + PKG)
            assert pid == initial, (initial, pid)
            tasks = shell(f"dumpsys activity activities | grep 'Task{{.*{PKG} ' || true")
            mode = "(split-screen|multi-window)" if split else "fullscreen"
            if re.search("visible=true.*mode=" + mode, tasks):
                image = subprocess.check_output(prefix + ["exec-out", "screencap", "-p"], timeout=30)
                if len(image) < 24 or not image.startswith(b"\x89PNG"):
                    continue
                width, height = struct.unpack(">II", image[16:24])
                if not split and (width > height) != name.startswith("landscape"):
                    continue
                focus = shell("dumpsys window displays | grep mCurrentFocus || true")
                if PKG not in focus and not split:
                    continue
                (folder / (name + ".png")).write_bytes(image)
                if split:
                    # The activity may still show its starting window after the divider appears.
                    from PIL import Image, ImageStat

                    with Image.open(folder / (name + ".png")) as screen:
                        top = screen.crop((0, 250, width, 1000)).convert("RGB")
                        bottom = screen.crop((0, 1300, width, height - 160)).convert("RGB")
                        if min(max(ImageStat.Stat(half).stddev) for half in (top, bottom)) < 12:
                            continue
                        if name == "multi-drag":
                            left = top.getpixel((width // 2, 690))
                            if left[0] > left[2]:
                                continue
                if len(image) > 35000:
                    print(args.serial, name, pid, len(image), flush=True)
                    return
        raise RuntimeError(f"Check {name} and {trace}")

    def check_tracking(name, direction):
        from PIL import Image

        with Image.open(folder / (name + ".png")) as screenshot:
            bitmap = screenshot.convert("RGB")

        def stripe_center(y):
            row = bitmap.crop((0, y, bitmap.width, y + 1))
            weights = [max(0, row.getpixel((x, 0))[0] - row.getpixel((x, 0))[2]) for x in range(bitmap.width)]
            assert sum(weights) > 1000, (name, y)
            return sum(x * w for x, w in enumerate(weights)) / sum(weights)

        # Sample the source and each of the three glass styles on the same frame.
        source = stripe_center(960)
        glass = [stripe_center(y) for y in (752, 1200, 1648)]
        with trace.open("a", encoding="utf-8") as log:
            print("tracking", name, source, glass, file=log)
        assert (source - bitmap.width / 2) * direction > 90, (name, source)
        assert max(abs(x - source) for x in glass) < 12, (name, source, glass)

    def memory():
        shell(f"dumpsys meminfo {PKG} | grep -E 'TOTAL|EGL|GL mtrack|Activities:|ViewRootImpl'")
        shell(f"run-as {PKG} ls /proc/{initial}/fd | wc -l")

    try:
        if args.case == "monkey":
            shell(f"am start -S -W -n {PKG}/.MainActivity")
            time.sleep(3)
            output = shell(
                f"monkey -p {PKG} -s {SEED} --throttle 85 --pct-touch 45 --pct-motion 35 "
                f"--pct-nav 10 --pct-majornav 5 --pct-appswitch 5 -v {EVENTS}", timeout=240
            )
            assert f"Events injected: {EVENTS}" in output
            assert not re.search(r"// (CRASH|NOT RESPONDING)|Monkey aborted", output)
            time.sleep(5)
            print(args.serial, SEED, EVENTS)
        elif args.case == "split":
            # Put the two catalog activities next to each other in AOSP Overview.
            shell(f"am start -S -W -n {PKG}/.MainActivity")
            time.sleep(3)
            launch(flags="-f 0x18000000")
            initial = shell("pidof " + PKG)
            snapshot("single")
            shell("input keyevent 187")
            time.sleep(6)
            overview = shell("dumpsys window | grep -E 'mCurrentFocus|RecentsAnimationController' || true")
            assert "launcher" in overview.lower() or "RecentsAnimationController" in overview, overview
            shell("input tap 540 " + ("236" if api == 34 else "206"))
            time.sleep(4)
            shell("input tap 386 " + ("676" if api == 34 else "663"))
            time.sleep(6)
            shell("input tap 540 1110")
            snapshot("multi", split=True)
            shell("input swipe 290 490 820 490 1530")
            snapshot("multi-drag", split=True)
            shell("am force-stop " + PKG)
        else:
            night = shell("cmd uimode night").split()[-1]
            rotation = shell("wm user-rotation")
            assert night in ("yes", "no", "auto") and re.fullmatch(r"free|lock [0-3]", rotation)
            launch(flags="-S")
            initial = shell("pidof " + PKG)
            try:
                snapshot("start")
                memory()
                for i in range(2):
                    shell("input keyevent HOME")
                    time.sleep(1)
                    launch(flags="--activity-single-top")
                    snapshot(f"before-drag-{i}")
                    shell("input swipe 180 1110 900 1110 2400")
                    snapshot(f"resume-{i}")
                    check_tracking(f"resume-{i}", 1)
                    shell("wm user-rotation lock 1")
                    snapshot(f"landscape-{i}")
                    shell("wm user-rotation lock 0")
                    # Wait for the navigation bar to reattach before changing the system theme.
                    snapshot(f"portrait-{i}")
                    shell("cmd uimode night yes")
                    time.sleep(1.5)
                    snapshot(f"dark-{i}")
                    shell("cmd uimode night no")
                    time.sleep(1.5)
                    # Android 14 rejects a second request at the same trim level.
                    level = "RUNNING_LOW" if i == 0 else "RUNNING_CRITICAL"
                    shell(f"am send-trim-memory {PKG} {level}")
                    snapshot(f"before-trim-drag-{i}")
                    shell("input swipe 900 1110 180 1110 2400")
                    snapshot(f"trim-{i}")
                    check_tracking(f"trim-{i}", -1)
                    memory()
                shell("input keyevent SLEEP")
                time.sleep(2)
                assert "Asleep" in shell("dumpsys power | grep 'mWakefulness='")
                shell("input keyevent WAKEUP; wm dismiss-keyguard")
                snapshot("unlock")
                for scene in ["dropdown", "glass", "tracking"] * 3:
                    launch(scene, "--activity-clear-top")
                snapshot("recreated")
                memory()
                time.sleep(8)
                snapshot("settled")
                memory()
                # Recreated activities can remain in the heap until a background GC.
                shell("input keyevent HOME")
                time.sleep(12)
                memory()
                launch(flags="--activity-single-top")
                snapshot("restored")
                memory()
            finally:
                shell("input keyevent WAKEUP; wm dismiss-keyguard")
                shell("wm user-rotation " + rotation)
                shell("cmd uimode night " + night)
    finally:
        events = shell(f"logcat -b events -d -T '{start}' | grep -F '{PKG}' || true")
        crashes = shell(f"logcat -b crash -d -T '{start}' | grep -F '{PKG}' || true")
        logs = shell(f"logcat -d -T '{start}' -s MochiGL MochiReference")
        shell(f"dumpsys activity exit-info {PKG} | sed -n '1,65p'")
        faults = [line for line in events.splitlines() if re.search(r"am_(crash|anr)\b", line)]
        assert not faults and not crashes, (faults, crashes)
        assert not re.search(r"MochiGL.*(Render -?\d|Exception|failed)", logs), logs[-1000:]
        if args.case == "lifecycle" and args.full and api == 31:
            assert logs.count("逐帧采集背景") == 1


if __name__ == "__main__":
    main()
