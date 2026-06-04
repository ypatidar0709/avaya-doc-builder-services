package com.avaya.eproject.iso.sow.content.macro;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Database-backed lookups needed by a few {@code <@…@>} macro helpers (e.g. {@code offerHeader}).
 * Injected into the per-request {@link OfferMacroRoot} so the sandboxed macros stay side-effect free
 * while still resolving the handful of values the legacy fetched via named SQL.
 */
@Component
public class MacroDbSupport {

    /** Legacy {@code OfferSelectUniqueByDirectory}: offer directory (e.g. {@code ai1}) → SOW display name. */
    private static final String OFFER_HEADER_BY_DIRECTORY = """
            select sow_name
              from offer_definition
             where interview_name like 'project.configurator.offers.' || ? || '.%'
               and disabled = 'N'
               and rownum = 1
            """;

    private final JdbcTemplate jdbc;

    public MacroDbSupport(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String offerHeader(String directory) {
        List<String> rows = jdbc.queryForList(OFFER_HEADER_BY_DIRECTORY, String.class, directory);
        return rows.isEmpty() || rows.get(0) == null ? "Unknown" : rows.get(0);
    }
}
