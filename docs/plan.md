# Wearable Polygraph trên Galaxy Watch8 Classic

## Kế hoạch nghiên cứu, kiến trúc kỹ thuật, quy trình hiệu chuẩn và nguồn tham chiếu

-   **Phiên bản:** 0.1 -- kế hoạch nghiên cứu ban đầu
-   **Thiết bị mục tiêu:** Samsung Galaxy Watch8 Classic
-   **Nền tảng:** Wear OS powered by Samsung
-   **Mục tiêu thực tế:** Thu thập và phân tích phản ứng sinh lý theo
    từng câu hỏi/sự kiện; nghiên cứu xem các mẫu phản ứng có liên hệ với
    trạng thái căng thẳng, tải nhận thức hoặc sự không nhất quán hay
    không.
-   **Không phải mục tiêu đã được chứng minh:** Tạo một thiết bị có thể
    xác định chắc chắn một người đang nói dối.

> **Cảnh báo khoa học:** Nhịp tim tăng, HRV thay đổi, EDA tăng hoặc PPG
> biến đổi không phải dấu hiệu đặc hiệu của nói dối. Chúng có thể xuất
> hiện do lo lắng, vận động, nóng, đau, caffeine, thiếu ngủ, cảm xúc,
> bệnh lý hoặc chính việc bị kiểm tra. Sản phẩm phải báo cáo "phản ứng
> sinh lý bất thường/khác baseline", không được kết luận "nói dối" chỉ
> từ cảm biến.

------------------------------------------------------------------------

## 1. Tóm tắt ý tưởng

Xây dựng ứng dụng Wear OS cho Galaxy Watch8 Classic theo mô hình
**Wearable Polygraph Research System**:

1.  Watch8 thu thập các tín hiệu sinh lý được SDK cho phép.
2.  Người dùng mở một phiên kiểm tra (Session); đồng hồ ghi liên tục
    trong phiên đó.
3.  Người điều phối đánh dấu thời điểm bắt đầu câu hỏi và câu trả lời
    bằng nút trên đồng hồ/điện thoại; về sau có thể bổ sung đồng bộ âm
    thanh hoặc nhận diện giọng nói nếu người tham gia đồng ý.
4.  Phiên kiểm tra bắt đầu bằng giai đoạn nghỉ và câu hỏi trung tính để
    xác lập baseline.
5.  Các câu hỏi kiểm soát/so sánh và câu hỏi liên quan được bố trí theo
    kịch bản có kiểm soát.
6.  Phần mềm phân tích phản ứng trong các cửa sổ thời gian sau mỗi câu
    hỏi, so với baseline và các nhóm câu hỏi khác.
7.  Báo cáo nêu dữ liệu, độ lệch, chất lượng tín hiệu, yếu tố gây nhiễu
    và giới hạn diễn giải.

**Chế độ vận hành đề xuất:** Hybrid -- ghi liên tục theo phiên, không
cần bấm Start/Stop cho từng câu; chỉ đánh dấu từng sự kiện Question /
Answer / Note. Không khuyến nghị ghi 24/7 trong phiên bản đầu vì khó gắn
dữ liệu với ngữ cảnh, tốn pin và tăng dữ liệu nhiễu.

------------------------------------------------------------------------

## 2. Khả năng phần cứng và SDK của Galaxy Watch8

### 2.1. Nguồn cảm biến chính: Samsung Health Sensor SDK

Samsung có tài liệu chính thức và Code Lab dành riêng cho EDA trên
Galaxy Watch8. Đây là nền tảng nên thử đầu tiên thay vì tìm cách đọc cảm
biến bằng API Android chung.

Theo bảng thông số Samsung Health Sensor SDK:

  ------------------------------------------------------------------------
  Tracker          Dạng dữ liệu            Tần số công bố Vai trò nghiên
                                                          cứu
  ---------------- ---------------- --------------------- ----------------
  EDA continuous   Raw EDA                           1 Hz Phản ứng dẫn
                                                          điện da liên
                                                          quan hoạt động
                                                          tuyến mồ hôi và
                                                          hệ thần kinh tự
                                                          chủ

  Heart rate       Nhịp tim đã xử                    1 Hz Nhịp tim và
  continuous       lý + IBI                               khoảng thời gian
                                                          giữa các nhịp

  PPG continuous   Raw PPG                          25 Hz Phân tích dạng
                   Green/IR/Red                           sóng mạch và
                                                          chất lượng tín
                                                          hiệu

  Accelerometer    Raw X/Y/Z                        25 Hz Phát hiện chuyển
  continuous                                              động, loại/đánh
                                                          dấu đoạn nhiễu

  Skin temperature Nhiệt độ da và          Theo event SDK Biến gây
  continuous       môi trường quanh                       nhiễu/biến thiên
                   đồng hồ                                môi trường
  ------------------------------------------------------------------------

