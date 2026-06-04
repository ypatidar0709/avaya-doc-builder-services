package com.avaya.eproject.iso.sow.data.entity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * JPA mapping of {@code ASD_SS_SOW_REQUEST} (PS_PROJECTMGT_ISO) — the row whose OBJECTID is the
 * upstream {@code temp.id}. The IPT XML is pre-persisted as {@code IPT_DOCUMENT} by the SOAP layer
 * (insertASDSSSOWRequest); this engine reads it, builds the .docx, and writes the result back to
 * {@code SOW_RESPONSE_DOCUMENT} plus the {@code RESULT_CODE}/{@code RESULT_MSG} contract fields.
 *
 * <p>Per the project decision we use JPA (not MyBatis). Hibernate {@code ddl-auto=none} — this maps
 * the existing PeopleSoft-derived table; do not let JPA generate or alter it.
 *
 * <p>Column names were reconciled against the live {@code sautst} schema (db_scan, 2026-06-03):
 * {@code CODE/MESSAGE → RESULT_CODE/RESULT_MSG}, {@code COUNTRY_ID → COUNTRY},
 * {@code QUOTES → SAP_ORDER_NUMBER}, and the input/output documents split into
 * {@code IPT_DOCUMENT}/{@code SOW_RESPONSE_DOCUMENT}. Fields with no column in this schema
 * (offer-count aggregations, content snippets, avaya contact, template_format, project_id, user_oid)
 * are {@code @Transient} placeholders — TODO(db_scan): wire to real columns if/when they exist.
 */
@Entity
@Table(name = "ASD_SS_SOW_REQUEST")
public class AsdSsSowRequest {

    @Id
    @Column(name = "OBJECTID")
    private Long objectId;

    // ---- result-code contract (asdsscommon.setResponse) ----
    @Column(name = "RESULT_CODE")
    private Integer code;
    @Column(name = "RESULT_MSG", length = 4000)
    private String message;

