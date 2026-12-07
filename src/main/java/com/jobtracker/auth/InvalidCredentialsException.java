package com.jobtracker.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        // Same message for unknown email and wrong password, so accounts can't be probed.
        super("Invalid email or password");
    }
}
