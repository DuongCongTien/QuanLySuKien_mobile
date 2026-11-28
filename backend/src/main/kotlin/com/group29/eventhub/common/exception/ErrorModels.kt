package com.group29.eventhub.common.exception

import org.springframework.http.HttpStatus
import java.time.Instant

enum class ErrorCode(val status: HttpStatus, val messageKey: String) {
    NOT_AUTHENTICATED(HttpStatus.UNAUTHORIZED, "error.not_authenticated"),
    PERMISSION_DENIED(HttpStatus.FORBIDDEN, "error.permission_denied"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "error.invalid_credentials"),
    EMAIL_EXISTS(HttpStatus.CONFLICT, "error.email_exists"),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "error.event_not_found"),
    EVENT_CLOSED(HttpStatus.BAD_REQUEST, "error.event_closed"),
    CAPACITY_FULL(HttpStatus.CONFLICT, "error.capacity_full"),
    ALREADY_REGISTERED(HttpStatus.CONFLICT, "error.already_registered"),
    REGISTRATION_NOT_FOUND(HttpStatus.NOT_FOUND, "error.registration_not_found"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "error.not_authenticated"),
    RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "error.rate_limit"),
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "error.validation"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "error.event_not_found"),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "error.validation"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "error.validation")
}

class BusinessException(
    val errorCode: ErrorCode,
    val customMessage: String? = null,
    val details: Map<String, Any?>? = null
) : RuntimeException(customMessage ?: errorCode.name)

data class ApiErrorResponse(
    val code: String,
    val message: String,
    val details: Map<String, Any?>? = null,
    val timestamp: Instant = Instant.now()
)
