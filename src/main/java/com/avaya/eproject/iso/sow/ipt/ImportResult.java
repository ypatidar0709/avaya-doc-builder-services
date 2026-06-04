package com.avaya.eproject.iso.sow.ipt;

import com.avaya.eproject.iso.sow.ipt.model.IptNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Structured outcome of parsing + validating an IPT, porting the legacy import-exception model
 * ({@code getImportErrors}, {@code areErrors}/{@code areWarnings}/{@code ignoreWarnings}).
 *
 * <p>Holds the parsed {@link IptNode} tree plus accumulated {@link ImportMessage}s.
 */
public class ImportResult {

    private final IptNode model;
    private final List<ImportMessage> messages = new ArrayList<>();

    public ImportResult(IptNode model) {
        this.model = model;
    }

    public IptNode model() {
        return model;
    }

    public List<ImportMessage> messages() {
        return messages;
    }

    public void add(ImportMessage message) {
        messages.add(message);
    }

    public void addError(String message, String cause, String resolution) {
        messages.add(ImportMessage.error(message, cause, resolution));
    }

    public void addWarning(String message, String cause, String resolution) {
        messages.add(ImportMessage.warning(message, cause, resolution));
    }

    public void addInfo(String message) {
        messages.add(ImportMessage.info(message));
    }

    public boolean hasErrors() {
        return messages.stream().anyMatch(m -> m.severity() == ImportMessage.Severity.ERROR);
    }

    public boolean hasWarnings() {
        return messages.stream().anyMatch(m -> m.severity() == ImportMessage.Severity.WARNING);
    }

    /** First error message — what the legacy {@code setResponse(1, firstError.message)} reports. */
    public Optional<ImportMessage> firstError() {
        return messages.stream().filter(m -> m.severity() == ImportMessage.Severity.ERROR).findFirst();
    }
}
