package com.paylink.payment.api;

import com.paylink.payment.domain.exception.IdempotencyConflictException;
import com.paylink.payment.domain.exception.InvalidPaymentTransitionException;
import com.paylink.payment.domain.exception.PaymentNotFoundException;
import com.paylink.payment.domain.exception.PaymentRejectedException;
import com.paylink.shared.api.GlobalExceptionHandler.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(basePackages = "com.paylink.payment")
public class PaymentExceptionHandler {

    @ExceptionHandler(PaymentNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(PaymentNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponse(Instant.now().toString(), 404, ex.getErrorCode(), ex.getMessage())
        );
    }

    @ExceptionHandler({IdempotencyConflictException.class, InvalidPaymentTransitionException.class})
    public ResponseEntity<ErrorResponse> handleConflict(RuntimeException ex) {
        String code = ex instanceof IdempotencyConflictException ice
                ? ice.getErrorCode()
                : ((InvalidPaymentTransitionException) ex).getErrorCode();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponse(Instant.now().toString(), 409, code, ex.getMessage())
        );
    }

    @ExceptionHandler(PaymentRejectedException.class)
    public ResponseEntity<ErrorResponse> handleRejected(PaymentRejectedException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                new ErrorResponse(Instant.now().toString(), 422, ex.getErrorCode(), ex.getMessage())
        );
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(MissingRequestHeaderException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponse(Instant.now().toString(), 400, "MISSING_HEADER", ex.getMessage())
        );
    }
}