Lưu ý quan trọng:

-   EDA continuous được Samsung ghi rõ chỉ có trên Galaxy Watch8 series
    trở lên.
-   Heart-rate continuous có IBI; tài liệu mô tả dữ liệu ở 1 Hz.
-   PPG continuous là 25 Hz. PPG on-demand có thông số khác (100 Hz),
    nhưng on-demand không phải lựa chọn cho luồng liên tục.
-   ECG là tracker on-demand, 500 Hz theo bảng thông số; không được xem
    là luồng ECG liên tục cho phiên hỏi đáp.
-   Samsung nói dữ liệu SDK dành cho fitness/wellness, không dùng để
    chẩn đoán hoặc điều trị bệnh.
-   Tần số và cách gom dữ liệu cần được xác nhận trên chính Watch8
    Classic, firmware và Health Sensor Service đang cài; không giả định
    mọi thiết bị trả dữ liệu giống nhau.

### 2.2. Nên dùng API nào?

**Ưu tiên:** Samsung Health Sensor SDK cho EDA, PPG, HR/IBI,
accelerometer và skin temperature.

**Vai trò bổ sung:** Android Health Services có
`PassiveMonitoringClient`, `MeasureClient`, `ExerciseClient`. Đây là API
sức khỏe Wear OS tổng quát. `MeasureClient` hợp với phép đo ngắn khi UI
đang hoạt động; `ExerciseClient` được thiết kế cho phiên vận động/ghi
hoạt động; passive monitoring trả dữ liệu theo lô và khoảng thời gian
không cố định. Không nên dùng passive monitoring để giả định có luồng dữ
liệu liên tục, chính xác theo từng giây.

### 2.3. Điều cần kiểm chứng sớm trên thiết bị thật

-   SDK có nhận Watch8 Classic đúng model/firmware không.
-   Quyền truy cập, trạng thái Developer Mode của Health Sensor Service
    và quy trình cấp quyền.
-   EDA có chạy khi màn hình bật/tắt không; tốc độ callback thực tế.
-   PPG/EDA có bị ngắt khi ứng dụng xuống nền, màn hình tắt hoặc đồng hồ
    vào chế độ tiết kiệm pin không.
-   Thời gian pin khi chạy đồng thời các tracker.
-   Cách SDK đánh dấu dữ liệu thiếu, null, lỗi tiếp xúc hoặc mất tín
    hiệu.
-   Có cần đăng ký/được Samsung phê duyệt quyền đối tác cho một số API
    hay không.

------------------------------------------------------------------------

## 3. Ghi liên tục hay bấm nút?

### 3.1. Thiết kế Hybrid

Một phiên điển hình:

1.  Người dùng đeo đồng hồ đúng vị trí, dây vừa đủ chặt.
2.  Mở ứng dụng và bấm **Start Session**.
3.  Ứng dụng bắt đầu đăng ký các continuous tracker được hỗ trợ.
4.  Ghi 3--5 phút nghỉ yên để lấy baseline ban đầu (thời lượng này là
    tham số thử nghiệm, không phải chuẩn pháp y).
5.  Chạy bộ câu hỏi. Không cần bấm nút mỗi khi người tham gia nói.
6.  Người điều phối đánh dấu các mốc:
    -   `QUESTION_START`
    -   `ANSWER_START`
    -   `ANSWER_END`
    -   `FOLLOW_UP`
    -   `DISTRACTION`
    -   `MOVEMENT`
    -   `SENSOR_ADJUSTMENT`
7.  Ghi thêm khoảng hồi phục sau câu trả lời.
8.  Bấm **Stop Session**; đóng tracker, lưu dữ liệu và metadata.

### 3.2. Tại sao phải đánh dấu câu hỏi và câu trả lời?

Dữ liệu sinh lý chỉ có ý nghĩa khi được ghép với mốc thời gian. Nếu nhịp
tim hoặc EDA thay đổi lúc 14:03:12 nhưng không biết lúc đó người tham
gia đang nghe câu hỏi, trả lời, cử động hay bị gián đoạn, hệ thống không
thể gán phản ứng cho đúng sự kiện.

MVP nên có nút đánh dấu thủ công trên đồng hồ hoặc điện thoại. Sau đó có
thể bổ sung: - Đồng bộ âm thanh có sự đồng ý rõ ràng. - Speech-to-text
để nhận diện lượt nói. - Người điều phối xác nhận lại transcript và mốc
thời gian. - Không tự động suy đoán lời nói dối từ giọng nói hoặc nét
mặt.

### 3.3. Ghi 24/7 có nên không?

