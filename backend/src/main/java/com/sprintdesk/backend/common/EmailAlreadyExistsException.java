package com.sprintdesk.backend.common;

public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException(String email) {
        super("An account with this email already exists");
    }
}