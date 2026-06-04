package com.avaya.eproject.iso.sow.lifecycle;

/**
 * A business/validation failure that maps to the legacy {@code code 1} result (e.g. missing
 * customer name, "agreement_with name is required"). Distinct from infrastructure/SQL errors,
 * which {@code SqlErrorTranslator} maps to the Oracle error code.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
