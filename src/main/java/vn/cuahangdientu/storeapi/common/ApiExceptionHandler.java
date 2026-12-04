package vn.cuahangdientu.storeapi.common;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> handleApiException(ApiException exception) {
        return response(exception.status(), exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException exception) {
        FieldError fieldError = exception.getBindingResult().getFieldError();
        return response(HttpStatus.BAD_REQUEST,
                fieldError == null ? "Nội dung yêu cầu không hợp lệ."
                        : fieldError.getField() + ": " + fieldError.getDefaultMessage());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<Map<String, Object>> handleParameterValidation(
            HandlerMethodValidationException exception) {
        return exception.isForReturnValue() ? handleUnexpected(exception)
                : response(HttpStatus.BAD_REQUEST, "Tham số yêu cầu không hợp lệ.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, Object>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return response(HttpStatus.BAD_REQUEST,
                "Tham số " + exception.getName() + " không đúng kiểu dữ liệu.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return response(HttpStatus.BAD_REQUEST, "Nội dung yêu cầu không hợp lệ.");
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, Object>> handleDuplicateKey(DuplicateKeyException exception) {
        return response(HttpStatus.CONFLICT, "Tên đăng nhập hoặc email đã được sử dụng.");
    }

    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<Map<String, Object>> handleBadCredentials(BadCredentialsException exception) {
        return response(HttpStatus.UNAUTHORIZED, "Thông tin đăng nhập không hợp lệ.");
    }

    @ExceptionHandler(CannotGetJdbcConnectionException.class)
    ResponseEntity<Map<String, Object>> handleDatabaseUnavailable(CannotGetJdbcConnectionException exception) {
        log.error("Database connection failed", exception);
        return response(HttpStatus.SERVICE_UNAVAILABLE, "Cơ sở dữ liệu hiện không khả dụng.");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String, Object>> handleDatabaseError(DataAccessException exception) {
        if (exception.getMostSpecificCause() instanceof SQLException sqlException) {
            // Error numbers raised by the cart and order stored procedures.
            return switch (sqlException.getErrorCode()) {
                case 50001, 50003 -> response(HttpStatus.BAD_REQUEST, "Số lượng phải lớn hơn 0.");
                case 50002 -> response(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể sản phẩm đang bán.");
                case 50004 -> response(HttpStatus.NOT_FOUND, "Giỏ hàng đang hoạt động không tồn tại.");
                case 50005, 50006 -> response(HttpStatus.NOT_FOUND, "Sản phẩm không tồn tại trong giỏ hàng.");
                case 50022 -> response(HttpStatus.BAD_REQUEST, "Lý do hủy đơn hàng không được để trống.");
                case 50023 -> response(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng.");
                case 50024 -> response(HttpStatus.BAD_REQUEST, "Đơn hàng không thể hủy ở trạng thái hiện tại.");
                default -> handleUnexpected(exception);
            };
        }
        return handleUnexpected(exception);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> handleUnexpected(Exception exception) {
        if (exception instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders())
                    .body(body(HttpStatus.valueOf(error.getStatusCode().value()), error.getBody().getDetail()));
        }
        log.error("Unhandled API error", exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Đã xảy ra lỗi hệ thống.");
    }

    private ResponseEntity<Map<String, Object>> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(body(status, message));
    }

    private Map<String, Object> body(HttpStatus status, String message) {
        return Map.of(
                "timestamp", Instant.now().toString(),
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", message == null ? status.getReasonPhrase() : message);
    }
}
