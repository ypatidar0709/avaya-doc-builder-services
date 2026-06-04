package com.avaya.eproject.iso.sow.render;

import com.avaya.eproject.iso.sow.content.DocumentContentService;
import com.avaya.eproject.iso.sow.ipt.ImportResult;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import com.avaya.eproject.iso.sow.render.docx4j.HeaderFooterBuilder;
import com.avaya.eproject.iso.sow.render.docx4j.StyleApplier;
import org.docx4j.Docx4J;
import org.docx4j.convert.in.xhtml.XHTMLImporterImpl;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.wml.ObjectFactory;
import org.docx4j.wml.SectPr;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.List;

/**
 * Replaces documentooxml.rs: assemble HTML → XHTML → docx4j WordML, apply styles/margins/header/footer,
 * and return the {@code .docx} bytes (what {@code storeDocument} persists to
 * {@code ASD_SS_SOW_REQUEST.DOCUMENT}).
 *
 * <p>The HTML intermediate representation is kept as the validation seam (golden L1 in the plan).
 * Page margins are 720 twips (0.5") all sides (legacy {@code alterSections}). File-naming
 * (SOW {@code "SOW Document for <config>.docx"} / SDD {@code "SDD_<mc>_<cfg>_<ts>.docx"}) is applied
 * by the caller when persisting/streaming; here we only produce bytes.
 */
@Service
public class DocxRenderingService {

    private static final Logger log = LoggerFactory.getLogger(DocxRenderingService.class);
    private static final BigInteger MARGIN_TWIPS = BigInteger.valueOf(720);

    private final DocumentContentService contentService;
    private final StyleApplier styleApplier;
    private final HeaderFooterBuilder headerFooterBuilder;
    private final HtmlTidy htmlTidy;
    private final com.avaya.eproject.iso.sow.render.docx4j.ImageEmbedder images;
    private final com.avaya.eproject.iso.sow.render.docx4j.WordmlPrimitives wmlPrimitives;
    private final ObjectFactory factory = new ObjectFactory();

    public DocxRenderingService(DocumentContentService contentService,
                                StyleApplier styleApplier,
                                HeaderFooterBuilder headerFooterBuilder,
                                HtmlTidy htmlTidy,
                                com.avaya.eproject.iso.sow.render.docx4j.ImageEmbedder images,
                                com.avaya.eproject.iso.sow.render.docx4j.WordmlPrimitives wmlPrimitives) {
        this.contentService = contentService;
        this.styleApplier = styleApplier;
        this.headerFooterBuilder = headerFooterBuilder;
        this.htmlTidy = htmlTidy;
        this.images = images;
        this.wmlPrimitives = wmlPrimitives;
    }

    /** Build the .docx for the current interview state. */
    public byte[] render(InterviewContext ctx, ImportResult imported) {
        String templateFormat = ctx.templateFormat();
        boolean isSdd = templateFormat != null && templateFormat.startsWith("SDD");
        String language = ctx.language();

        try {
            WordprocessingMLPackage pkg = WordprocessingMLPackage.createPackage();
            MainDocumentPart main = pkg.getMainDocumentPart();

            styleApplier.apply(pkg, isSdd);

            // Cover page (SOW only): page-anchored sidebar + Avaya logo, before the body content
            // (legacy processXML adds these to the main part ahead of the converted HTML).
            if (!isSdd) {
                String sidebar = (templateFormat != null && templateFormat.contains("BSD"))
                        ? "avaya_bsd_sidebar.gif" : "avaya_cover_sidebar.gif";
                main.getContent().add(images.anchoredImage(pkg, main, sidebar, "Avaya cover sidebar", false));
                main.getContent().add(images.inlineImage(pkg, main, "avaya_logo_crisp.jpg", "Avaya cover logo"));
            }

            String html = contentService.assembleHtml(ctx, imported, language);
            String xhtml = htmlTidy.toXhtml(html);

            XHTMLImporterImpl importer = new XHTMLImporterImpl(pkg);
            List<Object> converted = importer.convert(xhtml, null);
            main.getContent().addAll(converted);
            removeEmptyTableRows(main);
            separateAdjacentTables(main.getContent());
            forceDefaultFont(main);

            SectPr sectPr = ensureSectPr(main);
            applyMargins(sectPr);
            // Title page (SOW): first page has its own (empty) header so the Avaya header logo does
            // not bleed onto the cover (legacy processXML setTitlePg(true)).
            if (!isSdd) {
                org.docx4j.wml.BooleanDefaultTrue titlePg = factory.createBooleanDefaultTrue();
                titlePg.setVal(true);
                sectPr.setTitlePg(titlePg);
            }
            headerFooterBuilder.apply(pkg, sectPr, isSdd, footerText(ctx, isSdd));

            return toBytes(pkg);
        } catch (Exception e) {
            // Legacy logHtml(e): dump the intermediate HTML for debugging, then rethrow.
            log.error("docx render failed (templateFormat={}, lang={})", templateFormat, language, e);
            throw new DocxRenderingException("Failed to render document", e);
        }
    }

