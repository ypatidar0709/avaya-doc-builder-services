package com.avaya.eproject.iso.sow.ipt;

/**
 * One import diagnostic, porting the legacy {@code addError/addWarning/addInfo(message, cause, resolution)}.
 * Errors surface to the upstream contract as {@code code 1} with {@code message} = the first error.
 */
public record ImportMessage(Severity severity, String message, String cause, String resolution) {

    public enum Severity { INFO, WARNING, ERROR }

    public static ImportMessage error(String message, String cause, String resolution) {
        return new ImportMessage(Severity.ERROR, message, cause, resolution);
    }

    public static ImportMessage warning(String message, String cause, String resolution) {
        return new ImportMessage(Severity.WARNING, message, cause, resolution);
    }

    public static ImportMessage info(String message) {
        return new ImportMessage(Severity.INFO, message, null, null);
    }
}
