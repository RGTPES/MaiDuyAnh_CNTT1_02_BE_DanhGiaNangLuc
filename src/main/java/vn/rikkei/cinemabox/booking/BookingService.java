package vn.rikkei.cinemabox.booking;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.BusinessException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentFailedException;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@Service
@Transactional(readOnly = true)
public class BookingService {

    public static final String CONFIRMED = "CONFIRMED";
    public static final String CANCELLED = "CANCELLED";
    private static final String GOLD = "GOLD";
    private static final long GOLD_DISCOUNT_PERCENT = 15;

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ShowtimeRepository showtimeRepository;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingRepository bookingRepository,
                          CustomerRepository customerRepository,
                          ShowtimeRepository showtimeRepository,
                          PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.showtimeRepository = showtimeRepository;
        this.paymentGateway = paymentGateway;
    }

    public BookingDetailResponse getById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        return BookingDetailResponse.from(booking);
    }

    /**
     * Đặt vé. Toàn bộ chạy trong MỘT transaction và khoá dòng suất chiếu (SELECT ... FOR UPDATE):
     * các request cùng suất chiếu xếp hàng lần lượt, nên kiểm tra ghế + trừ ghế không bị chen ngang.
     * Thanh toán lỗi -> ném exception -> transaction rollback, không có thay đổi nào được ghi.
     */
    @Transactional
    public BookingResponse create(CreateBookingRequest request) {
        int quantity = request.getQuantity();

        Customer customer = customerRepository.findById(request.getCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy khách hàng id=" + request.getCustomerId()));

        Showtime showtime = showtimeRepository.findByIdForUpdate(request.getShowtimeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy suất chiếu id=" + request.getShowtimeId()));

        if (showtime.getAvailableSeats() < quantity) {
            throw new BusinessException(HttpStatus.CONFLICT, "NOT_ENOUGH_SEATS",
                    "Suất chiếu id=" + showtime.getId() + " chỉ còn " + showtime.getAvailableSeats()
                            + " ghế, không đủ " + quantity + " ghế");
        }

        long totalAmount = calculateTotal(showtime.getPrice(), quantity, customer.getMemberLevel());

        String paymentRef;
        try {
            paymentRef = paymentGateway.charge(customer.getId(), totalAmount);
        } catch (PaymentFailedException ex) {
            // RuntimeException ném ra khỏi phương thức @Transactional -> rollback toàn bộ.
            throw new BusinessException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED", ex.getMessage());
        }

        showtime.setAvailableSeats(showtime.getAvailableSeats() - quantity);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(quantity);
        booking.setTotalAmount(totalAmount);
        booking.setStatus(CONFIRMED);
        booking.setPaymentRef(paymentRef);
        Booking saved = bookingRepository.saveAndFlush(booking);

        return BookingResponse.from(saved);
    }

    /**
     * Huỷ vé CONFIRMED: chuyển sang CANCELLED và trả ghế cho suất chiếu.
     * Khoá dòng vé trước để hai lệnh huỷ cùng lúc không trả ghế hai lần.
     */
    @Transactional
    public BookingResponse cancel(Long id) {
        Booking booking = bookingRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));

        if (!CONFIRMED.equals(booking.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "Vé id=" + id + " đang ở trạng thái " + booking.getStatus() + ", chỉ huỷ được vé CONFIRMED");
        }

        Showtime showtime = showtimeRepository.findByIdForUpdate(booking.getShowtime().getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy suất chiếu của vé id=" + id));

        showtime.setAvailableSeats(showtime.getAvailableSeats() + booking.getQuantity());
        booking.setStatus(CANCELLED);
        bookingRepository.flush();

        return BookingResponse.from(booking);
    }

    /** Giá vé x số vé; khách GOLD giảm 15%, làm tròn xuống tới đồng. */
    static long calculateTotal(long price, int quantity, String memberLevel) {
        long total = price * quantity;
        if (GOLD.equals(memberLevel)) {
            total = total * (100 - GOLD_DISCOUNT_PERCENT) / 100;
        }
        return total;
    }
}