    // ---- IPT in (IPT_DOCUMENT) / .docx out (SOW_RESPONSE_DOCUMENT) ----
    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "IPT_DOCUMENT")
    private byte[] iptDocument;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "SOW_RESPONSE_DOCUMENT")
    private byte[] document;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "RQT_DOCUMENT")
    private byte[] rqtDocument;

    // ---- request meta ----
    @Column(name = "REQUESTING_SYSTEM") private String requestingSystem;
    @Column(name = "CURRENCY")          private String currency;
    @Column(name = "COUNTRY")           private String countryId;
    @Column(name = "LANGUAGE")          private String language;
    @Transient                          private String templateFormat;
    @Column(name = "SIMPLE_SOW")        private String simpleSow;
    @Column(name = "AGENCY")            private String agency;
    @Column(name = "AGREEMENT_WITH")    private String agreementWith;
    @Column(name = "CONFIGURATION_ID")  private String configurationId;
    @Column(name = "CONFIGURATION_NAME") private String configurationName;
    @Column(name = "OPPORTUNITY_NAME")  private String opportunityName;
    @Column(name = "CHANNEL")           private String channel;
    @Column(name = "OTN")               private String otn;
    // read-only: real column is DATE (string-mapped only for read; never written back)
    @Column(name = "SOW_EXPIRATION_DATE", insertable = false, updatable = false) private String sowExpirationDate;
    @Transient                          private String projectId;
    @Transient                          private String userOid;
    @Column(name = "IPT_FILE_NAME")     private String iptFileName;
    @Column(name = "RQT_FILE_NAME")     private String rqtFileName;

    // ---- author / customer ----
    @Column(name = "GENERATED_BY_PHONE")        private String generatedByPhone;
    @Column(name = "GENERATED_BY_ORGANIZATION") private String generatedByOrganization;
    @Column(name = "GENERATED_BY_NAME")         private String generatedByName;
    @Column(name = "CUSTOMER_NAME")             private String customerName;
    @Transient                                  private String avayaContact;
    @Transient                                  private String avayaContactPhone;
    @Column(name = "SALES_DESCRIPTION")         private String salesDescription;
    // read-only: real column is DATE (string-mapped only for read; never written back)
    @Column(name = "CONFIG_GENERATED_DATE", insertable = false, updatable = false) private String configGeneratedDate;

    // ---- pricing ----
    @Column(name = "TRAVEL")                 private String travel;
    @Column(name = "SAP_ORDER_NUMBER")       private String quotes;
    @Column(name = "MASTER_AGREEMENT_REF")   private String masterAgreementRef;
    @Column(name = "MEA_ID")                 private String meaId;
    // read-only: real columns are NUMBER (string-mapped only for read; never written back)
    @Column(name = "SERVICES_DISCOUNT", insertable = false, updatable = false)      private String servicesDiscount;
    @Column(name = "APS_SERVICE_LIST_PRICE", insertable = false, updatable = false) private String apsServiceListPrice;
    @Column(name = "APS_SERVICE_NET_PRICE", insertable = false, updatable = false)  private String apsServiceNetPrice;

    // ---- SDD seat-count fields (processSDD) ----
    @Column(name = "MATERIAL_CODES")        private String materialCodes;
    @Column(name = "SHOW_GAD")              private String showGad;
    @Column(name = "GAD_VERSION")           private String gadVersion;
    @Column(name = "PACKAGED")              private String packaged;
    @Column(name = "ALL_MEDIA_USER_COUNT")  private String allMediaUserCount;
    @Column(name = "VOICE_ONLY_USER_COUNT") private String voiceOnlyUserCount;
    @Column(name = "DIGITAL_ONLY_USER_COUNT") private String digitalOnlyUserCount;
    @Column(name = "STANDARD1_USER_COUNT")  private String standard1UserCount;
    @Column(name = "AXPHCG_USER_COUNT")     private String axphcgUserCount;
    @Column(name = "AXPWORKFLOW_USER_COUNT") private String axpworkflowUserCount;
    @Transient                              private String userCount434001;
    @Transient                              private String userCount434003;
    @Transient                              private String content434001;
    @Transient                              private String content434003;
    @Transient                              private String cntEsseDigital;
    @Transient                              private String cntEsseVoice;
    @Transient                              private String cntAdvBundles;
    @Transient                              private String cntAxpEsseVoice;
    @Transient                              private String cntAxpEsseDigital;
    @Transient                              private String cntAxpAdvAwe;
    @Transient                              private String cntAxpUltra;
    @Transient                              private String cntInfinityHybrid;
    @Column(name = "ORDER_DATE")            private String orderDate;

    protected AsdSsSowRequest() {
        // for JPA
    }

    public Long getObjectId() { return objectId; }
    public void setObjectId(Long objectId) { this.objectId = objectId; }
    public Integer getCode() { return code; }
    public void setCode(Integer code) { this.code = code; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public byte[] getIptDocument() { return iptDocument; }
    public void setIptDocument(byte[] iptDocument) { this.iptDocument = iptDocument; }
    public byte[] getDocument() { return document; }
    public void setDocument(byte[] document) { this.document = document; }
    public byte[] getRqtDocument() { return rqtDocument; }
    public void setRqtDocument(byte[] rqtDocument) { this.rqtDocument = rqtDocument; }
    public String getRequestingSystem() { return requestingSystem; }
    public String getCurrency() { return currency; }
    public String getCountryId() { return countryId; }
    public String getLanguage() { return language; }
    public String getTemplateFormat() { return templateFormat; }
    public String getSimpleSow() { return simpleSow; }
    public String getAgency() { return agency; }
    public String getAgreementWith() { return agreementWith; }
    public String getConfigurationId() { return configurationId; }
    public String getConfigurationName() { return configurationName; }
    public String getOpportunityName() { return opportunityName; }
    public String getChannel() { return channel; }
    public String getOtn() { return otn; }
    public String getSowExpirationDate() { return sowExpirationDate; }
    public String getProjectId() { return projectId; }
    public String getUserOid() { return userOid; }
    public String getIptFileName() { return iptFileName; }
    public String getRqtFileName() { return rqtFileName; }
    public String getGeneratedByPhone() { return generatedByPhone; }
    public String getGeneratedByOrganization() { return generatedByOrganization; }
    public String getGeneratedByName() { return generatedByName; }
    public String getCustomerName() { return customerName; }
    public String getAvayaContact() { return avayaContact; }
    public String getAvayaContactPhone() { return avayaContactPhone; }
    public String getSalesDescription() { return salesDescription; }
    public String getConfigGeneratedDate() { return configGeneratedDate; }
    public String getTravel() { return travel; }
    public String getQuotes() { return quotes; }
    public String getMasterAgreementRef() { return masterAgreementRef; }
    public String getMeaId() { return meaId; }
    public String getServicesDiscount() { return servicesDiscount; }
    public String getApsServiceListPrice() { return apsServiceListPrice; }
    public String getApsServiceNetPrice() { return apsServiceNetPrice; }
    public String getMaterialCodes() { return materialCodes; }
    public String getShowGad() { return showGad; }
    public String getGadVersion() { return gadVersion; }
    public String getPackaged() { return packaged; }
    public String getAllMediaUserCount() { return allMediaUserCount; }
    public String getVoiceOnlyUserCount() { return voiceOnlyUserCount; }
    public String getDigitalOnlyUserCount() { return digitalOnlyUserCount; }
    public String getStandard1UserCount() { return standard1UserCount; }
    public String getAxphcgUserCount() { return axphcgUserCount; }
    public String getAxpworkflowUserCount() { return axpworkflowUserCount; }
    public String getUserCount434001() { return userCount434001; }
    public String getUserCount434003() { return userCount434003; }
    public String getContent434001() { return content434001; }
    public String getContent434003() { return content434003; }
    public String getCntEsseDigital() { return cntEsseDigital; }
    public String getCntEsseVoice() { return cntEsseVoice; }
    public String getCntAdvBundles() { return cntAdvBundles; }
    public String getCntAxpEsseVoice() { return cntAxpEsseVoice; }
    public String getCntAxpEsseDigital() { return cntAxpEsseDigital; }
    public String getCntAxpAdvAwe() { return cntAxpAdvAwe; }
    public String getCntAxpUltra() { return cntAxpUltra; }
    public String getCntInfinityHybrid() { return cntInfinityHybrid; }
    public String getOrderDate() { return orderDate; }
}
