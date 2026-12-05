# Thiết lập môi trường phát triển

## 1. Yêu cầu

| Thành phần | Phiên bản | Ghi chú |
|---|---|---|
| JDK | 17 trở lên (đã thử với 21) | Android Studio có sẵn JBR 21 |
| Android SDK | platform 36, build-tools 36 | Watch8 Classic chạy Wear OS 6 (API 36) |
| Gradle | dùng wrapper `android/gradlew` (8.14.3) | không cần cài Gradle riêng |
| AGP / Kotlin | 8.13.2 / 2.2.21 | khai báo ở `android/gradle/libs.versions.toml` |
| Python | 3.11 trở lên | phần `analysis/` |
| Samsung Health Sensor SDK | 1.4.1 | tự tải, xem [samsung-sdk.md](samsung-sdk.md) |

## 2. Android

### Cách A: Android Studio (khuyến nghị khi làm việc với đồng hồ)

1. *File → Open* rồi chọn thư mục `android/`.
2. Chép `samsung-health-sensor-api-1.4.1.aar` vào `android/watch-app/libs/`.
3. *Sync Gradle*. Log có dòng `[watch-app] Sensor backend: samsung`.
4. Chọn cấu hình chạy `watch-app` và thiết bị là đồng hồ (ADB qua Wi-Fi, xem mục 4).

### Cách B: dòng lệnh

```bash
# Linux: cài SDK bằng cmdline-tools
export ANDROID_HOME=/opt/android-sdk
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
echo "sdk.dir=$ANDROID_HOME" > android/local.properties

cd android
./gradlew :core:test                    # unit test thuần JVM (nhanh)
./gradlew :watch-app:testDebugUnitTest  # test ánh xạ STATUS của SDK
./gradlew :watch-app:assembleDebug      # APK: watch-app/build/outputs/apk/debug/watch-app-<backend>-debug.apk
./gradlew :phone-app:assembleDebug
./gradlew :watch-app:assembleDebug -PsensorBackend=fake   # ép build dữ liệu giả
```

Tên APK chứa backend (`samsung` hoặc `fake`) để không cài nhầm bản dữ liệu giả lên
đồng hồ dùng cho nghiên cứu.

## 3. Python (`analysis/`)

```bash
cd analysis
python3 -m venv .venv
.venv/bin/pip install -e ".[dev]"
.venv/bin/ruff check . && .venv/bin/python -m pytest
```

## 4. Kết nối Galaxy Watch8 Classic

1. Bật Developer options và ADB qua Wi-Fi (xem [samsung-sdk.md §4](samsung-sdk.md#4-bật-developer-options-và-adb-trên-đồng-hồ)).
2. Bật Developer Mode cho Health Sensor Service ([samsung-sdk.md §3](samsung-sdk.md#3-bật-developer-mode-cho-health-sensor-service-trên-đồng-hồ)).
3. Cài app bằng `adb install -r android/watch-app/build/outputs/apk/debug/watch-app-samsung-debug.apk`.
4. Mở app, bấm **Cấp quyền cảm biến**, rồi vào **Diagnostics (M0)** và **Chạy kiểm tra**.

## 5. Lấy dữ liệu về máy tính

```bash
tools/pull_sessions.sh            # mặc định lưu vào datasets/raw/ (đã gitignore)
cd analysis
.venv/bin/python -m polygraph_analysis report ../datasets/raw/sessions/<session_id>
```

Trên **Windows (PowerShell)**:

```powershell
.\tools\pull_sessions.ps1 -Device 192.168.1.136:44209   # địa chỉ lấy từ `adb devices`
```

Script lưu `datasets\raw\polygraph-data.tar` (toàn bộ phiên + log diagnostics) và
`watch-log.txt` (logcat của app). Đây là 2 file cần gửi lại để phân tích.

Cả hai script dùng `adb exec-out run-as`, nên chỉ chạy được với bản **debug**. Bản release sẽ
đồng bộ qua phone-app (M2).

## 6. Môi trường cloud (Claude Code)

Container cloud cần Android SDK ở `/opt/android-sdk` và venv Python. AAR của Samsung
không có trong repo; mỗi phiên cloud mới cần upload lại AAR, nếu không watch-app sẽ
build bằng backend `fake`. CI trên GitHub luôn build bằng backend `fake`.
