package com.kat.common.exception;

import lombok.Getter;

@Getter
public class ServiceException extends RuntimeException {
    private final int errorCode;

    public ServiceException(String message) {
        super(message);
        this.errorCode = 500;
    }

    public ServiceException(String message, int errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public ServiceException(){
        super("服务器内部错误");
        this.errorCode = 500;
    }
}