Không nên dùng làm chế độ mặc định của bản đầu tiên. Ghi cả ngày: - Khó
biết nguyên nhân của mỗi phản ứng. - Tín hiệu chịu ảnh hưởng mạnh bởi
vận động, ngủ, ăn uống, nhiệt độ và hoạt động thường ngày. - Tăng chi
phí pin, lưu trữ và quyền riêng tư. - Không có mốc câu hỏi/đáp án nên
khó tạo dữ liệu huấn luyện có nhãn.

Có thể nghiên cứu một **personal baseline dài hạn** bằng dữ liệu tổng
hợp theo ngày, nhưng phải tách riêng với dữ liệu phiên kiểm tra có kiểm
soát.

------------------------------------------------------------------------

## 4. Baseline, sàn, trần và hiệu chuẩn

### 4.1. Không dùng min/max thô làm sàn và trần

Ý tưởng "ghi sàn và trần" là hợp lý nếu hiểu là xác định vùng phản ứng
cá nhân. Tuy nhiên, không nên lấy giá trị thấp nhất và cao nhất từng ghi
được rồi dùng làm ngưỡng cố định. Một nhịp tim cực đại do đứng lên hoặc
một mẫu EDA lỗi tiếp xúc sẽ làm biên độ sai lệch.

Thay vào đó, lưu phân phối thống kê và các phân vị:

-   **Baseline:** phân phối tín hiệu trong điều kiện nghỉ/ổn định.
-   **Low reference / floor-like range:** vùng thấp của phân phối hợp
    lệ, ví dụ phân vị 5 hoặc 10.
-   **High reference / ceiling-like range:** vùng cao của phân phối hợp
    lệ, ví dụ phân vị 90 hoặc 95 trong các điều kiện thử nghiệm được ghi
    nhãn.
-   **Recovery profile:** tốc độ tín hiệu quay về gần baseline sau một
    sự kiện.
-   **Noise/quality range:** vùng dữ liệu bị nhiễu hoặc không đủ chất
    lượng, không được đưa vào phân tích.

Các phân vị chỉ là lựa chọn thống kê khởi đầu để mô tả dữ liệu; phải
kiểm nghiệm trước khi dùng. "Ceiling" không phải giới hạn sinh lý tối đa
của con người, và "floor" không phải mức thấp nhất có thể.

### 4.2. Bộ hiệu chuẩn nhiều giai đoạn

  -----------------------------------------------------------------------
  Giai đoạn               Nội dung                Mục đích
  ----------------------- ----------------------- -----------------------
  A. Setup                Kiểm tra dây đeo, tư    Giảm nhiễu đo
                          thế, tiếp xúc, nhiệt độ 
                          phòng                   

  B. Resting baseline     Ngồi yên, không nói     Đo phân phối nền ban
                          trong 3--5 phút         đầu

  C. Neutral Q&A          Câu hỏi đơn giản, câu   Đánh dấu phản ứng trong
                          trả lời đã biết         hội thoại bình thường

  D. Cognitive /          Nhiệm vụ tính nhẩm, nhớ Quan sát phản ứng không
  emotional tasks         lại, hoặc câu hỏi có    liên quan đến nói dối
                          mức độ khó khác nhau;   
                          không gây đau/sợ hãi    

  E. Recovery             Nghỉ sau mỗi nhiệm vụ   Đo thời gian hồi phục

  F. Repeat session       Lặp lại ở buổi khác     Kiểm tra độ ổn định
                                                  trong và giữa các ngày
  -----------------------------------------------------------------------

Không nên ép người tham gia nói dối trong giai đoạn hiệu chuẩn đầu tiên.
Trước hết cần biết hệ thống đo có ổn định và có phân biệt được nghỉ, nói
chuyện, chuyển động, tải nhận thức hay không.

### 4.3. Các nhóm câu hỏi

Có thể tham khảo cấu trúc câu hỏi của Comparison Question Test (CQT),
nhưng cần tránh coi nó là phép thử chân lý đã được xác nhận.

1.  **Neutral / Irrelevant:** câu hỏi trung tính, câu trả lời đơn giản
    và đã biết. Ví dụ: "Bạn đang ngồi phải không?", "Tên bạn là ... phải
    không?".
2.  **Comparison / Control:** câu hỏi so sánh được thiết kế trong quy
    trình CQT. Đây không đơn giản là "câu hỏi hiển nhiên"; chúng thường
    liên quan đến hành vi trong quá khứ, có tính nhạy cảm và cách xây
    dựng phụ thuộc quy trình kiểm tra.
3.  **Relevant:** câu hỏi trực tiếp về vấn đề đang xác minh.
4.  **Known-truth / Known-false (trong nghiên cứu thực nghiệm):** câu
    hỏi có đáp án đã được xác minh độc lập, chỉ dùng trong nghiên cứu
    được thiết kế và có kiểm soát.

