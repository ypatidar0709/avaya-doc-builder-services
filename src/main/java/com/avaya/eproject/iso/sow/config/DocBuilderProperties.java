package com.avaya.eproject.iso.sow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Externalised configuration that the legacy app hard-coded in {@code applicationContext.xml}
 * and Japple file attributes. See plan §3.6 (Config) and §1 (constants/quirks).
 *
 * @param tempDir            transient working dir for docx assembly (legacy: jappleServer.fileAttachmentTempDirectory)
 * @param imageDir           classpath/filesystem location of header/footer/cover images (legacy: jappleServer.imageDirectory)
 * @param fileManagerBaseUrl File Manager REST endpoint for attachment storage (replaces reflective JMO)
 * @param defaultCountryId   legacy default resource country (1003394)
 * @param defaultCurrency    legacy default currency (USD)
 * @param defaultLanguage    language fallback (en)
 * @param supportedLanguages localization whitelist (en/de/es/fr/it/pt)
 * @param iptVersionBaseline IPT schema version baseline (2012-06-03 00:00:01)
 */
@ConfigurationProperties(prefix = "docbuilder")
public record DocBuilderProperties(
        String tempDir,
        String imageDir,
        String fileManagerBaseUrl,
        String defaultCountryId,
        String defaultCurrency,
        String defaultLanguage,
        List<String> supportedLanguages,
        String iptVersionBaseline
) {
    public DocBuilderProperties {
        if (tempDir == null || tempDir.isBlank()) {
            tempDir = System.getProperty("java.io.tmpdir");
        }
        if (defaultCountryId == null || defaultCountryId.isBlank()) {
            defaultCountryId = "1003394";
        }
        if (defaultCurrency == null || defaultCurrency.isBlank()) {
            defaultCurrency = "USD";
        }
        if (defaultLanguage == null || defaultLanguage.isBlank()) {
            defaultLanguage = "en";
        }
        if (supportedLanguages == null || supportedLanguages.isEmpty()) {
            supportedLanguages = List.of("en", "de", "es", "fr", "it", "pt");
        }
        if (iptVersionBaseline == null || iptVersionBaseline.isBlank()) {
            iptVersionBaseline = "2012-06-03 00:00:01";
        }
    }
}
