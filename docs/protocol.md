# Quy trình phiên ghi (protocol pilot-0.1)

Tóm tắt thao tác từ [plan.md §3–5](plan.md), gắn với giao diện app hiện tại.
Thời lượng và cấu trúc dưới đây là **tham số thử nghiệm**, không phải chuẩn pháp y.

## Trước phiên
1. Giải thích mục đích nghiên cứu, loại dữ liệu thu thập, thời gian lưu và quyền dừng bất kỳ
   lúc nào. Lấy đồng ý tự nguyện (xem [ethics-privacy.md](ethics-privacy.md)).
2. Ghi các yếu tố gây nhiễu: vận động gần đây, caffeine, nicotine, thuốc, thiếu ngủ,
   nhiệt độ phòng, căng thẳng trước phiên. Bản M1 ghi trên giấy hoặc bảng tính theo mã người
   tham gia; M2 sẽ nhập trên điện thoại vào `session.json`.
3. Đeo đồng hồ trên cổ tay, cách xương cổ tay khoảng 1 ngón tay, dây vừa đủ chặt. Ngồi yên.
4. Không tiến hành nếu người tham gia không thoải mái hoặc không đồng ý.

## Trong phiên (trên đồng hồ)

| Bước | Thao tác trên app | Event ghi lại |
|---|---|---|
| Tạo phiên | **Phiên mới** → chọn mã `P###` → bật **Đã có đồng ý** → **Bắt đầu** | `SYSTEM/STATE_CHANGED`, `SENSOR_STARTED`, `BASELINE_START` |
| Baseline | Ngồi yên, không nói, 3–5 phút | — |
| Hết baseline | **Kết thúc baseline** | `BASELINE_END` |
| Mỗi câu hỏi | Chọn nhóm (chạm dòng `Q01 · NEUTRAL` để đổi) → **Bắt đầu câu hỏi** khi bắt đầu đọc câu hỏi → **Bắt đầu trả lời** → **Kết thúc trả lời** (tự sang câu tiếp) | `QUESTION_START`, `ANSWER_START`, `ANSWER_END` với `question_id`, `question_category` |
| Hồi phục | Chờ khoảng 15–20 s giữa các câu | — |
| Sự kiện bất thường | **Cử động**, **Ghi chú**, **Hỏi thêm**, **Gián đoạn**, **Chỉnh đồng hồ** | `MOVEMENT`, `NOTE`, `FOLLOW_UP`, `DISTRACTION`, `SENSOR_ADJUSTMENT` |
| Kết thúc | **Dừng phiên** → **Dừng và lưu** | `STOPPING` → `STOPPED`, `session.json` có `end_time` |

Mỗi lần bấm nút đồng hồ rung nhẹ để xác nhận đã ghi.

### Nhóm câu hỏi
- **NEUTRAL**: câu trung tính, đáp án đơn giản và đã biết ("Bạn đang ngồi phải không?").
- **COMPARISON**: câu so sánh theo thiết kế CQT. Không đơn giản là "câu hiển nhiên", xem plan.md §4.3.
- **RELEVANT**: câu trực tiếp về vấn đề đang nghiên cứu.
- `KNOWN_TRUTH` / `KNOWN_FALSE` chỉ dùng trong thí nghiệm có nhãn độc lập (M5). Nhãn
  `answer_ground_truth` **không** nhập trên đồng hồ, vì người bấm nút không được biết nhãn.

Giai đoạn hiệu chuẩn đầu (M3) **không** yêu cầu người tham gia nói dối. Chỉ dùng
NEUTRAL, nhiệm vụ nhận thức (tính nhẩm) và nghỉ hồi phục.

### Nguyên tắc
- Giữ nguyên thứ tự câu hỏi giữa những người tham gia khi làm thí nghiệm so sánh.
- Bấm marker đúng lúc. Lệch vài giây làm sai cửa sổ phân tích.
- Không hiển thị hay nói với người tham gia bất kỳ "kết quả" nào trong phiên.

## Sau phiên
1. `tools/pull_sessions.sh`, rồi kiểm tra bằng `python -m polygraph_analysis validate`.
2. `python -m polygraph_analysis report <session_dir>`. Đọc phần chất lượng tín hiệu trước.
3. Lưu bảng yếu tố gây nhiễu cạnh dữ liệu (theo mã người tham gia, không lưu tên).

## Cửa sổ phân tích mặc định (analysis/features.py)

| Cửa sổ | Khoảng |
|---|---|
| `pre` | 5 s trước `QUESTION_START` |
| `listening` | `QUESTION_START` → `ANSWER_START` |
| `answer` | `ANSWER_START` → `ANSWER_END` |
| `recovery` | 15 s sau `ANSWER_END` |

Cần xác định lại bằng dữ liệu pilot (độ trễ EDA thường 1–3 s, HR phản ứng chậm hơn).
