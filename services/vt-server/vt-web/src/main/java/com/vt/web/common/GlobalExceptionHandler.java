package com.vt.web.common;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.web.security.AuthPrincipal;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常翻译：内部异常不外泄堆栈与 SQL，只回错误码 + traceId。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBiz(BizException ex) {
        return ResponseEntity.status(statusOf(ex.errorCode()))
                .body(Result.fail(ex.errorCode(), ex.getMessage()));
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<Result<Void>> handleDomain(DomainException ex) {
        ErrorCode code = toErrorCode(ex.error());
        return ResponseEntity.status(statusOf(code)).body(Result.fail(code, ex.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleUploadTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.AVATAR_INVALID));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .orElse("参数不合法");
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidation(MethodArgumentNotValidException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String message = fieldError == null ? "参数不合法" : fieldError.getField() + ": " + fieldError.getDefaultMessage();
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, "请求体格式错误"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.fail(ErrorCode.FORBIDDEN));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResource(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.fail(ErrorCode.NOT_FOUND));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception ex) {
        log.error("unhandled exception, traceId={}", TraceIdFilter.current(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.fail(ErrorCode.SYSTEM_ERROR));
    }

    private HttpStatus statusOf(ErrorCode errorCode) {
        if (errorCode == ErrorCode.UNAUTHORIZED || errorCode == ErrorCode.TOKEN_EXPIRED
                || errorCode == ErrorCode.BAD_CREDENTIALS) {
            return HttpStatus.UNAUTHORIZED;
        }
        if (errorCode == ErrorCode.CLIENT_TYPE_MISMATCH || errorCode == ErrorCode.FORBIDDEN
                || errorCode == ErrorCode.RECOMMEND_TOKEN_INVALID) {
            return HttpStatus.FORBIDDEN;
        }
        if (errorCode == ErrorCode.NOT_FOUND) {
            return HttpStatus.NOT_FOUND;
        }
        // 快照过期是「刷新即可」，必须与 401/403 明确区分，不能让前端误判为掉登录
        if (errorCode == ErrorCode.FEED_SESSION_EXPIRED) {
            return HttpStatus.GONE;
        }
        if (errorCode == ErrorCode.PARAM_INVALID || errorCode == ErrorCode.INTEREST_COUNT_INVALID
                || errorCode == ErrorCode.AVATAR_INVALID || errorCode == ErrorCode.SMS_CODE_INVALID
                || errorCode == ErrorCode.VIDEO_UPLOAD_INVALID || errorCode == ErrorCode.VIDEO_TAG_INVALID
                || errorCode == ErrorCode.COMMENT_INVALID) {
            return HttpStatus.BAD_REQUEST;
        }
        if (errorCode == ErrorCode.RATE_LIMITED || errorCode == ErrorCode.SMS_SEND_TOO_FREQUENT) {
            return HttpStatus.TOO_MANY_REQUESTS;
        }
        return HttpStatus.CONFLICT;
    }

    private ErrorCode toErrorCode(DomainError error) {
        try {
            return ErrorCode.valueOf(error.name());
        } catch (IllegalArgumentException ex) {
            return ErrorCode.SYSTEM_ERROR;
        }
    }
}
