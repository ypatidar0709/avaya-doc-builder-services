package com.avaya.eproject.iso.sow.lifecycle;

/**
 * The three ASD Self-Serve request flavours. The {@link #statementToken()} reproduces the
 * legacy dynamic statement-name resolution ({@code GetASD{type}Request},
 * {@code Set{type}RequestResultCode}, {@code ASD{type}RequestUpdate}) where the page set
 * {@code ssRequestType} to "SOW", "Auth" or "DOS".
 */
public enum RequestType {

    /** asdsowrequest.rs — build SOW/SDD doc; no project, no commit. */
    SOW("SOW", "ASDSOWRequest"),
    /** asdauthrequest.rs — build doc + create project + attachments; transactional commit. */
    AUTH("Auth", "ASDAuthRequest"),
    /** asddosrequest.rs — build budgetary/DOS doc; no project, no commit. */
    DOS("DOS", "ASDDOSRequest");

    private final String statementToken;
    private final String legacyPage;

    RequestType(String statementToken, String legacyPage) {
        this.statementToken = statementToken;
        this.legacyPage = legacyPage;
    }

    /** Token used to build the legacy named-statement strings (e.g. "Auth" → SetAuthRequestResultCode). */
    public String statementToken() {
        return statementToken;
    }

    /** Legacy Japple {@code PAGE} value. */
    public String legacyPage() {
        return legacyPage;
    }

    /** Resolve from the legacy {@code PAGE=…} query param used by the compatibility shim. */
    public static RequestType fromPage(String page) {
        if (page == null) {
            throw new IllegalArgumentException("PAGE parameter is required");
        }
        for (RequestType t : values()) {
            if (t.legacyPage.equalsIgnoreCase(page)) {
                return t;
            }
        }
        throw new IllegalArgumentException("Unknown PAGE: " + page);
    }
}
