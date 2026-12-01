package vn.rikkei.cinemabox.booking;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** DTO đầu vào khi đặt vé. */
public class CreateBookingRequest {

    @NotNull(message = "customerId là bắt buộc")
    private Long customerId;

    @NotNull(message = "showtimeId là bắt buộc")
    private Long showtimeId;

    @NotNull(message = "quantity là bắt buộc")
    @Min(value = 1, message = "quantity phải từ 1 đến 8")
    @Max(value = 8, message = "quantity phải từ 1 đến 8")
    private Integer quantity;

    public CreateBookingRequest() {
    }

    public CreateBookingRequest(Long customerId, Long showtimeId, Integer quantity) {
        this.customerId = customerId;
        this.showtimeId = showtimeId;
        this.quantity = quantity;
    }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getShowtimeId() { return showtimeId; }
    public void setShowtimeId(Long showtimeId) { this.showtimeId = showtimeId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
