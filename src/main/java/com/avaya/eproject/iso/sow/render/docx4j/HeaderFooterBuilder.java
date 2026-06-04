package com.avaya.eproject.iso.sow.render.docx4j;

import jakarta.xml.bind.JAXBElement;
import org.docx4j.jaxb.Context;
import org.docx4j.openpackaging.exceptions.InvalidFormatException;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.PartName;
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart;
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart;
import org.docx4j.openpackaging.parts.relationships.Namespaces;
import org.docx4j.relationships.Relationship;
import org.docx4j.wml.CTSimpleField;
import org.docx4j.wml.Ftr;
import org.docx4j.wml.Hdr;
import org.docx4j.wml.HeaderReference;
import org.docx4j.wml.FooterReference;
import org.docx4j.wml.HdrFtrRef;
import org.docx4j.wml.ObjectFactory;
import org.docx4j.wml.P;
import org.docx4j.wml.SectPr;
import org.springframework.stereotype.Component;

/**
 * Ports {@code buildHeader(sectPr)} / {@code buildFooter(sectPr, tbl)} (documentooxml.rs §6 /
 * documentooxmlcommon.rs §7). Wires a {@link HeaderPart}/{@link FooterPart} into the section and
 * differentiates the SDD header (logo + localized title table) from the SOW header (Avaya header +
 * bar images). The footer carries the page-number field {@code PAGE \* MERGEFORMAT}.
 *
 * <p><b>Porting note:</b> image insertion (avaya_header_crisp.jpg / avaya_header_2.gif / SDD logo,
 * cover sidebar) is the remaining 1:1 work — see {@code newImage(...)} in the legacy file. This
 * builder establishes the header/footer parts and the page-number field; images are TODO.
 */
@Component
public class HeaderFooterBuilder {

    private final ObjectFactory factory = Context.getWmlObjectFactory();
    private final WordmlPrimitives wml;
    private final ImageEmbedder images;

    public HeaderFooterBuilder(WordmlPrimitives wml, ImageEmbedder images) {
        this.wml = wml;
        this.images = images;
    }

    public void apply(WordprocessingMLPackage pkg, SectPr sectPr, boolean isSdd, String footerText) {
        try {
            buildHeader(pkg, sectPr, isSdd);
            buildFooter(pkg, sectPr, footerText);
        } catch (InvalidFormatException e) {
            throw new IllegalStateException("Failed to build header/footer parts", e);
        }
    }

    private void buildHeader(WordprocessingMLPackage pkg, SectPr sectPr, boolean isSdd) throws InvalidFormatException {
        HeaderPart headerPart = new HeaderPart(new PartName("/word/content-header.xml"));
        Relationship rel = pkg.getMainDocumentPart().addTargetPart(headerPart);

        Hdr hdr = factory.createHdr();
        if (isSdd) {
            // SDD → Avaya logo + "Professional Services" title (legacy addSDDHeader).
            hdr.getContent().add(images.inlineImage(pkg, headerPart, "avaya_logo_crisp.jpg", "Avaya header logo"));
            hdr.getContent().add(wml.buildParagraph(wml.buildText("Professional Services", wml.buildRPr(16, true, null))));
        } else {
            // SOW → Avaya header logo + header bar (legacy buildHeader).
            hdr.getContent().add(images.inlineImage(pkg, headerPart, "avaya_header_crisp.jpg", "Avaya header logo"));
            hdr.getContent().add(images.inlineImage(pkg, headerPart, "avaya_header_2.gif", "Avaya header bar"));
        }
        headerPart.setJaxbElement(hdr);

        HeaderReference ref = factory.createHeaderReference();
        ref.setId(rel.getId());
        ref.setType(HdrFtrRef.DEFAULT);
        sectPr.getEGHdrFtrReferences().add(ref);
    }

    private void buildFooter(WordprocessingMLPackage pkg, SectPr sectPr, String footerText) throws InvalidFormatException {
        FooterPart footerPart = new FooterPart(new PartName("/word/content-footer.xml"));
        Relationship rel = pkg.getMainDocumentPart().addTargetPart(footerPart);

        Ftr ftr = factory.createFtr();
        if (footerText != null && !footerText.isBlank()) {
            ftr.getContent().add(wml.buildParagraph(wml.buildText(footerText, wml.buildRPr(8, false, null))));
        }
        ftr.getContent().add(pageNumberParagraph());
        footerPart.setJaxbElement(ftr);

        FooterReference ref = factory.createFooterReference();
        ref.setId(rel.getId());
        ref.setType(HdrFtrRef.DEFAULT);
        sectPr.getEGHdrFtrReferences().add(ref);
    }

    /** {@code PAGE \* MERGEFORMAT} simple field (legacy page numbering). */
    private P pageNumberParagraph() {
        CTSimpleField field = factory.createCTSimpleField();
        field.setInstr(" PAGE \\* MERGEFORMAT ");
        JAXBElement<CTSimpleField> fldSimple =
                new JAXBElement<>(new javax.xml.namespace.QName(Namespaces.NS_WORD12, "fldSimple"),
                        CTSimpleField.class, field);
        P p = factory.createP();
        p.getContent().add(fldSimple);
        return p;
    }
}
