package com.avaya.eproject.iso.sow.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * {@code SOW_LANGUAGE} (PROJECTMGT_ISO) — localized labels (months, "Prepared By", pricing strings,
 * footer labels page/avaya_prop_1/2/version_1/sow_date/sdd_date) for en/de/es/fr/it/pt.
 * Read by the legacy {@code getLanguageRecord(lang)} in documentbuildercommon/documentooxml.
 *
 * <p>Modelled as a key/value label row keyed by (LANGUAGE, LABEL_KEY). Adjust column names to the
 * actual SOW_LANGUAGE shape from db_scan if it differs.
 */
@Entity
@Table(name = "SOW_LANGUAGE")
public class SowLanguage {

    @Id
    @Column(name = "OBJECTID")
    private Long objectId;

    @Column(name = "LANGUAGE")
    private String language;

    @Column(name = "LABEL_KEY")
    private String labelKey;

    @Column(name = "LABEL_VALUE", length = 4000)
    private String labelValue;

    protected SowLanguage() {
    }

    public Long getObjectId() { return objectId; }
    public String getLanguage() { return language; }
    public String getLabelKey() { return labelKey; }
    public String getLabelValue() { return labelValue; }
}
