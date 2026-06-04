package com.avaya.eproject.iso.sow.content;

import com.avaya.eproject.iso.sow.content.macro.MacroDbSupport;
import com.avaya.eproject.iso.sow.content.macro.MacroEngine;
import com.avaya.eproject.iso.sow.content.macro.OfferMacroRoot;
import com.avaya.eproject.iso.sow.content.selection.ContentFetchService;
import com.avaya.eproject.iso.sow.content.selection.ContentFetchService.Fragment;
import com.avaya.eproject.iso.sow.content.selection.ContentFetchService.Section;
import com.avaya.eproject.iso.sow.content.selection.ContentSelectionService;
import com.avaya.eproject.iso.sow.content.table.PricingTableBuilder;
import com.avaya.eproject.iso.sow.ipt.ImportResult;
import com.avaya.eproject.iso.sow.ipt.model.IptNode;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Replaces the content-assembly half of documentbuildercommon.rs
 * ({@code getDocumentContent}/{@code processDocument}/{@code replaceVariables}).
 *
 * <p>Walks the ordered CONTENT fragments, expands each fragment's embedded macros via
 * {@link MacroEngine}, and emits the assembled HTML intermediate representation — the validation
 * seam the plan diffs first (golden L1).
 */
@Service
public class DocumentContentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentContentService.class);

    /** Category types under which a SubCategory Name is an offer (legacy validate filter). */
    private static final List<String> OFFER_CATEGORIES = List.of("ISO", "DS", "MBP", "APS");

    private final ContentSelectionService contentSelection;
    private final ContentFetchService contentFetch;
    private final MacroEngine macroEngine;
    private final MacroDbSupport macroDbSupport;
    private final PricingTableBuilder pricingTableBuilder;

    public DocumentContentService(ContentSelectionService contentSelection,
                                  ContentFetchService contentFetch,
                                  MacroEngine macroEngine,
                                  MacroDbSupport macroDbSupport,
                                  PricingTableBuilder pricingTableBuilder) {
        this.contentSelection = contentSelection;
        this.contentFetch = contentFetch;
        this.macroEngine = macroEngine;
        this.macroDbSupport = macroDbSupport;
        this.pricingTableBuilder = pricingTableBuilder;
    }

    /**
     * Assemble the document body HTML for the current interview state and language.
     *
     * @param ctx      interview context (already populated by handlers)
     * @param imported parsed IPT (used to derive location names for the locationRepeater macro)
     * @param language ISO language code (en/de/es/fr/it/pt)
     */
    public String assembleHtml(InterviewContext ctx, ImportResult imported, String language) {
        applyDocumentDefaults(ctx);
        // Cover author + SOW date come from the IPT Header (legacy validate seeds generatedByName;
        // getPreparedBy formats the date), not the DB columns which are typically blank here.
        if (imported != null && imported.model() != null) {
            String generatedBy = imported.model().dataAt("Header", "GeneratedByName");
            if (generatedBy != null && !generatedBy.isBlank()) {
                ctx.putData("generatedByName", generatedBy.trim());
            }
            String dateGenerated = imported.model().dataAt("Header", "DateGenerated");
            if (dateGenerated != null && !dateGenerated.isBlank()) {
                ctx.putData("config_generated_date", dateGenerated.trim());
            }
        }
        OfferMacroRoot root = new OfferMacroRoot(ctx, locationNames(imported), macroDbSupport);

        List<Fragment> fragments = fetchOrdered(ctx, imported, language);

        // Pass 1 — build the table of contents (legacy processTOC, before the body): the level-2
        // headers, numbered by sid(), as anchor links. showTOC() returns this during the body pass.
        root.setTableOfContents(buildTableOfContents(fragments, root));

        // Pass 2 — the document body (legacy processOOXML). Reset sid() counters so numbering restarts.
        root.resetSectionIds();
        StringBuilder html = new StringBuilder();
        html.append("<html><body>");

        Set<String> emittedSections = new HashSet<>();
        for (Fragment fragment : fragments) {
            if (isIgnored(fragment)) {
                continue; // legacy ignoreContent: cover placeholders (logo/text) + form controls
            }
            // Emit each not-yet-seen section header along this fragment's root→leaf path. Section
            // level 1 is the document-type root ("R5 SOW") — the legacy eligibility gate that is never
            // printed; real headings start at level 2 (legacy processOOXML + preprocessHeaderXML).
            StringBuilder pathKey = new StringBuilder();
            int level = 0;
            for (Section section : fragment.sectionPath()) {
                level++;
                pathKey.append(section.seq()).append('/');
                if (!emittedSections.add(pathKey.toString())) {
                    continue;
                }
                if (level == 1) {
                    continue; // root gate ("R5 SOW") — not a printed heading
                }
                if (section.header() != null && !section.header().isBlank()) {
                    root.setCurrentSection(fragment.sequence(), level);
                    html.append(headerHtml(macroEngine.expand(section.header(), root), level));
                }
            }
            if (fragment.text() != null) {
                root.setCurrentSection(fragment.sequence(), Math.max(2, fragment.sectionPath().size()));
                html.append(macroEngine.expand(fragment.text(), root));
            }
            // Legacy displayForOOXML: a "TOC" fragment without an explicit showTOC() gets the TOC injected.
            String name = fragment.name() == null ? "" : fragment.name();
            String text = fragment.text() == null ? "" : fragment.text();
            if (name.contains("TOC") && !text.contains("showTOC")) {
                html.append(' ').append(root.showTOC()).append("<br />");
            }
        }
        // Pricing table is injected where the legacy <@getPricingTable()@> placeholder sat.
        html.append(pricingTableBuilder.build(ctx, root, language));
        html.append("</body></html>");
        return html.toString();
    }

    /**
     * Legacy {@code processTOC}: the table of contents is the level-2 section headers (numbered via
     * {@code sid()}), each an anchor link to its heading. Uses fresh {@code sid()} counters.
     */
    private String buildTableOfContents(List<Fragment> fragments, OfferMacroRoot root) {
        root.resetSectionIds();
        StringBuilder toc = new StringBuilder();
        Set<String> seen = new HashSet<>();
        for (Fragment fragment : fragments) {
            if (isIgnored(fragment)) {
                continue;
            }
            StringBuilder pathKey = new StringBuilder();
            int level = 0;
            for (Section section : fragment.sectionPath()) {
                level++;
                pathKey.append(section.seq()).append('/');
                if (!seen.add(pathKey.toString()) || level != 2) {
                    continue; // only top-level (level-2) sections appear in the TOC
                }
                if (section.header() == null || section.header().isBlank()) {
                    continue;
                }
                root.setCurrentSection(fragment.sequence(), level);
                String header = macroEngine.expand(section.header(), root);
                if ("Table of Contents".equals(header.trim())) {
                    continue;
                }
                toc.append("<br /><a href=\"#_Toc").append(anchorId(header)).append("\">")
                        .append(header).append("</a>");
            }
        }
        return toc.toString();
    }

    /** Legacy {@code header.replace(/ /g, "")} anchor key (must match between TOC link and heading). */
    private static String anchorId(String header) {
        return header.replace(" ", "");
    }

    /**
     * Resolve + fetch + order content fragments. Legacy {@code getContentAccessors()} →
     * {@code CacheContentActionsService} resolves the {@code content_order_link} set from the offers'
     * content sets (criteria evaluated against the interview answers); each is fetched via
     * {@code ContentSelectUnique} + {@code ContentSectionOrderSelect} and sorted by computed sequence.
     */
    private List<Fragment> fetchOrdered(InterviewContext ctx, ImportResult imported, String language) {
        List<String> offers = offerNames(imported);
        // Expose offers + locations to the macro layer (listOffers / getLocationDetailsTable).
        ctx.put("dc.configuration.interview.data.offerNamesList", offers);
        ctx.put("dc.configuration.interview.data.locationNamesList", locationNames(imported));
        List<Long> linkIds = contentSelection.resolveContentOrderLinkIds(offers, ctx);

        List<Fragment> fragments = new ArrayList<>();
        for (Long linkId : linkIds) {
            Fragment fragment = contentFetch.fetch(linkId, language);
            if (fragment != null) {
                fragments.add(fragment);
            }
        }
        fragments.sort(Comparator.comparing(f -> f.sequence() == null ? "" : f.sequence()));
        if (fragments.isEmpty()) {
            log.warn("No content fragments resolved for offers {} (language {}).", offers, language);
        }
        return fragments;
    }

    /**
     * Legacy documentbuildercommon.rs initialization (lines 2-5): default {@code data.templateFormat}
     * to {@code "US"} and seed {@code data.channel} from the opportunity channel. Content-selection
     * criteria reference these document-level accessors.
     */
    private void applyDocumentDefaults(InterviewContext ctx) {
        String tf = ctx.getData("templateFormat", "");
        if (tf == null || tf.isBlank()) {
            tf = "US";
        }
        ctx.putData("templateFormat", tf);

        String channel = ctx.getData("channel", "");
        if (channel == null || channel.isBlank()) {
            channel = ctx.getString("dc.opportunity.project.channel",
                    ctx.getString("dc.opportunity.channel", ""));
        }
        ctx.putData("channel", channel);
    }

    /** Cover placeholders handled by real images/code, and form controls — legacy {@code ignoreContent}. */
    private static final List<String> IGNORED_NAMES =
            List.of("Avaya Logo", "Avaya Text", "Executive Summary", "SOW Introduction");

    private boolean isIgnored(Fragment fragment) {
        String name = fragment.name() == null ? "" : fragment.name();
        for (String ignored : IGNORED_NAMES) {
            if (name.contains(ignored)) {
                return true;
            }
        }
        String text = fragment.text() == null ? "" : fragment.text();
        return text.contains("<select") || text.contains("<input");
    }

    /**
     * Port of {@code preprocessHeaderXML}: map a section level to its heading tag/style. Level 2 →
     * {@code <h1>} red {@code #C00000} 16pt + rule; level 3 → {@code <h2>}; level 4 → {@code <h3>}
     * uppercase. The {@code class} maps to the Word Heading style (applied by StyleApplier).
     */
    private String headerHtml(String header, int level) {
        String htag = "h" + Math.max(1, level - 1);
        String fontSize = "14pt";
        String color = "#000000";
        String cls = "Heading1";
        String custom = "";
        String hr = "";
        if (level == 2) {
            fontSize = "16pt";
            color = "#C00000";
            hr = "<hr />";
        } else if (level == 3) {
            cls = "Heading2";
        } else if (level == 4) {
            fontSize = "12pt";
            cls = "Heading3";
            custom = "text-transform: uppercase;";
        }
        return "<" + htag + " class=\"" + cls + "\" style=\"font-size: " + fontSize
                + "; font-weight: bold; color: " + color + "; " + custom + "\">"
                + "<a name=\"_Toc" + anchorId(header) + "\"></a>" + header + hr + "</" + htag + ">";
    }

    /** Offer names = SubCategory {@code Name}s under ISO/DS/MBP/APS categories (legacy validate filter). */
    private List<String> offerNames(ImportResult imported) {
        Set<String> names = new LinkedHashSet<>();
        if (imported != null && imported.model() != null) {
            collectOffers(imported.model(), null, names);
        }
        return new ArrayList<>(names);
    }

    private void collectOffers(IptNode node, String categoryName, Set<String> names) {
        String currentCategory = categoryName;
        if ("Category".equals(node.name())) {
            currentCategory = node.attr("Name");
        }
        if ("SubCategory".equals(node.name()) && currentCategory != null
                && OFFER_CATEGORIES.contains(currentCategory)) {
            String name = node.attr("Name");
            if (name != null && !name.isBlank()) {
                names.add(name);
            }
        }
        for (IptNode child : node.children()) {
            collectOffers(child, currentCategory, names);
        }
    }

    private List<String> locationNames(ImportResult imported) {
        List<String> names = new ArrayList<>();
        if (imported != null && imported.model() != null) {
            collectLocations(imported.model(), names);
        }
        return names;
    }

    private void collectLocations(IptNode node, List<String> names) {
        for (IptNode child : node.children()) {
            if ("Location".equals(child.name())) {
                String name = child.attr("Name");
                names.add(name == null ? child.attr("Number") : name);
            }
            collectLocations(child, names);
        }
    }
}
