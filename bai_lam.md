# Bài làm CinemaBox – Database + Backend

Họ tên: Mai Duy Anh
Mã sinh viên:B24DTCN071
Lớp:CNTT1

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [X] I1  - [X] I2  - [X] I3  - [X] Endpoint GET /api/bookings/{id}
- [X] F1  - [X] F2  - [X] F3  - [X] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):
    
## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Dùng **khoá bi quan (pessimistic lock) trên dòng suất chiếu**: toàn bộ việc đặt vé chạy trong một transaction
(`BookingService.create`), bước đầu tiên là `SELECT ... FOR UPDATE` suất chiếu (`ShowtimeRepository.findByIdForUpdate`).
Các request cùng suất chiếu phải xếp hàng chờ khoá, nên chuỗi "kiểm tra còn ghế → thanh toán → trừ ghế → lưu vé" không
bao giờ bị chen ngang; request đến sau luôn thấy số ghế thật sau khi request trước commit/rollback. Chọn cách này thay vì
"giữ ghế trước rồi trả lại khi thanh toán lỗi" vì cách giữ ghế có thể trả 409 sai cho request hợp lệ trong lúc ghế đang bị
một request (sắp bị từ chối thanh toán) giữ tạm – đề yêu cầu chỉ trả 409 khi *thật sự* hết ghế. Đánh đổi: các request cùng
một suất chiếu xử lý tuần tự (~80 ms/lượt do cổng thanh toán), nằm trong `LOCK_TIMEOUT=10000` đã cấu hình; các suất khác
không bị ảnh hưởng. Thêm lớp bảo vệ thứ hai trong CSDL: `CHECK (available_seats >= 0)` ở `schema.sql`.
Kiểm chứng bằng hai test đồng thời trong `BookingApiTest` (20 luồng tranh 8 ghế; 16 luồng lẫn request bị từ chối thanh toán)
và test ràng buộc CSDL, chạy bằng `./gradlew test`.

### Cách bạn hoàn tác khi thanh toán lỗi

Thanh toán được gọi **trước** khi trừ ghế và lưu vé, bên trong transaction. Khi cổng ném `PaymentFailedException`,
service đổi thành `BusinessException(402, PAYMENT_FAILED)` (là `RuntimeException`) và ném ra khỏi phương thức
`@Transactional` → Spring rollback transaction và nhả khoá. Vì chưa có câu lệnh ghi nào được thực hiện, cộng thêm rollback,
nên số ghế giữ nguyên và không có dòng vé nào (kể cả CONFIRMED) của lần đặt đó. Vé CONFIRMED chỉ được tạo sau khi đã có
`paymentRef`, nên vé CONFIRMED nào cũng có `payment_ref`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

Lớp `vn.rikkei.cinemabox.booking.BookingApiTest` (`@DirtiesContext` để lớp test sau dùng lại dữ liệu mẫu sạch):

