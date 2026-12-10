package com.vt.domain.common;

/**
 * 领域业务异常。domain / application 只抛这个，不依赖任何框架的异常类型。
 */
public class DomainException extends RuntimeException {

    private final DomainError error;

    public DomainException(DomainError error) {
        this(error, null);
    }

    public DomainException(DomainError error, String message) {
        super(message == null ? error.name() : message);
        this.error = error;
    }

    public DomainError error() {
        return error;
    }
}
