# Từ điển dữ liệu (schema_version 1.0)

Mỗi phiên ghi là một thư mục `sessions/<session_id>/`:

```
<session_id>/
├── session.json                 # metadata phiên (ghi lúc bắt đầu, cập nhật khi kết thúc)
├── events.jsonl                 # mỗi dòng một event marker (append-only)
├── samples_eda.csv
├── samples_heart_rate.csv
├── samples_ibi.csv
├── samples_ppg.csv
├── samples_accelerometer.csv
└── samples_skin_temperature.csv
```

JSON Schema chính thức nằm ở `schemas/`; thư mục `schemas/examples/session-example/`
là một phiên mẫu hợp lệ dùng cho test cả Kotlin lẫn Python.

## 1. Thời gian

| Trường | Ý nghĩa |
|---|---|
| `timestamp_wall_ms` | Giờ lịch (epoch ms, UTC) lúc app **nhận** mẫu/sự kiện. Dùng để hiển thị và đối chiếu. Có thể nhảy nếu đồng hồ hệ thống bị chỉnh. |
| `timestamp_elapsed_ns` | Đồng hồ đơn điệu `SystemClock.elapsedRealtimeNanos()` lúc nhận. **Dùng để tính khoảng thời gian**. Chỉ so sánh được trong cùng một lần khởi động thiết bị. |
| `sensor_timestamp_ms` | Timestamp do SDK gắn cho mẫu (`DataPoint.timestamp`, epoch ms). Khi màn hình tắt, SDK trả theo lô nên thời điểm nhận có thể trễ hàng phút; khi phân tích **ưu tiên trường này**. |

`session.json` lưu cặp `start_wall_ms` / `start_elapsed_ns` để quy đổi giữa hai đồng hồ.

## 2. `session.json`

| Trường | Kiểu | Ghi chú |
|---|---|---|
| `schema_version` | string | `"1.0"` |
| `session_id` | string (UUID) | |
| `participant_code` | string | Mã ẩn danh, ví dụ `P001`. **Không** ghi tên thật. |
| `protocol_version` | string | Ví dụ `pilot-0.1` |
| `consent` | boolean | Bắt buộc `true` mới được bắt đầu phiên |
| `consent_terms_version` | string/null | Phiên bản điều khoản người tham gia nhấn Đồng ý trên đồng hồ (ví dụ `v1`) |
| `app_version` | string | |
| `device` | object | `model`, `manufacturer`, `os_version`, `build_fingerprint`, `sdk_version` (Health Sensor SDK/Service, `null` nếu không lấy được), `sensor_backend` (`samsung`/`fake`) |
| `start_time` / `end_time` | string ISO-8601 | `end_time` là `null` cho tới khi dừng |
| `start_wall_ms`, `start_elapsed_ns` | integer | |
| `end_wall_ms`, `end_elapsed_ns` | integer \| null | |
| `sensors_requested` | string[] | Các `sensor_type` yêu cầu |
| `sensors_available` | string[] | Các `sensor_type` thiết bị hỗ trợ |
| `environment` | object | `room_temperature_c`, `posture`, `notes` |
| `confounders` | object | `caffeine`, `nicotine`, `recent_exercise`, `medication`, `poor_sleep` (boolean \| null), `notes` |
| `end_reason` | string \| null | `USER_STOP`, `ERROR`, `APP_KILLED_RECOVERED`, ... |

## 3. `events.jsonl`

| Trường | Kiểu | Ghi chú |
|---|---|---|
| `event_id` | string (UUID) | |
| `session_id` | string | |
| `event_type` | enum | `QUESTION_START`, `ANSWER_START`, `ANSWER_END`, `FOLLOW_UP`, `DISTRACTION`, `MOVEMENT`, `SENSOR_ADJUSTMENT`, `NOTE`, `BASELINE_START`, `BASELINE_END`, `SYSTEM` |
| `timestamp_wall_ms`, `timestamp_elapsed_ns` | integer | |
| `source` | enum | `WATCH`, `PHONE`, `DESKTOP` (lệnh từ app desktop qua ADB), `SYSTEM` |
| `question_id` | string \| null | Ví dụ `Q01` |
| `question_category` | enum \| null | `NEUTRAL`, `COMPARISON`, `RELEVANT`, `KNOWN_TRUTH`, `KNOWN_FALSE` |
| `answer_ground_truth` | boolean \| null | Chỉ dùng trong thí nghiệm có nhãn độc lập |
| `operator_note` | string | |
| `system_code` | string \| null | Với `SYSTEM`: `STATE_CHANGED`, `SENSOR_CONNECTED`, `SENSOR_ERROR`, `SENSOR_DISCONNECTED`, `FLUSH`, `BATTERY`, ... |
| `detail` | object \| null | Dữ liệu phụ của event `SYSTEM` (ví dụ `{"from":"BASELINE","to":"RUNNING"}`, `{"battery_pct":81}`) |

## 4. Các file `samples_<sensor>.csv`

Tất cả có chung các cột đầu:

| Cột | Ý nghĩa |
|---|---|
| `timestamp_wall_ms` | xem mục 1 |
| `timestamp_elapsed_ns` | xem mục 1 |
| `sensor_timestamp_ms` | xem mục 1 (rỗng nếu SDK không cung cấp) |
| `quality_flag` | `VALID`, `LOW_QUALITY`, `NO_CONTACT`, `MOTION`, `INVALID`, `UNKNOWN` |
| `raw_status` | Mã trạng thái gốc từ SDK (số nguyên, rỗng nếu không có). Giữ lại để truy vết vì ánh xạ sang `quality_flag` có thể còn thay đổi. |

Cột riêng theo cảm biến (đơn vị là "SDK-defined" cho tới khi xác minh trên thiết bị):

| File | Tần số danh nghĩa | Cột riêng |
|---|---|---|
| `samples_eda.csv` | 1 Hz | `skin_conductance` |
| `samples_heart_rate.csv` | 1 Hz | `heart_rate_bpm` |
| `samples_ibi.csv` | theo nhịp | `ibi_ms`, `ibi_status` (một dòng mỗi IBI; tách từ `IBI_LIST` của SDK) |
| `samples_ppg.csv` | 25 Hz | `ppg_green`, `ppg_ir`, `ppg_red` |
| `samples_accelerometer.csv` | 25 Hz | `acc_x`, `acc_y`, `acc_z` |
| `samples_skin_temperature.csv` | theo event | `object_temperature_c`, `ambient_temperature_c` |

Giá trị thiếu được ghi là ô rỗng. Dấu thập phân là dấu chấm. Encoding UTF-8, xuống dòng `\n`.

## 5. Nguyên tắc

- Không bao giờ xóa hay sửa dữ liệu gốc; mọi lọc/loại bỏ được thực hiện ở bước phân tích
  và ghi lại bằng cờ.
- Không có trường nào tên "lie", "deception score" hoặc tương tự.
