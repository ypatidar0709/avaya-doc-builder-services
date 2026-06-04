package com.avaya.eproject.iso.sow.lifecycle;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Replacement for the legacy hierarchical {@code data} / {@code requestData} DataModel tree
 * with dotted keys (e.g. {@code dc.configuration.interview.data.templateFormat}).
 *
 * <p>The legacy pages map ~25 request fields into {@code dc.configuration.interview.data.*}
 * and the document engine reads them back. We keep the same flat dotted-key namespace so the
 * ported macro helpers and content accessors address state exactly as before.
 *
 * <p>Base path constant {@code BA = "dc.configuration.interview.data"} mirrors the legacy
 * {@code var ba} in asdsscommon.rs.
 */
public class InterviewContext {

    /** Legacy {@code var ba}. */
    public static final String BA = "dc.configuration.interview.data";

    private final Map<String, Object> data = new LinkedHashMap<>();

    public void put(String key, Object value) {
        data.put(key, value);
    }

    /** Put under the {@link #BA} base path: {@code putData("templateFormat", v)}. */
    public void putData(String relativeKey, Object value) {
        data.put(BA + "." + relativeKey, value);
    }

    public Object get(String key) {
        return data.get(key);
    }

    public String getString(String key) {
        Object v = data.get(key);
        return v == null ? null : v.toString();
    }

    public String getString(String key, String defaultValue) {
        Object v = data.get(key);
        return v == null ? defaultValue : v.toString();
    }

    public Optional<Object> find(String key) {
        return Optional.ofNullable(data.get(key));
    }

    public boolean has(String key) {
        return data.containsKey(key);
    }

    /** Read a value stored under the {@link #BA} base path. */
    public String getData(String relativeKey, String defaultValue) {
        return getString(BA + "." + relativeKey, defaultValue);
    }

    public String language() {
        return getString(BA + ".languageCode", "en");
    }

    public String templateFormat() {
        return getString(BA + ".templateFormat");
    }

    /** Snapshot view of all dotted keys — used by the macro engine to expose interview state. */
    public Map<String, Object> asMap() {
        return new LinkedHashMap<>(data);
    }

    /** Legacy {@code setLegalEntity(...)} — writes 8 fields under {@code BA.legalEntity.*}. */
    public void setLegalEntity(String name, String contactName, String contactPhone,
                               String address, String city, String state, String zip, String country) {
        String lba = BA + ".legalEntity";
        put(lba + ".name", name);
        put(lba + ".contactName", contactName);
        put(lba + ".contactPhone", contactPhone);
        put(lba + ".address", address);
        put(lba + ".city", city);
        put(lba + ".state", state);
        put(lba + ".zip", zip);
        put(lba + ".country", country);
    }
}
