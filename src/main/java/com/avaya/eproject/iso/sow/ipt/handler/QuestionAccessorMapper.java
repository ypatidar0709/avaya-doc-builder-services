package com.avaya.eproject.iso.sow.ipt.handler;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Ports the legacy {@code getQuestionMapping} / {@code GetAccessorMappingByQuestionID}: maps an IPT
 * question {@code Sequence} (identifier) to its interview {@code accessor} (e.g. {@code GQ_CHANNEL →
 * data.channel}) via {@code asd_question_detail} → {@code offer_accessor_mapping}, scoped to the
 * offer (or the global, null-offer, mapping). Content-selection criteria reference these accessors,
 * so answers must be stored under the mapped accessor — not the raw sequence.
 */
@Component
public class QuestionAccessorMapper {

    private static final String OFFER_ID_BY_NAME =
            "select objectid from offer_definition where name = ? and rownum = 1";

    private static final String ACCESSOR_BY_QUESTION = """
            select qd.identifier as identifier, oam.accessor as accessor, oam.offer_id as offer_id
              from offer_accessor_mapping oam, asd_question_detail qd
             where oam.objectid = qd.accessor_mapping_id
               and (oam.offer_id = ? or oam.offer_id is null)
            """;

    private final JdbcTemplate jdbc;

    public QuestionAccessorMapper(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** offer_definition objectid for the SubCategory's offer name, or {@code null} if not an offer. */
    public Long offerIdForName(String offerName) {
        if (offerName == null) {
            return null;
        }
        var ids = jdbc.queryForList(OFFER_ID_BY_NAME, Long.class, offerName);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /**
     * identifier(upper) → accessor for the given offer, preferring the offer-specific mapping over the
     * global (null-offer) one. Loaded in a single query for the offer.
     */
    public Map<String, String> accessorsForOffer(Long offerId) {
        Map<String, String> offerSpecific = new HashMap<>();
        Map<String, String> global = new HashMap<>();
        jdbc.query(ACCESSOR_BY_QUESTION, rs -> {
            String identifier = rs.getString("identifier");
            if (identifier == null) {
                return;
            }
            String key = identifier.trim().toUpperCase();
            long oid = rs.getLong("offer_id");
            if (rs.wasNull()) {
                global.putIfAbsent(key, rs.getString("accessor"));
            } else if (offerId != null && oid == offerId) {
                offerSpecific.putIfAbsent(key, rs.getString("accessor"));
            }
        }, offerId == null ? -1L : offerId);

        Map<String, String> merged = new HashMap<>(global);
        merged.putAll(offerSpecific); // offer-specific wins
        return merged;
    }
}
