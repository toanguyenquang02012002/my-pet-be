package com.mypet.server.common.viewmodel;

public record ErrorResponse(
        String code,
        String message,
        Integer retryAfterSeconds) {
}