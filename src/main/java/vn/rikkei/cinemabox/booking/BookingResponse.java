package vn.rikkei.cinemabox.booking;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/** DTO trả về sau khi đặt vé / huỷ vé. */
public class BookingResponse {

    private Long id;
    private Long customerId;
    private Long showtimeId;
    private Integer quantity;
    private Long totalAmount;
    private String status;
    private String paymentRef;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    public BookingResponse() {
    }

    public BookingResponse(Long id, Long customerId, Long showtimeId, Integer quantity,
                           Long totalAmount, String status, String paymentRef, LocalDateTime createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.showtimeId = showtimeId;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.status = status;
        this.paymentRef = paymentRef;
        this.createdAt = createdAt;
    }

    public static BookingResponse from(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getCustomer().getId(),
                b.getShowtime().getId(),
                b.getQuantity(),
                b.getTotalAmount(),
                b.getStatus(),
                b.getPaymentRef(),
                b.getCreatedAt());
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getShowtimeId() { return showtimeId; }
    public void setShowtimeId(Long showtimeId) { this.showtimeId = showtimeId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public Long getTotalAmount() { return totalAmount; }
    public void setTotalAmount(Long totalAmount) { this.totalAmount = totalAmount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
