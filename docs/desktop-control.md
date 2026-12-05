# Điều khiển đồng hồ từ app desktop

Đồng hồ là máy đo. Mọi thao tác (bắt đầu, marker, dừng, lấy dữ liệu, xóa) làm trên app desktop
(`python -m polygraph_analysis desktop` hoặc `Polygraph.exe`). Kênh duy nhất là **ADB Wireless
debugging**.

## Bảo mật

| Lớp | Cơ chế |
|---|---|
| Ghép nối | Mã 6 số một lần (SPAKE2) qua "Ghép nối bằng mã" trên đồng hồ; app không lưu mã. |
| Truyền | Kết nối ADB TLS; chỉ máy đã ghép (khóa `~/.android/adbkey`) mới vào được. |
| Lệnh trên đồng hồ | `ControlReceiver` và alias `RemoteStart` đều khai báo `android:permission="android.permission.DUMP"`: chỉ ADB shell/hệ thống có quyền này, app khác trên đồng hồ không gửi lệnh được. Mở app từ launcher thì bỏ qua mọi tham số. |
| Kiểm tra đầu vào | Whitelist giống nhau ở desktop (`desktop/watch.py`) và đồng hồ (`RemoteCommand.kt`): mã `P001`, câu `Q01`, loại marker cố định, `session_id` dạng UUID, ghi chú bỏ ký tự điều khiển, tối đa 200 ký tự. |
| Chống chèn lệnh | Desktop gọi `adb` bằng danh sách tham số; lệnh chạy trên đồng hồ được quote từng tham số bằng `shlex.quote`. Có test. |
| Toàn vẹn dữ liệu | Lấy về bằng `tar`, so SHA-256 từng tệp với `sha256sum` trên đồng hồ; lệch thì báo lỗi, không ghi đè. Lưu `SHA256SUMS` cạnh dữ liệu. Chỉ cho xóa trên đồng hồ khi bản trên máy còn khớp. |
| Mạng | App desktop không mở cổng nào. Đồng hồ giữ Wi-Fi khi đang ghi để ADB không rớt. |
| Đồng ý | Lệnh bắt đầu chỉ hiện màn đồng ý toàn màn hình; phiên chỉ ghi sau khi người tham gia nhấn Đồng ý trên đồng hồ. Lưu `consent_terms_version`. |

Giới hạn: `run-as` chỉ chạy với bản **debug** của app đồng hồ.

## Lệnh

Gói `dev.wearpolygraph.recorder`. Kết quả broadcast: `result=1` OK, `result=2` lỗi, `data` là thông điệp.

| Lệnh | Gửi bằng | Tham số | Ghi chú |
|---|---|---|---|
| start | `am start -n <pkg>/dev.wearpolygraph.watch.RemoteStart` | `cmd=start`, `participant=P001`, `consent=true` | Bật màn hình, hiện màn đồng ý. Không trả kết quả: theo dõi `live.json`. |
| ping | broadcast `.remote.ControlReceiver` | `cmd=ping` | Desktop gửi mỗi 5 s; quá 20 s không có ping khi đang đo thì đồng hồ báo "mất máy tính". |
| cancel | broadcast | `cmd=cancel` | Hủy yêu cầu đồng ý đang chờ. |
| end_baseline | broadcast | `cmd=end_baseline` | |
| mark | broadcast | `cmd=mark`, `type`, `question`, `category`, `note` | Trả `data="<event_id> <wall_ms>"`; event ghi `source=DESKTOP`. |
| stop | broadcast | `cmd=stop` | Chờ flush cuối rồi trả kết quả. |
| delete | broadcast | `cmd=delete`, `session=<uuid>` | Từ chối nếu là phiên đang ghi. |

## Trạng thái trực tiếp: `files/live.json`

Ghi mỗi giây khi đang đo (và khi có ping/lệnh), ghi kiểu nguyên tử (tệp tạm rồi đổi tên).
Đọc bằng `adb exec-out run-as <pkg> cat files/live.json`.

```json
{"v":1,"updated_wall_ms":0,"state":"IDLE|AWAITING_CONSENT|CONSENT_DECLINED|BASELINE|RUNNING|STOPPING|STOPPED",
 "session_id":"…","participant_code":"P007","start_wall_ms":0,"battery_pct":70,"error":null,
 "last_event":{"event_type":"ANSWER_START","question_id":"Q01","question_category":"NEUTRAL","source":"DESKTOP","timestamp_wall_ms":0},
 "sensors":{"HEART_RATE":{"hz":1.0,"valid_ratio":1.0,"delay_ms":20,"total":120,"last":[78.0]}}}
```

## Âm báo

Sau "Xong câu", desktop chờ 5 s rồi so cửa sổ trả lời với baseline của chính người tham gia:
robust z = (trung vị cửa sổ − trung vị baseline) / (1,4826 × MAD baseline), cho nhịp tim và EDA.
|z| ≥ 2 ở bất kỳ tín hiệu nào thì phát âm "vượt ngưỡng", ngược lại "trong ngưỡng"; mỗi âm lặp 2 lần.
Đây chỉ là mức lệch sinh lý, **không phải kết luận nói dối hay nói thật**. Âm thanh: MIT, xem `CREDITS.md`.
