package com.paylink.reconciliation.api;

import com.paylink.reconciliation.domain.exception.InvalidSettlementFileException;
import com.paylink.shared.api.GlobalExceptionHandler.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(assignableTypes = ReconciliationController.class)
public class ReconciliationExceptionHandler {

    @ExceptionHandler(InvalidSettlementFileException.class)
    public ResponseEntity<ErrorResponse> handleInvalidSettlementFile(InvalidSettlementFileException ex) {
        ErrorResponse body = new ErrorResponse(
                Instant.now().toString(),
                HttpStatus.BAD_REQUEST.value(),
                "Invalid Settlement File",
                ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }
}
