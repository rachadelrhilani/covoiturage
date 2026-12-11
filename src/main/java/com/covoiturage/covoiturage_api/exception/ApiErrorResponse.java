package com.covoiturage.covoiturage_api.exception;

import java.time.Instant;

public record ApiErrorResponse(Instant timestamp, int code, String type, String message, String chemin) {
}