package vn.rikkei.cinemabox.common;

import org.springframework.http.HttpStatus;

/**
 * Lỗi nghiệp vụ có mã HTTP và mã lỗi riêng,
 * ví dụ 409 NOT_ENOUGH_SEATS, 402 PAYMENT_FAILED, 409 INVALID_STATE.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String error;

    public BusinessException(HttpStatus status, String error, String message) {
        super(message);
        this.status = status;
        this.error = error;
    }

    public HttpStatus getStatus() { return status; }
    public String getError() { return error; }
}
