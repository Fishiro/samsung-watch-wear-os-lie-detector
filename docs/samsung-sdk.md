# Samsung Health Sensor SDK: tải, tích hợp và bật Developer Mode

Tài liệu này hướng dẫn tải **Samsung Health Sensor SDK** và đưa nó vào dự án. SDK
**không được commit vào repo**: license của Samsung không cho phân phối lại, nên
`android/watch-app/libs/*.aar` nằm trong `.gitignore`.

Khi chưa có AAR, app đồng hồ vẫn build bằng nguồn dữ liệu giả (`FakeSensorSource`).
Màn hình Diagnostics và tên file APK sẽ hiện `backend=fake`, nên không thể nhầm với
dữ liệu thật.

> Thông tin dưới đây được đối chiếu với trang tài liệu Samsung vào 12/2026 (SDK
> v1.4.1). Samsung có thể đổi giao diện trang hoặc tên menu. Nếu có chỗ khác đi, hãy
> làm theo trang chính thức rồi báo lại để cập nhật tài liệu.

---

## 1. Tải SDK (người dùng tự làm)

1. Mở trang <https://developer.samsung.com/health/sensor/overview.html>.
2. Đăng nhập bằng **Samsung Account** (góc trên phải, mục *Sign in*). Có thể tải
   không cần đăng nhập, nhưng tài khoản developer là bắt buộc cho các bước partner về sau.
3. Kéo xuống mục **SDK download** và bấm vào **Samsung Health Sensor SDK v1.4.x**
   (khoảng 70 KB). Đọc và đồng ý license nếu được hỏi.
4. Giải nén file zip (bản 1.4.1 có cấu trúc dưới đây):
   - `1.4.1/libs/samsung-health-sensor-api-1.4.1.aar`: **file cần lấy**.
   - `1.4.1/docs/`: link tới Programming Guide và API Reference online.
   - `1.4.1/sample-codes/`: link tới các ứng dụng mẫu.
5. (Tùy chọn, nên làm) Tải code mẫu của **EDA Code Lab**:
   <https://developer.samsung.com/codelab/health/electrodermal-activity.html>, nút
   *Download* ở phần "Set up your project". Mẫu này (`EDATracking`) giúp đối chiếu
   cách gọi API thật.

## 2. Đưa file cho Claude (trong phiên cloud này)

- Đính kèm file zip SDK, hoặc riêng file `.aar`, vào tin nhắn chat. Nếu có zip Code Lab
  thì đính kèm luôn.
- Claude sẽ đặt file vào `android/watch-app/libs/samsung-health-sensor-api-1.4.1.aar`, bật
  backend `samsung`, đối chiếu tên `ValueKey`/`HealthTrackerType` trong AAR với code,
  rồi build lại.
- File chỉ nằm trong container của phiên và **không được push lên GitHub**.

### Nếu bạn build trên máy mình (Android Studio)

Tự chép file vào `android/watch-app/libs/` rồi *Sync Gradle*. Gradle tự nhận ra AAR và
chuyển sang backend `samsung`. Log build có dòng `[watch-app] Sensor backend: samsung`.

## 3. Bật Developer Mode cho Health Sensor Service (trên đồng hồ)

SDK chỉ trả dữ liệu cho **app partner đã đăng ký**: package name và chữ ký SHA-256
phải khớp với thông tin Samsung lưu. Khi đang phát triển, bật Developer Mode để bỏ
qua bước kiểm tra này:

1. Trên Watch8 Classic: **Settings → Apps**.
2. Kéo xuống, chọn **Health Sensor Service**. Firmware cũ hơn có thể hiển thị tên
   *Health Platform*.
3. Chạm vào **vùng tiêu đề "Health Sensor Service" khoảng 10 lần**.
4. Nút **Developer mode** hiện ra dưới số phiên bản. Chạm vào nút này.
5. Đồng ý *Samsung Health Partner Service & SDK License* và bật Developer mode.

Lỗi `SDK_POLICY_ERROR` nghĩa là Developer Mode chưa bật, hoặc package/chữ ký không
khớp, hoặc policy SDK chưa tải về đồng hồ (cần kết nối mạng).

