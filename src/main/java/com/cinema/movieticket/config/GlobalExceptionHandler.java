package com.cinema.movieticket.config;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.NoHandlerFoundException;

import org.springframework.security.access.AccessDeniedException;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NoHandlerFoundException.class)
    public String handleNotFoundError() {
        return "error/404";
    }

    @ExceptionHandler(AccessDeniedException.class)
    public String handleAccessDeniedError() {
        return "error/403";
    }

    @ExceptionHandler(Exception.class)
    public String handleInternalServerError(Exception ex) {
        ex.printStackTrace(); // In production, log this instead
        return "error/500";
    }
}
