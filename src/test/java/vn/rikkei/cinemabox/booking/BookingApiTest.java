package vn.rikkei.cinemabox.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Test các tình huống khó của API đặt vé.
 * Lớp này thay đổi dữ liệu nên đánh dấu DirtiesContext: lớp test chạy sau sẽ dựng context mới
 * và schema.sql + data.sql được chạy lại từ đầu.
 * Mỗi test dùng suất chiếu riêng và so sánh số ghế trước/sau, không phụ thuộc thứ tự chạy.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    // ---------- tiện ích ----------

    private int seats(long showtimeId) {
        return jdbc.queryForObject("SELECT available_seats FROM showtimes WHERE id = ?", Integer.class, showtimeId);
    }

    private int confirmedTickets(long showtimeId) {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED'",
                Integer.class, showtimeId);
    }

    private int bookingRows(long showtimeId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE showtime_id = ?", Integer.class, showtimeId);
    }

    private int confirmedWithoutPaymentRef() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE status = 'CONFIRMED' AND payment_ref IS NULL", Integer.class);
    }

    private String body(Object customerId, Object showtimeId, Object quantity) {
        return "{\"customerId\":" + customerId + ",\"showtimeId\":" + showtimeId + ",\"quantity\":" + quantity + "}";
    }

    private MvcResult book(long customerId, long showtimeId, int quantity) throws Exception {
        return mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, quantity)))
                .andReturn();
    }

    // ---------- đặt vé thành công ----------

    @Test
    void datVeThanhCong_khachThuong_tra201_truGhe_coPaymentRef() throws Exception {
        long showtimeId = 9; // giá 80.000
        int seatsBefore = seats(showtimeId);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(2, showtimeId, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(9))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").value(org.hamcrest.Matchers.startsWith("PAY-")))
                .andExpect(jsonPath("$.createdAt").value(
                        org.hamcrest.Matchers.matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}")));

        assertThat(seats(showtimeId)).isEqualTo(seatsBefore - 2);
        assertThat(confirmedWithoutPaymentRef()).isZero();
    }

    @Test
    void datVe_khachGold_duocGiam15PhanTram() throws Exception {
        long showtimeId = 13; // giá 85.000; khách 1 là GOLD
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(1, showtimeId, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(216750)); // 255.000 x 0,85
    }

    @Test
    void tinhTien_gold_lamTronXuongToiDong() {
        assertThat(BookingService.calculateTotal(99_999, 1, "GOLD")).isEqualTo(84_999); // 84.999,15
        assertThat(BookingService.calculateTotal(99_999, 1, "STANDARD")).isEqualTo(99_999);
        assertThat(BookingService.calculateTotal(80_000, 2, "STANDARD")).isEqualTo(160_000);
    }

    // ---------- dữ liệu đầu vào sai ----------

    @Test
    void thieuTruong_hoacQuantityNgoaiKhoang_tra400ValidationFailed() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[?(@.field=='customerId')]").exists())
                .andExpect(jsonPath("$.details[?(@.field=='showtimeId')]").exists())
                .andExpect(jsonPath("$.details[?(@.field=='quantity')]").exists());

        for (int q : new int[] {0, 9, -1}) {
            mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(2, 9, q)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.details[0].field").value("quantity"));
        }
    }

    @Test
    void bodyKhongPhaiJson_tra400() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void khachHoacSuatChieuKhongTonTai_tra404() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(9999, 9, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(2, 9999, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ---------- hết ghế ----------

    @Test
    void khongDuGhe_tra409_khongThayDoiDuLieu() throws Exception {
        long showtimeId = 10; // còn 0 ghế
        int seatsBefore = seats(showtimeId);
        int rowsBefore = bookingRows(showtimeId);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(2, showtimeId, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertThat(seats(showtimeId)).isEqualTo(seatsBefore);
        assertThat(bookingRows(showtimeId)).isEqualTo(rowsBefore);
    }

    // ---------- thanh toán bị từ chối -> hoàn tác ----------

    @Test
    void thanhToanBiTuChoi_tra402_vaHoanTacDuLieu() throws Exception {
        long showtimeId = 14; // giá 250.000 x 5 = 1.250.000 > hạn mức 1.000.000
        int seatsBefore = seats(showtimeId);
        int rowsBefore = bookingRows(showtimeId);
        int confirmedBefore = confirmedTickets(showtimeId);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(2, showtimeId, 5)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertThat(seats(showtimeId)).as("số ghế giữ nguyên").isEqualTo(seatsBefore);
        assertThat(bookingRows(showtimeId)).as("không có vé mới nào").isEqualTo(rowsBefore);
        assertThat(confirmedTickets(showtimeId)).isEqualTo(confirmedBefore);

        // Suất chiếu vẫn đặt bình thường được sau lần thất bại.
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(2, showtimeId, 2)))
                .andExpect(status().isCreated());
        assertThat(seats(showtimeId)).isEqualTo(seatsBefore - 2);
    }

    // ---------- huỷ vé ----------

    @Test
    void huyVe_traGhe_huyLan2Tra409_khongTonTaiTra404() throws Exception {
        long showtimeId = 5; // giá 75.000
        int seatsBefore = seats(showtimeId);

        MvcResult created = book(4, showtimeId, 3);
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        JsonNode json = objectMapper.readTree(created.getResponse().getContentAsString());
        long bookingId = json.get("id").asLong();
        String paymentRef = json.get("paymentRef").asText();
        assertThat(seats(showtimeId)).isEqualTo(seatsBefore - 3);

        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.totalAmount").value(225000))
                .andExpect(jsonPath("$.paymentRef").value(paymentRef));
        assertThat(seats(showtimeId)).isEqualTo(seatsBefore);

        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
        assertThat(seats(showtimeId)).as("không trả ghế lần hai").isEqualTo(seatsBefore);

        mvc.perform(post("/api/bookings/999999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ---------- ràng buộc CSDL ----------

    @Test
    void csdlChanAvailableSeatsAm() {
        assertThatThrownBy(() -> jdbc.update("UPDATE showtimes SET available_seats = -1 WHERE id = 12"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    // ---------- đồng thời ----------

    /** Chạy đồng loạt các request (cùng xuất phát nhờ latch), trả về mã HTTP theo thứ tự đầu vào. */
    private List<Integer> runConcurrently(List<int[]> requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int[] r : requests) {
                Callable<Integer> task = () -> {
                    start.await();
                    return book(r[0], r[1], r[2]).getResponse().getStatus();
                };
                futures.add(pool.submit(task));
            }
            start.countDown();
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> f : futures) {
                codes.add(f.get(60, TimeUnit.SECONDS));
            }
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void nhieuNguoiCungDat_khongBanVuotSoGhe() throws Exception {
        long showtimeId = 7; // còn 8 ghế, giá 90.000
        int seatsBefore = seats(showtimeId);
        int confirmedBefore = confirmedTickets(showtimeId);
        int threads = 20;

        List<int[]> requests = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            requests.add(new int[] {2 + (i % 6), (int) showtimeId, 1});
        }
        List<Integer> codes = runConcurrently(requests);

        long ok = codes.stream().filter(c -> c == 201).count();
        long full = codes.stream().filter(c -> c == 409).count();
        assertThat(ok + full).as("chỉ có 201 hoặc 409, không có 500").isEqualTo(threads);
        assertThat(ok).as("bán đúng bằng số ghế còn trống").isEqualTo(seatsBefore);
        assertThat(seats(showtimeId)).isZero();
        assertThat(seatsBefore).isEqualTo(seats(showtimeId) + (confirmedTickets(showtimeId) - confirmedBefore));
        assertThat(confirmedWithoutPaymentRef()).isZero();
    }

    @Test
    void dongThoiLanThanhToanBiTuChoi_requestHopLeVanDatDuoc_duLieuDung() throws Exception {
        long showtimeId = 11; // còn 25 ghế, giá 130.000
        int seatsBefore = seats(showtimeId);
        int confirmedBefore = confirmedTickets(showtimeId);

        List<int[]> requests = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            requests.add(new int[] {2, (int) showtimeId, 2});  // 260.000 -> thanh toán được
        }
        for (int i = 0; i < 6; i++) {
            requests.add(new int[] {4, (int) showtimeId, 8});  // 1.040.000 -> bị từ chối
        }
        java.util.Collections.shuffle(requests);
        List<int[]> order = new ArrayList<>(requests);
        List<Integer> codes = runConcurrently(order);

        for (int i = 0; i < order.size(); i++) {
            int quantity = order.get(i)[2];
            int code = codes.get(i);
            if (quantity == 2) {
                // Tổng 20 vé <= 25 ghế: request hợp lệ nào cũng phải đặt được,
                // kể cả khi chen giữa các request bị từ chối thanh toán.
                assertThat(code).as("request hợp lệ").isEqualTo(201);
            } else {
                // Bị từ chối thanh toán; hoặc 409 nếu tới lượt khi đã thật sự không đủ 8 ghế.
                assertThat(code).as("request vượt hạn mức").isIn(402, 409);
            }
        }

        assertThat(seats(showtimeId)).isEqualTo(seatsBefore - 20);
        assertThat(seatsBefore).isEqualTo(seats(showtimeId) + (confirmedTickets(showtimeId) - confirmedBefore));
        assertThat(confirmedWithoutPaymentRef()).isZero();
    }
}