**Điểm cần sửa trong ý tưởng ban đầu:** Câu hỏi "hôm nay là thứ mấy?"
hoặc "bạn đang đeo đồng hồ?" có thể giúp lấy mốc phản ứng trung tính,
nhưng không tạo ra một "sàn/trần nói dối". Chúng chỉ giúp mô tả phản ứng
với câu hỏi dễ, quen thuộc và ít đe dọa.

### 4.4. Thiết kế thử nghiệm có ground truth

Muốn đánh giá mô hình, cần có nhãn đúng/sai độc lập với tín hiệu sinh
lý. Ví dụ trong một nghiên cứu mô phỏng có đồng thuận: - Một nhiệm vụ có
sự kiện được ghi nhận rõ ràng bằng hệ thống bên ngoài. - Người tham gia
được phân ngẫu nhiên vào điều kiện biết/không biết sự kiện hoặc điều
kiện trả lời trung thực/không trung thực theo kịch bản. - Người đánh giá
nhãn không nhìn dữ liệu cảm biến. - Mô hình không được dùng cùng dữ liệu
để vừa huấn luyện vừa kiểm thử.

Không lấy "EDA tăng" làm nhãn nói dối, vì đó là dùng chính tín hiệu đầu
vào để tự tạo đáp án.

------------------------------------------------------------------------

## 5. Quy trình phiên kiểm tra đề xuất

### 5.1. Trước phiên

-   Thông báo rõ mục đích nghiên cứu, loại dữ liệu thu thập và thời gian
    lưu.
-   Có sự đồng ý tự nguyện; cho phép dừng bất kỳ lúc nào.
-   Ghi các yếu tố có thể gây nhiễu: vận động gần đây, caffeine,
    nicotine, thuốc, thiếu ngủ, nhiệt độ, căng thẳng trước phiên.
-   Đeo đồng hồ đúng vị trí, kiểm tra tiếp xúc và chất lượng tín hiệu.
-   Không tiến hành khi người tham gia không thoải mái hoặc không đồng
    ý.

### 5.2. Trong phiên

-   Start session.
-   Rest baseline.
-   Neutral questions.
-   Comparison/control questions nếu nghiên cứu đúng thiết kế CQT.
-   Relevant questions.
-   Recovery intervals.
-   Gắn marker cho chuyển động, ho, cười, điều chỉnh đồng hồ, gián đoạn
    hoặc mất tín hiệu.
-   Không thay đổi thứ tự câu hỏi tùy tiện giữa người tham gia nếu đang
    làm thí nghiệm so sánh.

### 5.3. Sau phiên

-   Stop trackers.
-   Lưu raw data và metadata.
-   Kiểm tra thiếu dữ liệu và chất lượng cảm biến.
-   Đồng bộ timestamp.
-   Phân đoạn theo từng câu hỏi/đáp án.
-   Chạy phân tích ngoại tuyến trước; chưa cần đưa ra kết luận realtime
    trên đồng hồ.

------------------------------------------------------------------------

## 6. Pipeline xử lý dữ liệu

``` text
Galaxy Watch8 Classic
  ├── EDA continuous (1 Hz)
  ├── Heart rate + IBI (1 Hz)
  ├── PPG continuous (25 Hz)
  ├── Accelerometer (25 Hz)
  └── Skin temperature
          |
          v
Wear OS Collector
  ├── Timestamp monotonic + wall-clock
  ├── Sensor status / quality
  ├── Session ID
  └── Event markers
          |
          v
Local storage on watch
          |
          v
Phone companion app
  ├── Sync raw data
  ├── Session metadata
  ├── Question/answer timeline
  └── Export CSV/JSON
          |
          v
Python analysis service
  ├── Signal quality checks
  ├── Filtering / artifact flags
  ├── Baseline normalization
  ├── Window segmentation
  ├── Feature extraction
  ├── Statistical comparison
  └── Model evaluation
          |
          v
Research report
  ├── Physiological response
  ├── Difference from baseline
  ├── Recovery pattern
  ├── Data quality
  └── Limitations / uncertainty
```

### 6.1. Đồng bộ thời gian

Mỗi mẫu nên lưu: - `session_id` - `sensor_type` - `timestamp_wall_ms`
(thời gian lịch) - `timestamp_elapsed_ns` hoặc monotonic clock tương
đương - `value` / raw payload - `sample_rate_nominal` - `quality_flag` -
`device_model`, `firmware`, `sdk_version`

Dùng monotonic timestamp để tính khoảng thời gian vì đồng hồ hệ thống có
thể bị chỉnh. Wall-clock dùng để hiển thị và đối chiếu sự kiện. Ghi cả
hai và lưu offset đồng bộ.

### 6.2. Cửa sổ phân tích

