"""Văn bản hiển thị trong app desktop. Điều khoản: cùng bản v1 với đồng hồ (nguồn chuẩn docs/terms.md)."""

TERMS_VERSION = "v1"

TERMS = [
    ("Mục đích", "Ghi phản ứng sinh lý theo từng câu hỏi để so với baseline của chính người tham gia, phục vụ nghiên cứu."),
    ("Dữ liệu ghi", "Nhịp tim, IBI, EDA (độ dẫn da), gia tốc, nhiệt độ da. Micro trên đồng hồ chỉ đo độ lớn âm thanh để vẽ "
                    "sóng trang trí: không ghi âm, không lưu, không gửi đi. Không ghi hình hay vị trí."),
    ("Không kết luận nói dối", "Kết quả chỉ là mức lệch so với baseline. Căng thẳng, cử động, cà phê, thiếu ngủ cũng làm "
                               "tín hiệu thay đổi. Không dùng cho tuyển dụng, kỷ luật, pháp lý hay chẩn đoán y tế."),
    ("Tự nguyện", "Người tham gia có thể dừng bất kỳ lúc nào trên đồng hồ (vuốt lên → Dừng) hoặc báo người điều phối."),
    ("Ẩn danh", "Chỉ dùng mã người tham gia (ví dụ P007). Bảng liên kết mã và danh tính lưu riêng."),
    ("Lưu trữ và truyền", "Dữ liệu chỉ nằm trên đồng hồ và máy tính đã ghép; truyền qua kết nối mã hóa trong mạng nội bộ, "
                          "kiểm tra SHA-256; không gửi lên Internet."),
    ("Xóa dữ liệu", "Người tham gia có thể yêu cầu xóa bất kỳ lúc nào; phiên trên đồng hồ và trên máy đều xóa được."),
]

CREDITS = [
    ("SS Watch8 Lie Detector (dự án này)", "PolyForm Noncommercial 1.0.0 · © 2026 NguyenDuQui · cấm dùng thương mại, phải giữ ghi công"),
    ("Be Vietnam Pro (font)", "SIL Open Font License 1.1 · The Be Vietnam Pro Project Authors"),
    ("Material Symbols Rounded (icon)", "Apache License 2.0 · Google"),
    ("PySide6 / Qt for Python", "LGPL v3"),
    ("pyqtgraph", "MIT"),
    ("Âm báo", "MIT · © 2026 Arach Tchoupani · github.com/arach/peal (xem CREDITS.md)"),
    ("Samsung Health Sensor SDK", "Giấy phép Samsung · không đi kèm mã nguồn"),
]

DISCLAIMER = ("Chỉ báo phản ứng sinh lý khác baseline cá nhân. Không phải kết luận nói dối; "
              "cử động, nói, cà phê, căng thẳng đều làm tín hiệu thay đổi.")
