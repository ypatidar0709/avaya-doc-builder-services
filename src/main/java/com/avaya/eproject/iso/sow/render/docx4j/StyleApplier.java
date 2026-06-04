package com.avaya.eproject.iso.sow.render.docx4j;

import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.StyleDefinitionsPart;
import org.docx4j.wml.DocDefaults;
import org.docx4j.wml.HpsMeasure;
import org.docx4j.wml.PPr;
import org.docx4j.wml.RPr;
import org.docx4j.wml.Style;
import org.docx4j.wml.Styles;
import org.springframework.stereotype.Component;

/**
 * Ports {@code alterStyles} / {@code changeFontOfStyle} (documentooxmlcommon.rs §7). Applies the
 * exact styling spec the legacy document depends on:
 *
 * <table>
 *   <tr><td>Default</td><td>Arial Unicode MS, 9pt, keepLines + keepNext</td></tr>
 *   <tr><td>Heading1</td><td>SDD 11pt / non-SDD 16pt, bold, red #C00000</td></tr>
 *   <tr><td>Heading2</td><td>14pt bold (red for SDD)</td></tr>
 *   <tr><td>Heading3</td><td>12pt bold (L4 uppercase handled in HTML preprocessing)</td></tr>
 * </table>
 */
@Component
public class StyleApplier {

    private final WordmlPrimitives wml;

    public StyleApplier(WordmlPrimitives wml) {
        this.wml = wml;
    }

    public void apply(WordprocessingMLPackage pkg, boolean isSdd) {
        StyleDefinitionsPart sdp = pkg.getMainDocumentPart().getStyleDefinitionsPart();
        if (sdp == null) {
            return;
        }
        Styles styles = sdp.getJaxbElement();
        applyDocDefaults(styles);
        for (Style style : styles.getStyle()) {
            String id = style.getStyleId();
            if (id == null) {
                continue;
            }
            switch (id) {
                case "Heading1" -> styleHeading(style, isSdd ? 11 : 16, true, WordmlPrimitives.HEADING_RED);
                case "Heading2" -> styleHeading(style, 14, true, isSdd ? WordmlPrimitives.HEADING_RED : null);
                case "Heading3" -> styleHeading(style, 12, true, null);
                default -> { /* leave other styles untouched */ }
            }
        }
    }

    private void applyDocDefaults(Styles styles) {
        DocDefaults docDefaults = styles.getDocDefaults();
        if (docDefaults == null) {
            docDefaults = wml.factory().createDocDefaults();
            styles.setDocDefaults(docDefaults);
        }
        DocDefaults.RPrDefault rPrDefault = docDefaults.getRPrDefault();
        if (rPrDefault == null) {
            rPrDefault = wml.factory().createDocDefaultsRPrDefault();
            docDefaults.setRPrDefault(rPrDefault);
        }
        RPr rpr = rPrDefault.getRPr();
        if (rpr == null) {
            rpr = wml.factory().createRPr();
            rPrDefault.setRPr(rpr);
        }
        rpr.setRFonts(wml.arialUnicodeFonts());
        HpsMeasure size = wml.factory().createHpsMeasure();
        size.setVal(wml.getFontSize(9));
        rpr.setSz(size);
        rpr.setSzCs(size);
    }

    private void styleHeading(Style style, int points, boolean bold, String hexColor) {
        RPr rpr = wml.buildRPr(points, bold, hexColor);
        style.setRPr(rpr);

        // keepLines + keepNext so headings don't orphan at page bottoms (legacy alterStyles)
        PPr ppr = style.getPPr();
        if (ppr == null) {
            ppr = wml.factory().createPPr();
            style.setPPr(ppr);
        }
        ppr.setKeepLines(wml.factory().createBooleanDefaultTrue());
        ppr.setKeepNext(wml.factory().createBooleanDefaultTrue());
    }
}