Không nên áp một cửa sổ duy nhất cho mọi tín hiệu. Có thể bắt đầu thử
nghiệm với: - Pre-question baseline window. - Question listening
window. - Answer window. - Post-answer recovery window.

Thời lượng cửa sổ cần được xác định bằng thử nghiệm pilot, xem độ trễ
cảm biến và đặc tính từng tín hiệu. EDA 1 Hz không thể mô tả biến đổi
cực nhanh; PPG 25 Hz có nhiều mẫu hơn nhưng dễ nhiễu do chuyển động và
tiếp xúc.

### 6.3. Feature vector đề xuất

  Feature                        Mô tả
  ------------------------------ ------------------------------------------------------
  HR mean / median               Nhịp tim trung bình/trung vị trong cửa sổ
  HR delta                       Chênh lệch với baseline cá nhân
  IBI statistics                 Trung bình, độ lệch, phân vị khoảng giữa nhịp
  HRV features                   Chỉ tính khi IBI đủ chất lượng và thời lượng phù hợp
  EDA tonic                      Mức nền dẫn điện da
  EDA phasic                     Thành phần phản ứng nhanh, sau khi xử lý phù hợp
  EDA peak count/amplitude       Số lượng và biên độ đáp ứng hợp lệ
  PPG quality / pulse features   Chỉ dùng khi chất lượng tín hiệu đủ
  Movement intensity             Cường độ chuyển động từ accelerometer
  Skin temperature               Nhiệt độ da/môi trường quanh đồng hồ
  Recovery time                  Thời gian trở lại vùng baseline
  Signal coverage                Tỷ lệ dữ liệu hợp lệ trong cửa sổ

**Không nên** gọi một feature đơn lẻ là "lie score".

### 6.4. Chuẩn hóa cá nhân

So sánh người tham gia với chính baseline của họ, không so trực tiếp
BPM/EDA giữa các cá nhân. Các lựa chọn: - Delta so với median
baseline. - Robust z-score dùng median và MAD. - Percentile rank theo
phân phối baseline. - Mô hình mixed-effects nếu có nhiều phiên/người.

Các thống kê phải bỏ qua đoạn lỗi, chuyển động mạnh hoặc chất lượng tín
hiệu thấp. Không xóa dữ liệu gốc; lưu cờ chất lượng để truy vết.

------------------------------------------------------------------------

## 7. AI/ML: phạm vi hợp lý

### Giai đoạn 1 -- Không dùng AI

-   Vẽ tín hiệu.
-   Tính baseline và độ lệch.
-   So sánh các cửa sổ.
-   Hiển thị recovery và signal quality.
-   Xuất CSV/JSON.

Mục tiêu là chứng minh pipeline thu thập đáng tin cậy.

### Giai đoạn 2 -- Anomaly detection

Huấn luyện mô hình phát hiện một đoạn tín hiệu khác với baseline cá
nhân. Đầu ra nên là: - `response_deviation` - `signal_quality` -
`movement_confounded` - `recovery_status`

Đây là bất thường sinh lý, không phải deception.

### Giai đoạn 3 -- Nghiên cứu phân loại có nhãn độc lập

Chỉ thực hiện khi có dataset thực nghiệm đủ lớn và ground truth độc lập.
Phải tách train/validation/test theo người tham gia hoặc phiên, tránh
leakage. Báo cáo sensitivity, specificity, balanced accuracy,
calibration và confidence intervals; không chỉ báo cáo accuracy.

### Giai đoạn 4 -- Kiểm định ngoài mẫu

Kiểm tra ở người, ngày, điều kiện môi trường và thiết bị khác. Nếu mô
hình chỉ hoạt động với một người trong một buổi, không thể tuyên bố tổng
quát.

------------------------------------------------------------------------

## 8. Kiến trúc phần mềm đề xuất

### 8.1. Watch app (Kotlin)

Trách nhiệm: - UI Start / Pause / Stop. - Khởi tạo Samsung Health Sensor
SDK. - Kiểm tra capability và permission. - Đăng ký continuous
trackers. - Nhận callback và đóng gói sample. - Ghi file cục bộ bền
vững. - Gắn event markers. - Hiển thị trạng thái cảm biến và chất lượng
tín hiệu.

### 8.2. Phone companion app (Kotlin)

Trách nhiệm: - Quản lý phiên và kịch bản câu hỏi. - Hiển thị timeline. -
Đồng bộ dữ liệu từ đồng hồ. - Gắn nhãn do người điều phối nhập. - Export
dữ liệu. - Tùy chọn chạy phân tích nhẹ hoặc gửi tới máy tính/server
riêng.

### 8.3. Analysis service (Python)

