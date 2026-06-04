package com.avaya.eproject.iso.sow.integration;

import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Typed replacement for the legacy reflective {@code fileManagerClassName} + {@code storeFile} JMO
 * (asdauthrequest.rs) — persists IPT/RQT/SOW attachments to {@code FILE_ATTACHMENTS} /
 * {@code FILE_ATTACHMENT_LINKAGE} via the File Manager service.
 *
 * <p>Attachment rules preserved (plan §2.4 rule 7): IPT stored as {@code application/xml};
 * RQT as {@code application/x-zip-compressed} with docType {@code RQT}; the SOW is never
 * auto-stored; {@code internal=y} when attributes are "Service Margin Analysis (SMA)" or contain
 * "not viewable".
 */
@Component
public class FileManagerClient {

    private static final Logger log = LoggerFactory.getLogger(FileManagerClient.class);

    private final DocBuilderProperties properties;

    public FileManagerClient(DocBuilderProperties properties) {
        this.properties = properties;
    }

    /** Legacy {@code saveAsProjectAttachment(...)} → {@code getFileManager().storeFile(...)}. */
    public StoredAttachment storeFile(Attachment attachment) {
        // TODO(integration): POST to properties.fileManagerBaseUrl() via RestClient/WebClient.
        log.info("storeFile name={} contentType={} docType={} internal={} -> {}",
                attachment.name(), attachment.contentType(), attachment.docType(),
                attachment.internal(), properties.fileManagerBaseUrl());
        return new StoredAttachment(null, attachment.name());
    }

    /** Compute the {@code internal} flag exactly as the legacy did. */
    public static String internalFlag(String attributes) {
        if (attributes == null) {
            return "n";
        }
        if (attributes.equals("Service Margin Analysis (SMA)")
                || attributes.toLowerCase().contains("not viewable")) {
            return "y";
        }
        return "n";
    }

    public record Attachment(
            String name,
            byte[] bytes,
            String contentType,
            int size,
            String docType,
            String updatedBy,
            String description,
            String attributes,
            String internal) {
    }

    public record StoredAttachment(Long objectId, String name) {
    }
}
