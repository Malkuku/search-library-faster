package com.kat.common.handle;

import com.kat.common.domain.Result;
import com.kat.common.exception.AuthException;
import com.kat.common.exception.ServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ServiceException.class)
    public Result<String> handleServiceException(ServiceException e) {
        log.error("ServiceException: ", e);
        return Result.error(e.getErrorCode(), e.getMessage());
    }

    @ExceptionHandler(AuthException.class)
    public Result<String> handleAuthException(AuthException e) {
        log.error("AuthException: ", e);
        return Result.error(e.getErrorCode(), e.getMessage());
    }

    @ExceptionHandler(AuthenticationException.class)
    public Result<String> handleAuthenticationException(AuthenticationException e) {
        log.error("AuthenticationException: ", e);
        return Result.error(401, "未登录或 token 失效");
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public Result<String> handleBadRequest(Exception e) {
        log.error("BadRequestException: ", e);
        return Result.error(400, "参数校验失败");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<String> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.error("MethodNotSupportedException: ", e);
        return Result.error(404, "资源不存在");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<String> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        log.error("MediaTypeNotSupportedException: ", e);
        return Result.error(400, "请求 Content-Type 不支持");
    }

    @ExceptionHandler(Exception.class)
    public Result<String> handleException(Exception e) {
        log.error("Exception: ", e);
        return Result.error(500, e.getMessage());
    }
}
