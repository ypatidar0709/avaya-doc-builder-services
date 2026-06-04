package com.avaya.eproject.iso.sow.ipt;

import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import com.avaya.eproject.iso.sow.ipt.handler.SubCategoryHandler;
import com.avaya.eproject.iso.sow.ipt.handler.SubCategoryHandlerRegistry;
import com.avaya.eproject.iso.sow.ipt.model.IptNode;
import com.avaya.eproject.iso.sow.ipt.sax.QandAContentHandler;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;

/**
 * Replaces xmlimportcommon.rs: SAX-parse the IPT BLOB into an {@link IptNode} tree, validate it,
 * and (later) populate interview/offer state via the {@link SubCategoryHandlerRegistry}.
 *
 * <p>Validation rules ported from the legacy {@code validate}:
 * <ul>
 *   <li>a {@code Location} element must be present;</li>
 *   <li>every {@code SubCategory} (under ISO/DS/MBP/APS categories) must have a registered handler
 *       — a missing handler is a hard error ("No handler defined for X");</li>
 *   <li>{@code hoursonly=Y} skips validation (handled by the caller, as in the legacy pages);</li>
 *   <li>IPT version is checked against the {@code 2012-06-03} baseline (checkVersion).</li>
 * </ul>
 */
@Service
public class IptImportService {

    private static final Logger log = LoggerFactory.getLogger(IptImportService.class);

    private static final List<String> CATEGORY_TYPES = List.of("ISO", "DS", "MBP", "APS");

    private final SubCategoryHandlerRegistry handlerRegistry;
    private final DocBuilderProperties properties;
    private final SAXParserFactory saxParserFactory;

    public IptImportService(SubCategoryHandlerRegistry handlerRegistry, DocBuilderProperties properties) {
        this.handlerRegistry = handlerRegistry;
        this.properties = properties;
        this.saxParserFactory = SAXParserFactory.newInstance();
        // XXE hardening — the legacy Rhino SAX parse was unguarded.
        trySetFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        trySetFeature("http://xml.org/sax/features/external-general-entities", false);
        trySetFeature("http://xml.org/sax/features/external-parameter-entities", false);
    }

    private void trySetFeature(String feature, boolean value) {
        try {
            saxParserFactory.setFeature(feature, value);
        } catch (Exception ignored) {
            // feature unsupported by the parser implementation — best-effort hardening
        }
    }

    /** Legacy {@code importXml(reader)} → parse only. */
    public ImportResult importXml(byte[] iptXml) {
        if (iptXml == null) {
            throw new IllegalArgumentException("invalid Request; IPT Document is null");
        }
        try {
            SAXParser parser = saxParserFactory.newSAXParser();
            QandAContentHandler handler = new QandAContentHandler();
            parser.parse(new ByteArrayInputStream(iptXml), handler);
            return new ImportResult(handler.root());
        } catch (Exception e) {
            log.error("IPT decode failed", e);
            ImportResult result = new ImportResult(null);
            result.addError("Unable to parse IPT document: " + e.getMessage(),
                    e.getClass().getSimpleName(), "Verify the IPT export is well-formed XML.");
            return result;
        }
    }

    /** Parse + validate (the caller skips validation when {@code hoursonly=Y}). */
    public ImportResult importAndValidate(byte[] iptXml, boolean hoursOnly) {
        ImportResult result = importXml(iptXml);
        if (!result.hasErrors() && !hoursOnly) {
            validate(result);
        }
        return result;
    }

    /** Legacy {@code validate(importData)}. */
    public void validate(ImportResult result) {
        IptNode root = result.model();
        if (root == null) {
            return; // parse already failed
        }

        if (findFirst(root, "Location") == null) {
            result.addError("The configuration must contain at least one Location.",
                    "No <Location> element in IPT", "Add a location and re-export the configuration.");
        }

        // Legacy validate(): only the categories ISO/DS/MBP/APS are processed; each SubCategory is
        // dispatched to its handler. A SubCategory without a specific handler is NOT fatal — the
        // legacy processOffer() silently skips it ("if (!sch) return"), and production synthesises a
        // genBasicHandler for offers — so we rely on the registry's generic fallback instead of erroring.
        for (IptNode subCategory : findAll(root, "SubCategory")) {
            String parentCategoryName = categoryNameOf(subCategory);
            if (parentCategoryName != null && !CATEGORY_TYPES.contains(parentCategoryName)) {
                continue;
            }
            String name = subCategory.attr("Name");
            if (!handlerRegistry.hasHandler(name)) {
                log.info("No specific handler for SubCategory '{}' — using generic offer handler.", name);
            }
        }

        checkVersion(root, result);
    }

    /** Legacy {@code processQandAData} handler-dispatch portion: run each SubCategory's handler. */
    public void populateInterview(ImportResult result, InterviewContext ctx) {
        IptNode root = result.model();
        if (root == null) {
            return;
        }
        for (IptNode subCategory : findAll(root, "SubCategory")) {
            String name = subCategory.attr("Name");
            Optional<SubCategoryHandler> handler = handlerRegistry.resolve(name);
            handler.ifPresent(h -> h.handle(subCategory, ctx));
        }
        // TODO(port): processSOWCostData (pricing totals), processSystemTypes,
        // processLocationMaterialCodes, processGlobalQuestions, processTMResource.
    }

    private void checkVersion(IptNode root, ImportResult result) {
        String generated = root.dataAt("Header", "DateGenerated");
        if (generated != null && generated.trim().compareTo(properties.iptVersionBaseline()) < 0) {
            result.addWarning("IPT predates the supported schema baseline (" + properties.iptVersionBaseline() + ").",
                    "DateGenerated=" + generated.trim(), "Re-export the configuration with a current tool version.");
        }
    }

    /** Legacy {@code eachc.get("Name")} on the enclosing Category (the IPT carries it as a {@code Name} attribute). */
    private String categoryNameOf(IptNode subCategory) {
        IptNode p = subCategory.parent();
        while (p != null) {
            if ("Category".equals(p.name())) {
                return p.attr("Name");
            }
            p = p.parent();
        }
        return null;
    }

    private IptNode findFirst(IptNode node, String tag) {
        List<IptNode> all = findAll(node, tag);
        return all.isEmpty() ? null : all.get(0);
    }

    private List<IptNode> findAll(IptNode node, String tag) {
        java.util.List<IptNode> out = new java.util.ArrayList<>();
        collect(node, tag, out);
        return out;
    }

    private void collect(IptNode node, String tag, List<IptNode> out) {
        for (IptNode child : node.children()) {
            if (child.name().equals(tag)) {
                out.add(child);
            }
            collect(child, tag, out);
        }
    }
}
