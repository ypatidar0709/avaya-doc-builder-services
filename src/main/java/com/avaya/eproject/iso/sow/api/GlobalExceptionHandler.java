package com.avaya.eproject.iso.sow.api;

import com.avaya.eproject.iso.sow.lifecycle.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Centralised error normalisation (plan §3.3) — reproduces the legacy {@code handleError} mapping at
 * the web boundary for failures that escape {@link com.avaya.eproject.iso.sow.lifecycle.RequestLifecycleService}
 * (which already translates pipeline errors into the result-code contract itself).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<RequestResultDto> handleBusiness(BusinessException e) {
        return ResponseEntity.unprocessableEntity()
                .body(new RequestResultDto(RequestResultDto.BUSINESS_ERROR, e.getMessage(), null));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<RequestResultDto> handleMissingParam(MissingServletRequestParameterException e) {
        return ResponseEntity.badRequest()
                .body(new RequestResultDto(RequestResultDto.BUSINESS_ERROR,
                        "parameter " + e.getParameterName() + " is required", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RequestResultDto> handleGeneric(Exception e) {
        log.error("Unhandled error", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new RequestResultDto(RequestResultDto.BUSINESS_ERROR, e.toString(), null));
    }
}
