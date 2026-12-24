#!/usr/bin/env bash
# 在模拟器里逐页打开示例并截图，有页面闪退时失败。
# 用法：sweep.sh <Mochi.app> <light|dark> <输出文件夹>
set -uo pipefail
app="$1"; appearance="$2"; out="$3"; bundle=ui.feice.mochi.demo
mkdir -p "$out"
limit() { perl -e 'alarm shift; exec @ARGV' "$@"; }

# 每种外观用一台新建的模拟器，可以同时运行
read -r device runtime < <(xcrun simctl list -j | python3 -c "
import json, sys
info = json.load(sys.stdin)
runtime = [r for r in info['runtimes'] if r['isAvailable'] and r['name'].startswith('iOS')][-1]
phones = [d['identifier'] for d in runtime['supportedDeviceTypes'] if d['name'].startswith('iPhone') and d['name'].endswith(' Pro')]
print(phones[-1], runtime['identifier'])")
udid=$(xcrun simctl create "Mochi $appearance" "$device" "$runtime") || exit 1
xcrun simctl boot "$udid"
limit 300 xcrun simctl bootstatus "$udid" -b > /dev/null || echo "模拟器启动较慢，继续"
xcrun simctl ui "$udid" appearance "$appearance"
xcrun simctl status_bar "$udid" override --time 9:41 --batteryState charged --batteryLevel 100 || true
limit 180 xcrun simctl install "$udid" "$app" || exit 1

limit 60 xcrun simctl launch --console-pty "$udid" "$bundle" -print_routes YES -AppleLanguages '(zh-Hans)' > "$out/routes.log" 2>&1
routes=$(tr -d '\r' < "$out/routes.log" | sed -n 's/^route //p')
[ -n "$routes" ] || { echo "没有取到页面列表"; tail -40 "$out/routes.log"; exit 1; }

shoot() { # 名称 等待秒数 启动参数…
  local name="$1" wait="$2"; shift 2
  xcrun simctl terminate "$udid" "$bundle" > /dev/null 2>&1
  local pid
  pid=$(limit 60 xcrun simctl launch "$udid" "$bundle" -AppleLanguages '(zh-Hans)' "$@" | sed -n 's/.*: //p')
  sleep "$wait"
  limit 60 xcrun simctl io "$udid" screenshot "$out/$name.png" > /dev/null 2>&1
  if [ -z "$pid" ] || ! kill -0 "$pid" 2> /dev/null; then echo "$name" >> "$out/crashed.txt"; fi
}

shoot 00-first-run 8
index=1
while IFS= read -r route; do
  shoot "$(printf %02d $index)-${route//\//-}" 3 -start_route "$route"
  index=$((index + 1))
done <<< "$routes"

cp ~/Library/Logs/DiagnosticReports/Mochi* "$out/" 2> /dev/null || true
echo "共 $index 页"
if [ -f "$out/crashed.txt" ]; then echo "闪退："; cat "$out/crashed.txt"; exit 1; fi
