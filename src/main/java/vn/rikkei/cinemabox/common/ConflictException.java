package vn.rikkei.cinemabox.common;

/** Xung đột dữ liệu, ví dụ trùng email (trả HTTP 409 CONFLICT). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