Stack gợi ý: - `pandas`, `numpy`: xử lý dữ liệu. - `scipy`: lọc và phân
tích tín hiệu. - `neurokit2`: thử nghiệm phân tích EDA/ECG/PPG nếu phù
hợp với dạng dữ liệu đầu vào. - `scikit-learn`: baseline models và
anomaly detection. - `matplotlib`/`plotly`: biểu đồ và báo cáo.

Không giả định thư viện nào tự động tương thích với định dạng Samsung;
cần adapter và kiểm thử dữ liệu thật.

### 8.4. Cấu trúc repository gợi ý

``` text
wearable-polygraph/
├── android/
│   ├── watch-app/
│   └── phone-app/
├── analysis/
│   ├── ingestion/
│   ├── quality/
│   ├── preprocessing/
│   ├── features/
│   ├── models/
│   └── reports/
├── schemas/
│   ├── sample.schema.json
│   ├── event.schema.json
│   └── session.schema.json
├── datasets/
│   ├── raw/
│   ├── processed/
│   └── labels/
├── docs/
│   ├── protocol.md
│   └── data-dictionary.md
└── README.md
```

------------------------------------------------------------------------

## 9. Mô hình dữ liệu

### 9.1. Session metadata

``` json
{
  "session_id": "uuid",
  "participant_code": "P001",
  "device_model": "Galaxy Watch8 Classic",
  "firmware": "record-at-runtime",
  "sdk_version": "record-at-runtime",
  "start_time": "ISO-8601",
  "protocol_version": "pilot-0.1",
  "consent": true,
  "environment": {
    "room_temperature_c": null,
    "posture": "seated",
    "notes": ""
  }
}
```

Không lưu tên thật nếu không cần thiết; dùng participant code và lưu
bảng liên kết danh tính tách riêng, có kiểm soát truy cập.

### 9.2. Event marker

``` json
{
  "event_id": "uuid",
  "session_id": "uuid",
  "event_type": "QUESTION_START",
  "timestamp_wall_ms": 0,
  "timestamp_elapsed_ns": 0,
  "question_id": "Q01",
  "question_category": "NEUTRAL",
  "answer_ground_truth": null,
  "operator_note": ""
}
```

### 9.3. Sensor sample

``` json
{
  "session_id": "uuid",
  "sensor_type": "EDA",
  "timestamp_wall_ms": 0,
  "timestamp_elapsed_ns": 0,
  "value": null,
  "unit": "SDK-defined",
  "quality_flag": "VALID"
}
```

Đây là schema minh họa; phải điều chỉnh theo kiểu dữ liệu thực tế SDK
trả về.

------------------------------------------------------------------------

## 10. UI/UX phiên bản đầu

### Watch8

-   Home: `New Session`, `Calibration`, `History`.
-   Session: thời gian, trạng thái recording, tín hiệu sensor, battery.
-   Quick markers: `Question`, `Answer`, `Note`, `Movement`.
-   Stop: xác nhận kết thúc và lưu.

### Phone

-   Session builder: tạo danh sách câu hỏi và loại câu hỏi.
-   Live monitor: timeline và tín hiệu, không hiện nhãn "lie".
-   Review: chọn câu hỏi, xem các cửa sổ trước/trong/sau câu trả lời.
-   Export: CSV/JSON và biểu đồ.

### Báo cáo

-   Baseline profile.
-   Sensor coverage / data quality.
-   Mỗi event: HR, IBI/HRV nếu hợp lệ, EDA, PPG, movement, temperature.
-   Độ lệch so baseline.
-   Recovery.
-   Cảnh báo confounders.
-   Kết luận giới hạn: "có phản ứng sinh lý khác baseline", không "người
    này nói dối".

------------------------------------------------------------------------

## 11. Kế hoạch triển khai theo milestone

### M0 -- Kiểm tra khả năng SDK

-   Tạo app Wear OS tối giản.
-   Kết nối Health Sensor Service.
-   Xin quyền và kiểm tra capability.
-   Chạy EDA, HR/IBI, PPG, accelerometer.
-   Ghi log callback và timestamp trên Watch8 Classic.

**Đầu ra:** proof-of-concept chứng minh các tracker thật sự hoạt động.

### M1 -- Sensor recorder

-   Session state machine.
-   Continuous recording.
-   Local persistence.
-   Event markers.
-   CSV/JSON export.
-   Ghi chất lượng tín hiệu và mất kết nối.

**Đầu ra:** recorder có thể thu phiên 10--20 phút ổn định.

### M2 -- Phone sync và dashboard

-   Đồng bộ file.
-   Timeline câu hỏi/đáp án.
-   Đồ thị tín hiệu đồng bộ.
-   Gắn cờ chuyển động và lỗi.

**Đầu ra:** xem lại toàn bộ phiên trên điện thoại/máy tính.

### M3 -- Calibration protocol

