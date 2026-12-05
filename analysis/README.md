# analysis — phân tích ngoại tuyến (Giai đoạn 1, không AI)

Package Python `polygraph_analysis` đọc thư mục phiên do đồng hồ ghi (định dạng ở
[docs/data-dictionary.md](../docs/data-dictionary.md)), kiểm tra theo `schemas/`, tính
baseline cá nhân, phân đoạn cửa sổ theo câu hỏi, trích xuất đặc trưng và tạo báo cáo.

> Kết quả chỉ mô tả **phản ứng sinh lý khác baseline**. Package không tính và không báo
> cáo bất kỳ "điểm nói dối" nào.

## Cài đặt

```bash
cd analysis
python3 -m venv .venv
.venv/bin/pip install -e ".[dev]"
```

## Dùng

```bash
# Sinh một phiên GIẢ để thử pipeline
.venv/bin/python -m polygraph_analysis synth /tmp/demo --movement-at 60

# Kiểm tra định dạng
.venv/bin/python -m polygraph_analysis validate <session_dir>

# Bảng đặc trưng theo câu hỏi
.venv/bin/python -m polygraph_analysis features <session_dir> --csv features.csv

# Báo cáo Markdown + HTML + timeline.png + CSV (mặc định ghi vào <session_dir>/report)
.venv/bin/python -m polygraph_analysis report <session_dir>
```

Dữ liệu thật từ đồng hồ: `tools/pull_sessions.sh` (xem [docs/setup.md](../docs/setup.md)).

## Module

| Module | Vai trò |
|---|---|
| `schema` | Nạp JSON Schema ở `schemas/`, liệt kê file/cột theo cảm biến |
| `ingestion` | `load_session()`, `validate_session()`; thêm cột `t` (giây từ đầu phiên, ưu tiên timestamp SDK) |
| `quality` | Độ phủ, khoảng mất dữ liệu, cường độ và cờ chuyển động (robust median/MAD) |
| `preprocessing` | Lọc thông thấp, nội suy lưới đều, tách EDA tonic/phasic (xấp xỉ) |
| `features` | Baseline (median, MAD, p5/p10/p90/p95), cửa sổ pre/listening/answer/recovery, đặc trưng HR/IBI/RMSSD/EDA/nhiệt độ/chuyển động, robust z-score, thời gian hồi phục |
| `reports` | Báo cáo kèm cảnh báo giới hạn diễn giải và danh sách yếu tố gây nhiễu |
| `synthetic` | Sinh phiên giả đúng định dạng recorder (có thể cài phản ứng) |

Mọi tham số (độ dài cửa sổ, ngưỡng đỉnh EDA, ngưỡng chuyển động) nằm trong
`WindowParams` / đối số hàm và **chỉ là giá trị khởi đầu**: cần hiệu chỉnh bằng pilot (M3).

## Test

```bash
.venv/bin/ruff check . && .venv/bin/python -m pytest
```

`tests/test_kotlin_output.py` kiểm tra chéo phiên do module Kotlin `core` sinh ra; chạy
`cd android && ./gradlew :core:test` trước, nếu không test này được bỏ qua.
