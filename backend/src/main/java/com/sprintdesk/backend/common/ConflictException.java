package com.sprintdesk.backend.common;

public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}