| Test | Kiểm tra |
|---|---|
| `datVeThanhCong_khachThuong_tra201_truGhe_coPaymentRef` | 201, đủ 8 trường, `totalAmount = giá × số vé`, `paymentRef` dạng `PAY-…`, `createdAt` đúng định dạng, ghế bị trừ đúng |
| `datVe_khachGold_duocGiam15PhanTram` | Khách GOLD được giảm 15% |
| `tinhTien_gold_lamTronXuongToiDong` | Làm tròn xuống tới đồng (99.999 × 0,85 = 84.999) |
| `thieuTruong_hoacQuantityNgoaiKhoang_tra400ValidationFailed` | Thiếu trường / quantity 0, 9, -1 → 400 `VALIDATION_FAILED`, `details` nêu đúng tên trường |
| `bodyKhongPhaiJson_tra400` | Body hỏng → 400, không phải 500 |
| `khachHoacSuatChieuKhongTonTai_tra404` | Khách / suất chiếu không tồn tại → 404 `NOT_FOUND` |
| `khongDuGhe_tra409_khongThayDoiDuLieu` | Hết ghế → 409 `NOT_ENOUGH_SEATS`, số ghế và số vé không đổi |
| `thanhToanBiTuChoi_tra402_vaHoanTacDuLieu` | Thanh toán bị từ chối → 402 `PAYMENT_FAILED`, ghế giữ nguyên, không có vé mới; sau đó vẫn đặt được bình thường |
| `huyVe_traGhe_huyLan2Tra409_khongTonTaiTra404` | Huỷ vé → 200 CANCELLED, trả ghế; huỷ lần 2 → 409 `INVALID_STATE` và không trả ghế lần 2; vé không tồn tại → 404 |
| `csdlChanAvailableSeatsAm` | CSDL từ chối `available_seats = -1` |
| `nhieuNguoiCungDat_khongBanVuotSoGhe` | 20 luồng cùng đặt suất còn 8 ghế: đúng 8 lần 201, còn lại 409, không có 500; ghế về 0; ghế ban đầu = ghế còn + vé CONFIRMED bán thêm |
| `dongThoiLanThanhToanBiTuChoi_requestHopLeVanDatDuoc_duLieuDung` | 10 request hợp lệ + 6 request vượt hạn mức chạy đồng thời: mọi request hợp lệ đều 201 (không bị 409 sai), request vượt hạn mức 402/409, bất biến số ghế đúng, mọi vé CONFIRMED có `payment_ref` |

Ngoài ra `vn.rikkei.cinemabox.InternTasksTest` kiểm tra I1–I3 và `GET /api/bookings/{id}`.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Cách chống bán vượt ghế khi nhiều người đặt cùng lúc | Ba hướng: (a) `UPDATE ... SET available_seats = available_seats - q WHERE available_seats >= q` giữ ghế trước, thanh toán ngoài transaction, lỗi thì cộng ghế lại; (b) khoá bi quan `SELECT ... FOR UPDATE` cả quá trình; (c) optimistic lock `@Version` + retry | **Giữ (b), bỏ (a) và (c).** (a) nhanh hơn nhưng trong lúc request sắp bị từ chối đang giữ ghế, request hợp lệ có thể nhận 409 sai – trái quy tắc "chỉ 409 khi thật sự hết ghế". (c) phải sửa entity/schema và retry phức tạp. Kiểm chứng bằng test `dongThoiLanThanhToanBiTuChoi_requestHopLeVanDatDuoc_duLieuDung`: 10 request hợp lệ trộn với 6 request bị từ chối, cả 10 đều 201 và bất biến số ghế đúng. |
| 2 | Hoàn tác khi thanh toán lỗi | Bắt `PaymentFailedException` rồi tự cộng lại ghế (bù trừ thủ công) | **Sửa:** gọi thanh toán trước khi ghi gì, để exception thoát ra khỏi `@Transactional` cho Spring rollback – không cần code bù trừ dễ sai. Kiểm chứng bằng test `thanhToanBiTuChoi_tra402_vaHoanTacDuLieu` (so ghế và số dòng vé trước/sau). |
| 3 | Viết test đồng thời và giữ dữ liệu giữa các lớp test không ảnh hưởng nhau | Dùng `ExecutorService` + `CountDownLatch` cho các luồng xuất phát cùng lúc; đánh `@DirtiesContext` lớp test có ghi dữ liệu | **Giữ**, và tự chỉnh: mỗi test dùng suất chiếu riêng, so sánh số ghế trước/sau thay vì số tuyệt đối để không phụ thuộc thứ tự chạy test. |
| 4 | Ràng buộc để `available_seats` không âm | Thêm `CHECK (available_seats >= 0)` vào `schema.sql` | **Giữ** – đúng giới hạn "chỉ thêm ràng buộc", là lưới an toàn nếu code có lỗi. Kiểm chứng bằng test `csdlChanAvailableSeatsAm`. |
| 5 | Huỷ vé khi hai người bấm huỷ cùng lúc | Khoá dòng vé (`findByIdForUpdate`) trước khi kiểm tra trạng thái | **Giữ** – tránh trả ghế hai lần; thứ tự khoá (vé → suất chiếu) không tạo vòng chờ với luồng đặt vé (chỉ khoá suất chiếu). |