    /**
     * docx4j's XHTML import can emit table rows with no cells (e.g. from spacer/empty {@code <tr>}s);
     * a {@code <w:tr>} with no {@code <w:tc>} is invalid OOXML and makes Word refuse to open the file.
     * Remove any such empty rows from every table (including nested).
     */
    private void removeEmptyTableRows(MainDocumentPart main) {
        org.docx4j.finders.ClassFinder finder = new org.docx4j.finders.ClassFinder(org.docx4j.wml.Tbl.class);
        new org.docx4j.TraversalUtil(main.getContent(), finder);
        for (Object o : finder.results) {
            org.docx4j.wml.Tbl tbl = (org.docx4j.wml.Tbl) o;
            tbl.getContent().removeIf(rowObj -> {
                Object v = (rowObj instanceof jakarta.xml.bind.JAXBElement<?> je) ? je.getValue() : rowObj;
                if (v instanceof org.docx4j.wml.Tr tr) {
                    return tr.getContent().stream().noneMatch(c ->
                            ((c instanceof jakarta.xml.bind.JAXBElement<?> ce) ? ce.getValue() : c)
                                    instanceof org.docx4j.wml.Tc);
                }
                return false;
            });
        }
    }

    /**
     * OOXML forbids two tables that are directly adjacent (and a body must not end with a table);
     * Word refuses to open such a document. Insert an empty paragraph between consecutive tables.
     */
    private void separateAdjacentTables(List<Object> content) {
        for (int i = content.size() - 1; i > 0; i--) {
            if (isTable(content.get(i)) && isTable(content.get(i - 1))) {
                content.add(i, factory.createP());
            }
        }
    }

    /**
     * docx4j's XHTML import stamps an explicit {@code Times New Roman} on every run, overriding the
     * Arial Unicode MS doc-default. Force the legacy font ({@code setFont}) onto every run so the body
     * matches the reference, preserving each run's other properties (bold/size/color).
     */
    private void forceDefaultFont(MainDocumentPart main) {
        org.docx4j.finders.ClassFinder finder = new org.docx4j.finders.ClassFinder(org.docx4j.wml.R.class);
        new org.docx4j.TraversalUtil(main.getContent(), finder);
        for (Object o : finder.results) {
            org.docx4j.wml.R run = (org.docx4j.wml.R) o;
            org.docx4j.wml.RPr rpr = run.getRPr();
            if (rpr == null) {
                rpr = factory.createRPr();
                run.setRPr(rpr);
            }
            rpr.setRFonts(wmlPrimitives.arialUnicodeFonts());
        }
    }

    private boolean isTable(Object o) {
        Object v = (o instanceof jakarta.xml.bind.JAXBElement<?> je) ? je.getValue() : o;
        return v instanceof org.docx4j.wml.Tbl;
    }

    private SectPr ensureSectPr(MainDocumentPart main) {
        SectPr sectPr = main.getJaxbElement().getBody().getSectPr();
        if (sectPr == null) {
            sectPr = factory.createSectPr();
            main.getJaxbElement().getBody().setSectPr(sectPr);
        }
        return sectPr;
    }

    private void applyMargins(SectPr sectPr) {
        SectPr.PgMar margin = factory.createSectPrPgMar();
        margin.setTop(MARGIN_TWIPS);
        margin.setBottom(MARGIN_TWIPS);
        margin.setLeft(MARGIN_TWIPS);
        margin.setRight(MARGIN_TWIPS);
        sectPr.setPgMar(margin);
    }

    private String footerText(InterviewContext ctx, boolean isSdd) {
        // TODO(port): localized footer labels (page/version/date) from SOW_LANGUAGE via getLanguageRecord.
        return isSdd ? "" : "Avaya — Confidential and Proprietary";
    }

    private byte[] toBytes(WordprocessingMLPackage pkg) throws Exception {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Docx4J.save(pkg, out, Docx4J.FLAG_SAVE_ZIP_FILE);
            return out.toByteArray();
        }
    }
}