> Developer Mode chỉ dùng để test và debug. Muốn phân phối app (kể cả cho người tham
> gia nghiên cứu ngoài nhóm) thì phải xin **Samsung partner approval**:
> <https://developer.samsung.com/health/sensor/process.html>.

## 4. Bật Developer Options và ADB trên đồng hồ

1. **Settings → About watch → Software information**, chạm **Software version** 5–7 lần.
2. **Settings → Developer options**: bật **ADB debugging** và **Debug over Wi-Fi**.
3. Trên máy tính cùng mạng Wi-Fi: `adb pair <ip>:<pair-port>` (nhập mã từ màn hình
   *Pair new device*), rồi `adb connect <ip>:<port>`.
4. Cài app: `adb install -r android/watch-app/build/outputs/apk/debug/*.apk`.

Emulator **không** hỗ trợ Health Sensor SDK. Dữ liệu thật chỉ lấy được trên đồng hồ.

## 5. Quyền (permissions) theo phiên bản Android

Watch8 Classic chạy Wear OS 6 (Android 16, API 36). App target API 36.

| Tracker | Android 16+ (target 36) | Android ≤ 15 |
|---|---|---|
| `EDA_CONTINUOUS`, `PPG_CONTINUOUS` | `com.samsung.android.hardware.sensormanager.permission.READ_ADDITIONAL_HEALTH_DATA` | `BODY_SENSORS` |
| `HEART_RATE_CONTINUOUS` | `android.permission.health.READ_HEART_RATE` | `BODY_SENSORS` |
| `SKIN_TEMPERATURE_CONTINUOUS` | `android.permission.health.READ_SKIN_TEMPERATURE` | `BODY_SENSORS` |
| `ACCELEROMETER_CONTINUOUS` | `ACTIVITY_RECOGNITION` | `ACTIVITY_RECOGNITION` |

App khai báo đủ các quyền trên trong `AndroidManifest.xml` (quyền cũ dùng
`maxSdkVersion` khi phù hợp) và xin quyền runtime theo `Build.VERSION.SDK_INT`.

## 6. API đã xác minh với AAR 1.4.1

Các chữ ký dưới đây được đối chiếu bằng `javap` trên AAR và với API reference online.
`SamsungSensorSource.kt` dùng đúng các chữ ký này.

- Kết nối: `HealthTrackingService(ConnectionListener, Context)`, `connectService()` và
  `disconnectService()`. Listener có `onConnectionSuccess()`, `onConnectionEnded()` và
  `onConnectionFailed(HealthTrackerException)`. Mã lỗi: `PACKAGE_NOT_INSTALLED = 0` và
  `OLD_PLATFORM_VERSION = 1`. Có `hasResolution()` và `resolve(Activity)`; `resolve` cần quyền INTERNET.
- Capability: `getTrackingCapability().getSupportHealthTrackerTypes()` và `getVersion()`.
- Tracker: `getHealthTracker(HealthTrackerType)`. Riêng PPG dùng
  `getHealthTracker(PPG_CONTINUOUS, Set<PpgType>)` với `GREEN, IR, RED`. Các phương thức:
  `setEventListener`, `unsetEventListener` và `flush(): Boolean`.
- `TrackerEventListener`: `onDataReceived(List<DataPoint>)`, `onFlushCompleted()` và
  `onError(TrackerError)`. `TrackerError` gồm `PERMISSION_ERROR` và `SDK_POLICY_ERROR`.
- `DataPoint.getValue(ValueKey<T>)` và `DataPoint.getTimestamp()` (epoch ms).
- AAR khai báo sẵn `<queries>` cho `com.samsung.android.service.health` và Galaxy Store
  (manifest merge tự thêm). `minSdk` của AAR là 26.

