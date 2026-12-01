package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class InternTasksTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private List<Map<String, Object>> runSqlFile(String relativePath) throws Exception {
        String sql = Files.readString(Path.of(relativePath), StandardCharsets.UTF_8);
        return jdbcTemplate.queryForList(sql);
    }

    @Test
    void i1PhimDaiTraVeDungCotVaThuTu() throws Exception {
        List<Map<String, Object>> rows = runSqlFile("sql/intern/i1_phim_dai.sql");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).keySet()).containsExactly("title", "genre", "duration_min");
        assertThat(rows.get(0).get("title")).isEqualTo("Lời Hứa Năm Ấy");
        assertThat(rows.get(0).get("duration_min")).isEqualTo(115);
        assertThat(rows.get(1).get("title")).isEqualTo("Ba Chàng Ngốc Ở Đà Lạt");
        assertThat(rows.get(1).get("duration_min")).isEqualTo(110);
        assertThat(rows.get(2).get("title")).isEqualTo("Nụ Cười Mùa Thu");
        assertThat(rows.get(2).get("duration_min")).isEqualTo(105);
    }

    @Test
    void i2SuatTheoGiaTraVeDungCotVaThuTu() throws Exception {
        List<Map<String, Object>> rows = runSqlFile("sql/intern/i2_suat_theo_gia.sql");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).keySet()).containsExactly("title", "room_name", "start_time", "price");
        assertThat(rows.get(0).get("title")).isEqualTo("Cuộc Đua Cuối Cùng");
        assertThat(rows.get(0).get("room_name")).isEqualTo("Phòng 1");
        assertThat(rows.get(0).get("price")).isEqualTo(110000L);
        assertThat(rows.get(1).get("title")).isEqualTo("Hành Tinh Cát Đỏ");
        assertThat(rows.get(1).get("price")).isEqualTo(100000L);
        assertThat(rows.get(2).get("title")).isEqualTo("Ngôi Nhà Trong Sương");
        assertThat(rows.get(2).get("price")).isEqualTo(90000L);
    }

    @Test
    void i3VeDaHuyTraVeDungCotVaThuTu() throws Exception {
        List<Map<String, Object>> rows = runSqlFile("sql/intern/i3_ve_da_huy.sql");
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).keySet()).containsExactly("booking_id", "full_name", "email", "title", "created_at");
        assertThat(rows.get(0).get("booking_id")).isEqualTo(8L);
        assertThat(rows.get(0).get("full_name")).isEqualTo("Phạm Thu Dung");
        assertThat(rows.get(0).get("email")).isEqualTo("dung.pham@example.com");
        assertThat(rows.get(0).get("title")).isEqualTo("Ba Chàng Ngốc Ở Đà Lạt");
        assertThat(rows.get(1).get("booking_id")).isEqualTo(3L);
        assertThat(rows.get(1).get("full_name")).isEqualTo("Nguyễn Văn An");
    }

    @Test
    void xemChiTietVeCancelled() throws Exception {
        mvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.movieTitle").value("Hành Tinh Cát Đỏ"))
                .andExpect(jsonPath("$.startTime").value("2026-12-04T20:30:00"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(180000))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void xemChiTietVeConfirmed() throws Exception {
        mvc.perform(get("/api/bookings/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.movieTitle").value("Biệt Đội Sấm Sét"))
                .andExpect(jsonPath("$.startTime").value("2026-12-04T19:00:00"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(216000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void xemChiTietVeKhongTonTaiTra404() throws Exception {
        mvc.perform(get("/api/bookings/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/bookings/9999"));
    }
}
