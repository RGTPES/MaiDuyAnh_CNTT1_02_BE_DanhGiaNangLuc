package vn.rikkei.cinemabox.common;

/** Yêu cầu không hợp lệ (trả HTTP 400 BAD_REQUEST). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
