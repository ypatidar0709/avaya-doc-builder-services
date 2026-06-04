package com.avaya.eproject.iso.sow.content.selection;

import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ports the legacy content-selection engine ({@code CacheContentActionsService} + {@code ContentAction}
 * + {@code Operators}, fed by the {@code GetContentCriteria} transaction). For each offer present in
 * the IPT (plus the implicit {@code "Summary Level"} common content), it loads the offer's content
 * sets, and for each set whose criteria all hold against the interview answers, contributes that set's
 * {@code content_order_link} ids to the document.
 *
 * <p>Criteria accessors are {@code data.<Sequence>} (e.g. {@code data.Q_INFINITY_TYPE}); the matching
 * answer was stored by the IPT handlers under {@code dc.configuration.interview.data.<Sequence>}, so an
 * accessor resolves via {@code ctx.getString("dc.configuration.interview." + accessor)}.
 *
 * <p>"Summary Level" yields ~2.3k content sets, so criteria and linkages are bulk-loaded in a few
 * {@code IN}-list queries (chunked under Oracle's 1000-element limit) and evaluated in memory, rather
 * than per-set round-trips.
 */
@Service
public class ContentSelectionService {

    private static final Logger log = LoggerFactory.getLogger(ContentSelectionService.class);

    /** Common, offer-independent content (legacy: {@code oam.offer_id is null and name='Summary Level'}). */
    public static final String SUMMARY_LEVEL = "Summary Level";

    /** Oracle caps a literal {@code IN} list at 1000 elements. */
    private static final int IN_CHUNK = 1000;

    private static final String CONTENT_SETS_FOR_OFFER = """
            select distinct cc.content_set_id as objectid
              from content_criteria cc, offer_accessor_mapping oam, offer_definition od
             where cc.accessor_mapping_id = oam.objectid
               and oam.offer_id = od.objectid(+)
               and cc.deleted != 'y'
               and (od.name = ? or (oam.offer_id is null and ? = 'Summary Level'))
            """;

    private final JdbcTemplate jdbc;

    public ContentSelectionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Resolve the ordered, de-duplicated set of {@code content_order_link} ids for the given offers,
     * honouring each content set's criteria against the interview answers.
     */
    public List<Long> resolveContentOrderLinkIds(List<String> offerNames, InterviewContext ctx) {
        // 1. Distinct content-set ids across all offers + the Summary Level common content.
        Set<Long> contentSetIds = new LinkedHashSet<>();
        List<String> names = new ArrayList<>(offerNames);
        names.add(SUMMARY_LEVEL);
        for (String name : names) {
            contentSetIds.addAll(jdbc.queryForList(CONTENT_SETS_FOR_OFFER, Long.class, name, name));
        }
        if (contentSetIds.isEmpty()) {
            return List.of();
        }

        // 2. Bulk-load criteria + linkages for all sets (chunked IN), grouped by content_set_id.
        Map<Long, List<Criterion>> criteriaBySet = loadCriteria(contentSetIds);
        Map<Long, List<Long>> linkagesBySet = loadLinkages(contentSetIds);

        // 3. Union the linkages of every content set whose criteria all hold. (The legacy
        // ContentAction also "removes" a failing set's links, but that is for interactive
        // re-cache/de-selection; for a one-shot build the document is the union of the passing sets,
        // and a failing variant must not clobber links another passing variant contributed.)
        Set<Long> linkIds = new LinkedHashSet<>();
        for (Long setId : contentSetIds) {
            List<Long> linkages = linkagesBySet.getOrDefault(setId, List.of());
            if (!linkages.isEmpty() && meetsAllCriteria(criteriaBySet.getOrDefault(setId, List.of()), ctx)) {
                linkIds.addAll(linkages);
            }
        }
        log.info("Resolved {} content-order-link ids from {} content sets for offers {}",
                linkIds.size(), contentSetIds.size(), offerNames);
        return new ArrayList<>(linkIds);
    }

    private Map<Long, List<Criterion>> loadCriteria(Set<Long> setIds) {
        Map<Long, List<Criterion>> bySet = new LinkedHashMap<>();
        for (List<Long> chunk : chunk(setIds)) {
            String sql = "select cc.content_set_id, oam.accessor, cc.comparator, cc.value_to_compare"
                    + " from content_criteria cc, offer_accessor_mapping oam"
                    + " where cc.accessor_mapping_id = oam.objectid and cc.deleted != 'y'"
                    + " and cc.content_set_id in (" + placeholders(chunk.size()) + ")";
            jdbc.query(sql, rs -> {
                bySet.computeIfAbsent(rs.getLong("content_set_id"), k -> new ArrayList<>())
                        .add(new Criterion(rs.getString("accessor"), rs.getString("comparator"),
                                rs.getString("value_to_compare")));
            }, chunk.toArray());
        }
        return bySet;
    }

    private Map<Long, List<Long>> loadLinkages(Set<Long> setIds) {
        Map<Long, List<Long>> bySet = new LinkedHashMap<>();
        for (List<Long> chunk : chunk(setIds)) {
            String sql = "select content_set_id, content_order_link_id from content_set_linkage"
                    + " where deleted != 'y' and content_set_id in (" + placeholders(chunk.size()) + ")";
            jdbc.query(sql, rs -> {
                bySet.computeIfAbsent(rs.getLong("content_set_id"), k -> new ArrayList<>())
                        .add(rs.getLong("content_order_link_id"));
            }, chunk.toArray());
        }
        return bySet;
    }

    /** Legacy {@code ContentAction.meetsAllCriteria}: every criterion of the set must pass. */
    private boolean meetsAllCriteria(List<Criterion> criteria, InterviewContext ctx) {
        for (Criterion c : criteria) {
            Operators.Operator op = Operators.OPERATORS.get(c.comparator());
            if (op == null) {
                throw new IllegalStateException("invalid comparator " + c.comparator());
            }
            Object value = ctx.getString("dc.configuration.interview." + c.accessor());
            if (!op.test(value, c.value() == null ? "" : c.value())) {
                return false;
            }
        }
        return true;
    }

    private static String placeholders(int n) {
        return String.join(",", java.util.Collections.nCopies(n, "?"));
    }

    private static List<List<Long>> chunk(Set<Long> ids) {
        List<Long> all = new ArrayList<>(ids);
        List<List<Long>> chunks = new ArrayList<>();
        for (int i = 0; i < all.size(); i += IN_CHUNK) {
            chunks.add(all.subList(i, Math.min(i + IN_CHUNK, all.size())));
        }
        return chunks;
    }

    private record Criterion(String accessor, String comparator, String value) {
    }
}