-   Rest baseline.
-   Neutral questions.
-   Cognitive task có kiểm soát.
-   Recovery.
-   Repeat sessions.
-   Tạo hồ sơ baseline cá nhân.

**Đầu ra:** báo cáo độ ổn định và chất lượng đo.

### M4 -- Phân tích thống kê

-   Signal processing.
-   Feature extraction.
-   Window comparison.
-   Within-person normalization.
-   Phân tích các yếu tố gây nhiễu.

**Đầu ra:** báo cáo phản ứng sinh lý, chưa phân loại nói dối.

### M5 -- Pilot study có ground truth

-   Thiết kế thí nghiệm mô phỏng được hội đồng/đơn vị phù hợp xem xét
    nếu cần.
-   Đồng thuận tự nguyện.
-   Nhãn độc lập.
-   Chia tập dữ liệu theo người tham gia.
-   Đánh giá sai số và độ khái quát.

**Đầu ra:** đánh giá xem dữ liệu có tín hiệu dự báo nào đáng nghiên cứu
tiếp hay không.

------------------------------------------------------------------------

## 12. Rủi ro và giới hạn

1.  **Không đặc hiệu:** Căng thẳng không đồng nghĩa nói dối.
2.  **EDA phụ thuộc môi trường:** nhiệt độ, mồ hôi, tiếp xúc da và vận
    động đều ảnh hưởng.
3.  **PPG nhạy với chuyển động:** cử động tay có thể làm hỏng đoạn tín
    hiệu.
4.  **HRV cần dữ liệu IBI đủ tốt:** không nên suy ra HRV đáng tin cậy từ
    BPM 1 Hz đơn thuần.
5.  **Thiếu cảm biến hô hấp và huyết áp:** Watch8 không thay thế
    polygraph phòng thí nghiệm đầy đủ.
6.  **Câu hỏi và thứ tự:** cách hỏi, thời điểm, lặp lại và người phỏng
    vấn có thể làm thay đổi phản ứng.
7.  **Countermeasures và khác biệt cá nhân:** không thể giả định mô hình
    có hiệu lực giống nhau với mọi người.
8.  **SDK/firmware:** khả năng API thực tế cần thử nghiệm trên thiết bị
    thật.
9.  **Đạo đức và riêng tư:** dữ liệu sinh lý là dữ liệu nhạy cảm; cần
    consent, mã hóa, thời hạn lưu, quyền xóa và giới hạn người truy cập.

------------------------------------------------------------------------

## 13. Dự án mã nguồn mở và nguồn tham chiếu

### A. Nền tảng trực tiếp cho Watch8

1.  **Samsung EDA Code Lab**\
    https://developer.samsung.com/codelab/health/electrodermal-activity.html\
    Nguồn quan trọng nhất: hướng dẫn chính thức tạo ứng dụng Wear OS lấy
    EDA trên Galaxy Watch8 trở lên, có sample code để tải về. Dùng làm
    điểm bắt đầu cho module EDA.

2.  **Samsung Health Sensor SDK -- Introduction**\
    https://developer.samsung.com/health/sensor/guide/introduction.html\
    Tài liệu chính thức về SDK, continuous trackers, on-demand trackers,
    quy trình import `samsung-health-sensor-api.aar` và kết nối Health
    Sensor Service.

3.  **Samsung Health Sensor Data Specifications**\
    https://developer.samsung.com/health/sensor/guide/data-specifications.html\
    Bảng tần số, loại dữ liệu raw/processed, tracker liên tục và
    on-demand. Cần dùng để tránh nhầm 25 Hz PPG continuous với 100 Hz
    PPG on-demand.

4.  **Samsung Health Sensor API Reference**\
    https://developer.samsung.com/health/sensor/api-reference/overview-summary.html\
    Tra cứu class, tracker, event listener và kiểu dữ liệu.

5.  **Samsung Developer Mode / Setup**\
    https://developer.samsung.com/health/sensor/guide/environment.html\
    Môi trường phát triển, thiết bị hỗ trợ và quy trình thiết lập.

### B. Dự án mã nguồn mở có thể tái sử dụng

6.  **Foxpace/SensorBox**\
    https://github.com/Foxpace/SensorBox\
    Ứng dụng Android + Wear OS ghi cảm biến ra CSV, có module `wear`,
    `recording-core`, `sensorservices`, `WearOsLib`; hỗ trợ ghi độc lập
    trên watch, đồng bộ với phone, session metadata và annotations. Đây
    là tham chiếu tốt cho kiến trúc recorder, lưu file và đồng bộ.\
    **Giới hạn:** README hiện tại ghi rõ một số tính năng y
    tế/heart-rate monitoring đã bị loại khỏi phạm vi app; không mặc định
    SensorBox đã hỗ trợ EDA/HR trên Watch8. Cần kiểm tra code và khả
    năng tích hợp trước khi fork.

