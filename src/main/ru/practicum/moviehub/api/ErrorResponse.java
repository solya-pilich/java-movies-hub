package ru.practicum.moviehub.api;

import java.util.List;

public class ErrorResponse {

    private final String error;
    private final List<String> details;

    public ErrorResponse(String error) {
        this(error, null);
    }

    public ErrorResponse(String error, List<String> details) {
        this.details = details;
        this.error = error;
    }

    public List<String> getDetails() {
        return details;
    }

    public String getError() {
        return error;
    }
}