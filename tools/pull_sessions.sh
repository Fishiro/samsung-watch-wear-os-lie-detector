#!/usr/bin/env bash
# Lấy toàn bộ dữ liệu phiên (và log diagnostics) từ đồng hồ về máy tính qua ADB.
# Dùng: tools/pull_sessions.sh [thư_mục_đích]   (mặc định: datasets/raw)
# Yêu cầu: đồng hồ đã kết nối ADB (xem docs/setup.md), app là bản debug (run-as).
set -euo pipefail

PKG="dev.wearpolygraph.recorder"
DEST="${1:-$(cd "$(dirname "$0")/.." && pwd)/datasets/raw}"
mkdir -p "$DEST"

echo "Thiết bị:"
adb devices -l | sed -n '2,$p'

# Đóng gói trong sandbox của app rồi stream về (run-as chỉ hoạt động với bản debug).
for sub in sessions diagnostics; do
  if adb shell run-as "$PKG" test -d "files/$sub"; then
    echo "Đang lấy files/$sub ..."
    adb exec-out run-as "$PKG" sh -c "cd files && tar -cf - $sub" | tar -xf - -C "$DEST"
  fi
done

# Log của app (lọc theo tag) để chẩn đoán lỗi kết nối/SDK
adb logcat -d -v time -s SamsungSensorSource:* RecordingController:* AndroidRuntime:* > "$DEST/watch-log.txt" || true
echo "Logcat: $DEST/watch-log.txt"

echo "Xong. Dữ liệu ở: $DEST"
echo "Phân tích: cd analysis && python -m polygraph_analysis report $DEST/sessions/<session_id>"
