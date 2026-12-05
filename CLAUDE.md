# CLAUDE.md: ngữ cảnh dự án cho Claude Code

File này giúp mọi phiên Claude Code (cloud hoặc máy cá nhân) nắm ngay ngữ cảnh dự án.

## Dự án
Hệ thống nghiên cứu ghi **phản ứng sinh lý theo từng câu hỏi** trên Galaxy Watch8 Classic
(SM-L500, Wear OS 6 / API 36), phân tích ngoại tuyến so với baseline cá nhân.
Kế hoạch gốc: `docs/plan.md`.

## Quy tắc bắt buộc
- **Toàn bộ tiếng Việt**: docs, comment, commit message, chuỗi UI. Tên biến/class theo tiếng Anh.
- **Không bao giờ** có nhãn, cột hay chữ "lie score" / "nói dối" làm kết luận. Chỉ báo
  "phản ứng sinh lý khác baseline". Báo cáo luôn kèm cảnh báo giới hạn diễn giải.
- **Không commit** `android/watch-app/libs/*.aar` (license Samsung), dữ liệu thật trong `datasets/`,
  `local.properties`, APK.
- Tên test Kotlin dạng backtick phải **không dấu**: tên có dấu làm tên file `.class` lỗi trên một số máy.
- Không viết `/*` bên trong KDoc (ví dụ `schemas/*.json`): Kotlin hiểu đó là comment lồng.

## Cấu trúc và lệnh
- `android/` (Gradle 8.14.3 wrapper, AGP 8.13.2, Kotlin 2.2.21, compileSdk/targetSdk 36, minSdk 30)
  - `core`: Kotlin/JVM thuần. Gồm model, `SessionStateMachine`, `RecordingSession`,
    `SessionWriter` (CSV/JSONL), `RateMeter`, `FakeSensorSource`.
  - `watch-app`: backend tự chọn. Có `libs/samsung-health-sensor-api-*.aar` thì dùng `src/samsung`,
    không có thì dùng `src/fake`. Ép bằng `-PsensorBackend=fake|samsung`. Tên APK ghi backend.
  - `phone-app`: khung sườn cho M2.
  - Lệnh: `./gradlew :core:test :watch-app:testDebugUnitTest :watch-app:assembleDebug :phone-app:assembleDebug`
    (trên Windows dùng `.\gradlew.bat`).
- `analysis/`: Python, package `polygraph_analysis`.
  - Cài đặt: `python -m venv .venv` rồi `pip install -e ".[dev]"`.
  - Kiểm tra: `ruff check .` và `pytest`.
  - CLI: `python -m polygraph_analysis validate|report|features|synth <dir>`.
- `schemas/`: JSON Schema, là hợp đồng dữ liệu chung Kotlin ↔ Python.
  Có `SchemaContractTest` và `tests/test_kotlin_output.py` kiểm tra chéo.
- `tools/pull_sessions.sh` / `tools/pull_sessions.ps1`: lấy dữ liệu và logcat từ đồng hồ qua ADB
  (chỉ chạy với bản debug).

## Samsung Health Sensor SDK 1.4.1 (đã đối chiếu AAR bằng javap)
- Chi tiết API và bảng mã STATUS sang `quality_flag`: `docs/samsung-sdk.md` §6.
  Ánh xạ nằm ở `watch-app/src/main/.../sensor/StatusMapping.kt`.
- Cần bật Developer Mode của Health Sensor Service trên đồng hồ, nếu không sẽ gặp `SDK_POLICY_ERROR`.
- Quyền trên API 36: `READ_ADDITIONAL_HEALTH_DATA` (EDA, PPG), `health.READ_HEART_RATE`,
  `health.READ_SKIN_TEMPERATURE`, `ACTIVITY_RECOGNITION`.

## Trạng thái (cập nhật 2026-12-06 · v0.2.0)
- Kiến trúc: **đồng hồ là máy đo, app desktop điều khiển** qua ADB TLS (`docs/desktop-control.md`).
  Đồng hồ không tự bắt đầu; lệnh start hiện màn đồng ý toàn màn hình, chỉ ghi sau khi người tham gia nhấn.
- App desktop: `analysis/src/polygraph_analysis/desktop/` (PySide6 + pyqtgraph), chạy
  `python -m polygraph_analysis desktop`, đóng gói `Polygraph.exe` bằng PyInstaller 6.21 (lệnh ở README).
  Python máy cá nhân là 3.14 (PySide6 6.11.3, pyqtgraph 0.13.7).
- Đã chạy thật hai đầu với SM-L500 (Android 17 / API 37): đồng ý, đo, marker, dừng, lấy về SHA-256.
- Trên thiết bị này PPG xung đột với HR, nên app bỏ PPG khi có HR (`docs/samsung-sdk.md` §6.1).
- AAR lấy từ `C:\Users\Peanu\Downloads\samsung-health-sensor-sdk-v1.4.1.zip`, giải nén vào `watch-app/libs/`.
- Đồng hồ kết nối ADB qua Wi-Fi (`192.168.1.136:<port>`, port đổi theo mỗi lần bật Gỡ lỗi không dây).
- Thiết kế UX/UI: Figma `JAl5KmyaPZ2R5LQWiuJX6e` (gói Starter, tối đa 3 trang).
- Icon APK và EXE sinh chung từ `tools/make_icons.py`. Giấy phép PolyForm Noncommercial; bên thứ ba ở `CREDITS.md`.
- CI GitHub Actions chưa chạy được vì tài khoản bị khóa billing.
- Branch làm việc: `ccr-7504451c-393zhh` (chưa merge vào `main`).

## Việc tiếp theo
1. Checklist D (tháo đồng hồ, vẫy tay) và thử chế độ tiết kiệm pin với màn hình luôn sáng khi đo.
2. Desktop: đánh giá ngưỡng âm báo trên dữ liệu thật; nhập yếu tố gây nhiễu; kịch bản câu hỏi.
3. Kiểm tra EXE trên máy khác (cần `adb` trong PATH hoặc đóng gói kèm platform-tools).
4. M2: phone-app (nếu vẫn cần).