| Tracker | ValueKey (kiểu) | Ý nghĩa STATUS → `quality_flag` |
|---|---|---|
| EDA | `EdaSet.SKIN_CONDUCTANCE` (Float, **µS**), `EdaSet.STATUS` | 0 bình thường → VALID; −5 tháo khỏi tay → NO_CONTACT; −10 tín hiệu kém → LOW_QUALITY |
| HR | `HeartRateSet.HEART_RATE` (Int, bpm), `HEART_RATE_STATUS` | 1 → VALID; 0 đang khởi tạo → LOW_QUALITY; −2 cử động → MOTION; −3 tháo → NO_CONTACT; −8/−10 PPG yếu → LOW_QUALITY; −999 cảm biến ưu tiên khác chạy → INVALID |
| IBI | `HeartRateSet.IBI_LIST`, `IBI_STATUS_LIST` (List<Int>, ms) | 0 → VALID; −1 → INVALID. Cả lô IBI nằm ở data point đầu tiên. |
| PPG | `PpgSet.PPG_GREEN/IR/RED` (Int, ADC raw), `GREEN/IR/RED_STATUS` | 0 → VALID; −1 (cảm biến ưu tiên khác chạy) → INVALID |
| Gia tốc | `AccelerometerSet.ACCELEROMETER_X/Y/Z` (Int, raw, không gồm trọng lực) | không có status → VALID |
| Nhiệt độ da | `SkinTemperatureSet.OBJECT_TEMPERATURE`, `AMBIENT_TEMPERATURE` (Float, °C), `STATUS` | 0 → VALID; −1 → INVALID |

Mã gốc luôn được lưu ở cột `raw_status`, nên có thể ánh xạ lại khi phân tích.

**Batching:** khi màn hình tắt, Health Platform gom dữ liệu theo lô (ví dụ HR khoảng 600 mẫu
mỗi 10 phút). Recorder gọi `flush()` mỗi 60 s và khi dừng phiên, đồng thời lưu cả
timestamp SDK lẫn thời điểm nhận.

### 6.1. Xung đột PPG ↔ HR (đo trên thiết bị thật, 2026-12-05)

Thiết bị: SM-L500, Android 17 (API 37), build `L500XXU2BZJ7`, Health Sensor Service
(app) 1.8.00.07, capability version `1.4.01.00`. Đồng hồ đeo trên tay, ngồi yên.

| Tracker bật cùng lúc | `HEART_RATE_STATUS` | PPG status (g / ir / r) |
|---|---|---|
| HR + PPG(GREEN, IR, RED) | 0 khoảng 26 s, sau đó −10 liên tục; hr = 0; IBI status −1 | −1 / 0 / 0, giá trị green ≈ 0 |
| HR + PPG(GREEN) | như trên | −1 / −1 / −1 |
| HR + PPG(IR, RED) | như trên | −1 / 0 / 0 |
| **HR, không có PPG** | 0 khoảng 10 s, sau đó **1**; hr ≈ 77; IBI status 0 | — |
| PPG(GREEN, IR, RED), không có HR | — | −1 / 0 / 0 |

Kết luận:
- Bật `PPG_CONTINUOUS` với **bất kỳ** kênh nào cũng làm HR/IBI hỏng. HR/IBI là tín hiệu chính,
  nên `SamsungSensorSource.start()` bỏ PPG khi có HR và ghi event `SENSOR_ERROR`
  với mã `PPG_SKIPPED_HR_CONFLICT`.
- Kênh green luôn là −1, kể cả khi app không bật HR. Có thể do Samsung Health đang dùng đèn
  xanh để đo nhịp tim nền. Chưa thử khi tắt đo HR liên tục trong Samsung Health.
- SDK vẫn trả `GREEN_STATUS = −1` cho kênh không được xin. `raw_status` của PPG là status
  xấu nhất trong ba kênh, nên PPG chạy một mình sẽ bị đánh dấu INVALID dù IR/RED vẫn tốt.

**Cần kiểm chứng trên thiết bị** ([checklist](device-validation-checklist.md)): tần số thực
tế, hành vi khi tắt màn hình, công thức đổi gia tốc raw sang m/s² (tài liệu Samsung có
nhắc `9.81 / (16383.75 / 4.0) * value`, chưa xác nhận) và thời lượng pin.

SDK 1.4.x yêu cầu Health Sensor Service ≥ 1.6.5. Service cũ hơn sẽ báo lỗi
`OLD_PLATFORM_VERSION`; nút "Cài/cập nhật Health Sensor Service" trong Diagnostics sẽ mở Store.
