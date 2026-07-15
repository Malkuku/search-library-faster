package com.kat.common.exception;

public class AuthException extends ServiceException {

    public AuthException(String message) {
        super(message, 401);
    }

    public AuthException(){
        super("权限验证错误", 401);
    }
}
