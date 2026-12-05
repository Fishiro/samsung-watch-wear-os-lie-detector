package dev.wearpolygraph.watch.ui

/**
 * Điều khoản tham gia v1, bản rút gọn cho màn tròn. Nguồn chuẩn: docs/terms.md
 * (đổi nội dung thì tăng phiên bản ở cả hai nơi và RecordingController.TERMS_VERSION).
 */
object Terms {
    const val VERSION = "v1"

    val items: List<Pair<String, String>> = listOf(
        "1. Mục đích" to "Ghi phản ứng sinh lý theo từng câu hỏi để so với baseline của chính bạn.",
        "2. Dữ liệu ghi" to "Nhịp tim, IBI, EDA, gia tốc, nhiệt độ da. Micro chỉ để vẽ sóng: không ghi âm, không lưu.",
        "3. Không kết luận nói dối" to "Kết quả chỉ là mức lệch so với baseline. Căng thẳng, cử động cũng làm tín hiệu đổi.",
        "4. Tự nguyện" to "Dừng bất kỳ lúc nào: vuốt lên → Dừng, hoặc báo người điều phối.",
        "5. Ẩn danh" to "Chỉ dùng mã người tham gia; danh tính lưu riêng.",
        "6. Lưu và truyền" to "Chỉ trên đồng hồ và máy tính đã ghép, kết nối mã hóa, không gửi lên Internet.",
        "7. Xóa dữ liệu" to "Yêu cầu xóa bất kỳ lúc nào.",
    )
}
