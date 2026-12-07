package com.group29.eventhub.common.exception

import org.springframework.context.MessageSource
import org.springframework.context.i18n.LocaleContextHolder
import org.springframework.dao.CannotAcquireLockException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException
import java.time.Instant

@RestControllerAdvice
class GlobalExceptionHandler(
    private val messageSource: MessageSource
) {

    @ExceptionHandler(BusinessException::class)
    fun handleBusiness(ex: BusinessException): ResponseEntity<ApiErrorResponse> {
        val locale = LocaleContextHolder.getLocale()
        val msg = ex.customMessage ?: messageSource.getMessage(
            ex.errorCode.messageKey,
            null,
            ex.message ?: ex.errorCode.name,
            locale
        ) ?: ex.errorCode.name

        return ResponseEntity.status(ex.errorCode.status).body(
            ApiErrorResponse(
                code = ex.errorCode.name,
                message = msg,
                details = ex.details,
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ResponseEntity<ApiErrorResponse> {
        val locale = LocaleContextHolder.getLocale()
        val fieldErrors = ex.bindingResult.fieldErrors.associate { it.field to (it.defaultMessage ?: "Invalid") }
        val msg = messageSource.getMessage("error.validation", null, "Dữ liệu không hợp lệ", locale)!!
        return ResponseEntity.badRequest().body(
            ApiErrorResponse(
                code = ErrorCode.VALIDATION_ERROR.name,
                message = msg,
                details = mapOf("fields" to fieldErrors),
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleMessageNotReadable(ex: HttpMessageNotReadableException): ResponseEntity<ApiErrorResponse> {
        val locale = LocaleContextHolder.getLocale()
        val msg = messageSource.getMessage("error.validation", null, "Dữ liệu không hợp lệ", locale)!!
        return ResponseEntity.badRequest().body(
            ApiErrorResponse(
                code = ErrorCode.VALIDATION_ERROR.name,
                message = msg,
                details = mapOf("reason" to "MALFORMED_JSON_OR_INVALID_TYPE"),
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException): ResponseEntity<ApiErrorResponse> {
        val locale = LocaleContextHolder.getLocale()
        val msg = messageSource.getMessage("error.permission_denied", null, "Bạn không có quyền truy cập", locale)!!
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
            ApiErrorResponse(
                code = ErrorCode.PERMISSION_DENIED.name,
                message = msg,
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(AuthenticationException::class)
    fun handleAuth(ex: AuthenticationException): ResponseEntity<ApiErrorResponse> {
        val locale = LocaleContextHolder.getLocale()
        val msg = messageSource.getMessage("error.not_authenticated", null, "Chưa xác thực", locale)!!
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
            ApiErrorResponse(
                code = ErrorCode.NOT_AUTHENTICATED.name,
                message = msg,
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrity(ex: DataIntegrityViolationException): ResponseEntity<ApiErrorResponse> {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
            ApiErrorResponse(
                code = ErrorCode.BAD_REQUEST.name,
                message = "Dữ liệu bị trùng lặp hoặc vi phạm ràng buộc toàn vẹn.",
                details = mapOf("reason" to (ex.mostSpecificCause.message?.take(200) ?: "CONSTRAINT_VIOLATION")),
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(CannotAcquireLockException::class)
    fun handleDeadlock(ex: CannotAcquireLockException): ResponseEntity<ApiErrorResponse> {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
            ApiErrorResponse(
                code = "CONCURRENT_CONFLICT",
                message = "Hệ thống đang có nhiều thao tác đồng thời. Vui lòng thử lại.",
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleMaxUploadSize(ex: MaxUploadSizeExceededException): ResponseEntity<ApiErrorResponse> {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(
            ApiErrorResponse(
                code = ErrorCode.VALIDATION_ERROR.name,
                message = "Dung lượng tệp tải lên vượt quá giới hạn cho phép của máy chủ.",
                timestamp = Instant.now()
            )
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception): ResponseEntity<ApiErrorResponse> {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
            ApiErrorResponse(
                code = ErrorCode.INTERNAL_ERROR.name,
                message = "Lỗi hệ thống nội bộ: ${ex.message ?: "Unknown"}",
                timestamp = Instant.now()
            )
        )
    }
}