7.  **Android Health Services**\
    https://developer.android.com/health-and-fitness/health-services\
    Tài liệu API Wear OS tổng quát: `PassiveMonitoringClient`,
    `MeasureClient`, `ExerciseClient`. Dùng cho dữ liệu phù hợp với
    Health Services, không thay thế Samsung SDK khi cần EDA đặc thù
    Watch8.

8.  **Wear OS Health Services compatibility**\
    https://developer.android.com/health-and-fitness/health-services/compatibility\
    Mô tả sự khác nhau về hỗ trợ data type và cách dữ liệu passive được
    gom theo lô; hữu ích khi thiết kế app chạy trên nhiều đồng hồ.

### C. Nền tảng khoa học về Polygraph

9.  **American Psychological Association -- Do "lie detectors" work?**\
    https://www.apa.org/topics/cognitive-neuroscience/polygraph\
    Tổng quan Polygraph, các nhóm câu hỏi CQT và giới hạn bằng chứng
    khoa học. Trang được APA cập nhật ngày 14-10-2025.

10. **National Research Council (2003) -- The Polygraph and Lie
    Detection**\
    https://www.nationalacademies.org/read/10420/chapter/12\
    Tài liệu học thuật về kỹ thuật đặt câu hỏi và các phương pháp so
    sánh phản ứng sinh lý.

11. **National Research Council (2003) -- The Polygraph and Lie
    Detection, Chapter 3**\
    https://www.nationalacademies.org/read/10420/chapter/3\
    Phân tích kỹ thuật Polygraph và các vấn đề trong diễn giải.

12. **The comparison question polygraph test: A contrast of methods and
    scoring (2015)**\
    https://doi.org/10.1016/j.physbeh.2015.02.028\
    Nghiên cứu so sánh các biến thể CQT; hữu ích để hiểu phương pháp,
    không phải bằng chứng rằng smartwatch có thể phát hiện nói dối.

13. **Lie Detection: What Works? (2023)**\
    https://doi.org/10.1177/09637214231173095\
    Tổng quan các phương pháp phát hiện nói dối, bao gồm Polygraph và
    phương pháp thần kinh học.

14. **A comprehensive meta-analysis of the comparison question polygraph
    test**\
    https://doi.org/10.1002/acp.3779\
    Meta-analysis về CQT; cần đọc cả phương pháp, giới hạn và bối cảnh
    nghiên cứu.

### D. Nguồn chưa xác minh / không đưa vào danh sách phụ thuộc

-   Tên **"WizDataCollector"** từng được nhắc trong trao đổi trước nhưng
    chưa xác minh được một repository công khai đúng tên và đúng mô tả.
    Không nên coi đây là dependency.
-   Không có cơ sở để nói hiện đã có một ứng dụng mã nguồn mở hoàn chỉnh
    biến Galaxy Watch8 thành máy phát hiện nói dối. Các nguồn trên là
    SDK cảm biến, recorder và tài liệu khoa học để ghép thành một dự án
    nghiên cứu mới.

------------------------------------------------------------------------

## 14. Quyết định kỹ thuật khuyến nghị

  -----------------------------------------------------------------------
  Hạng mục                            Lựa chọn khởi đầu
  ----------------------------------- -----------------------------------
  Watch                               Galaxy Watch8 Classic

  Watch language                      Kotlin

  Sensor SDK                          Samsung Health Sensor SDK

  EDA                                 `EDA_CONTINUOUS`

  HR/IBI                              `HEART_RATE_CONTINUOUS`

  PPG                                 `PPG_CONTINUOUS`

  Motion                              `ACCELEROMETER_CONTINUOUS`

  Session mode                        Hybrid: continuous per-session +
                                      event markers

  Phone                               Android companion app

  Transport                           Wear OS Data Layer / file sync;
                                      kiểm chứng trên máy thực tế

  Storage                             CSV/JSON trước, database sau

  Analysis                            Python, NumPy, pandas, SciPy

  ML                                  Chưa dùng ở M0--M3; anomaly
                                      detection sau khi pipeline ổn định

  Output                              Physiological response report,
                                      không phải verdict nói dối
  -----------------------------------------------------------------------

### Việc đầu tiên cần làm

**Không bắt đầu bằng AI.** Bắt đầu bằng Samsung EDA Code Lab, chạy được
EDA trên Watch8 Classic, sau đó thêm HR/IBI, PPG và accelerometer. Khi
đã ghi được một phiên có timestamp và event markers, mới xây dựng
baseline và thuật toán.

Đó là con đường ít rủi ro nhất, tận dụng được phần cứng thật và tạo ra
dữ liệu có thể kiểm tra lại.
