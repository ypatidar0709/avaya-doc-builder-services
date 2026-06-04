package com.avaya.eproject.iso.sow.content.selection;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Ports the legacy {@code basicGetContent}: for a {@code content_order_link} id, fetch the unique
 * content text ({@code ContentSelectUnique}) and the section-order path that positions it
 * ({@code ContentSectionOrderSelect}). The dotted {@code sequence} (e.g. {@code 00001.00004}) orders
 * the assembled document; the section path also yields the (numbered) section headers.
 *
 * <p>Master/BSD overlays ({@code ContentSelectUniqueMaster/BSD}) are not yet wired — the standard
 * non-master, non-BSD path is used (verified for the SOW reference).
 */
@Service
public class ContentFetchService {

    private static final String CONTENT_SELECT_UNIQUE = """
            select t.text as text, cd.name as name
              from content_order_link col, content_definition cd, content_text t
             where cd.objectid = t.content_definition_id
               and col.content_definition_id = cd.objectid
               and t.iso_language_code = ?
               and col.objectid = ?
               and cd.deleted = 'n'
            """;

    /** Section-order hierarchy from the link's section up to the root, leaf-last (legacy ORDER BY rn DESC). */
    private static final String SECTION_ORDER_SELECT = """
            select so.seq as seq, sht.text as header, sh.page_break as page_break
              from (select rownum as rn, o.objectid, lpad(sequence, 5, '0') as seq
                      from section_order o
                     start with o.objectid = (select section_order_id from content_order_link where objectid = ?)
                   connect by o.objectid = prior o.parent_id) so,
                   header_order_link hol, section_header sh, section_header_text sht
             where so.objectid = hol.section_order_id(+)
               and hol.section_header_id = sh.objectid(+)
               and sh.objectid = sht.section_header_id(+)
               and sht.iso_language_code(+) = ?
             order by rn desc
            """;

    private final JdbcTemplate jdbc;

    public ContentFetchService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Fetch text + section path for one content-order link; {@code null} if it has no text in the language. */
    public Fragment fetch(long contentOrderLinkId, String language) {
        List<String[]> rows = jdbc.query(CONTENT_SELECT_UNIQUE,
                (rs, n) -> new String[] {rs.getString("text"), rs.getString("name")},
                language, contentOrderLinkId);
        if (rows.isEmpty()) {
            return null;
        }
        String text = rows.get(0)[0];
        String name = rows.get(0)[1];

        List<Section> path = jdbc.query(SECTION_ORDER_SELECT,
                (rs, n) -> new Section(rs.getString("seq"), rs.getString("header"),
                        "y".equalsIgnoreCase(rs.getString("page_break"))),
                contentOrderLinkId, language);

        StringBuilder seq = new StringBuilder();
        for (Section s : path) {
            if (seq.length() > 0) {
                seq.append('.');
            }
            seq.append(s.seq() == null ? "?" : s.seq());
        }
        return new Fragment(contentOrderLinkId, name, text, seq.toString(), path);
    }

    /** A resolved content fragment: body text plus the ordered section path that positions/labels it. */
    public record Fragment(long contentOrderLinkId, String name, String text, String sequence,
                           List<Section> sectionPath) {
        public List<Section> sectionPath() {
            return sectionPath == null ? new ArrayList<>() : sectionPath;
        }
    }

    /** One node of the section-order hierarchy (root-first after assembly): its sequence + header label. */
    public record Section(String seq, String header, boolean pageBreak) {
    }
}
