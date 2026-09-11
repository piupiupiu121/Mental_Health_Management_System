package com.mindbridge.exception;

/**
 * 当前登录用户没有权限访问指定业务数据。
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}