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
4. Giải nén file zip. Bên trong có:
   - `Documents/`: Programming Guide và API Reference (HTML).
   - `Library/` (hoặc `libs/`): **`samsung-health-sensor-api.aar`**, file cần lấy.
   - `Sample apps/`: ứng dụng mẫu.
5. (Tùy chọn, nên làm) Tải code mẫu của **EDA Code Lab**:
   <https://developer.samsung.com/codelab/health/electrodermal-activity.html>, nút
   *Download* ở phần "Set up your project". Mẫu này (`EDATracking`) giúp đối chiếu
   cách gọi API thật.

## 2. Đưa file cho Claude (trong phiên cloud này)

- Đính kèm **`samsung-health-sensor-api.aar`** vào tin nhắn chat. Nếu có zip Code Lab
  thì đính kèm luôn.
- Claude sẽ đặt file vào `android/watch-app/libs/samsung-health-sensor-api.aar`, bật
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

## 6. Những điểm API đã biết (cần xác nhận lại khi có AAR)

- Kết nối: `HealthTrackingService(ConnectionListener, Context).connectService()`.
  Listener có `onConnectionSuccess()`, `onConnectionEnded()` và
  `onConnectionFailed(HealthTrackerException)`. Lỗi có thể `hasResolution()` và
  `resolve(activity)`.
- Capability: `trackingCapability.supportHealthTrackerTypes`.
- Tracker: `getHealthTracker(HealthTrackerType.X)`, rồi
  `setEventListener(TrackerEventListener)`, `unsetEventListener()` và `flush()`.
- `TrackerEventListener`: `onDataReceived(List<DataPoint>)`, `onError(TrackerError)`
  và `onFlushCompleted()`.
- `DataPoint.getValue(ValueKey.EdaSet.SKIN_CONDUCTANCE)`, `ValueKey.EdaSet.STATUS` và
  `DataPoint.timestamp` (ms).
- **Batching:** khi màn hình tắt, Health Platform gom dữ liệu theo lô (ví dụ HR khoảng
  600 mẫu mỗi 10 phút). Gọi `flush()` để lấy ngay. Recorder gọi `flush()` khi dừng
  phiên và định kỳ, đồng thời lưu **cả** timestamp của SDK lẫn thời điểm nhận callback.
- **IBI:** toàn bộ IBI của một lô nằm trong data point đầu tiên. Các data point còn
  lại có IBI = null.
- Chưa xác minh (sẽ kiểm khi có AAR): tên `ValueKey` của HeartRateSet, PpgSet,
  AccelerometerSet và SkinTemperatureSet, ý nghĩa mã `STATUS`, đơn vị EDA.
