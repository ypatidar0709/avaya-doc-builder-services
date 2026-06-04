package com.avaya.eproject.iso.sow.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A CONTENT / CONTENT_ORDER_LINK fragment — the versioned HTML body pieces the document is
 * assembled from. Read by the legacy {@code ContentSelectUnique[/Master/BSD]} +
 * {@code ContentSectionOrderSelect} statements, ordered by a computed dotted {@code sequence}.
 *
 * <p>This maps the unique-content projection (text/header for a {@code contentOrderLinkid}); the
 * Master/BSD overlays and section ordering live in {@code ContentRepository} native queries.
 */
@Entity
@Table(name = "CONTENT")
public class ContentFragment {

    @Id
    @Column(name = "OBJECTID")
    private Long objectId;

    @Column(name = "CONTENT_ORDER_LINKID")
    private Long contentOrderLinkId;

    @Column(name = "NAME")
    private String name;

    @Column(name = "HEADER", length = 4000)
    private String header;

    @Column(name = "CONTENT_TEXT")
    private String text;

    @Column(name = "LANGUAGE")
    private String language;

    /** Computed dotted ordering string (e.g. "001.004.002") used to sort the assembled doc. */
    @Column(name = "SEQUENCE")
    private String sequence;

    protected ContentFragment() {
    }

    public Long getObjectId() { return objectId; }
    public Long getContentOrderLinkId() { return contentOrderLinkId; }
    public String getName() { return name; }
    public String getHeader() { return header; }
    public String getText() { return text; }
    public String getLanguage() { return language; }
    public String getSequence() { return sequence; }
}
