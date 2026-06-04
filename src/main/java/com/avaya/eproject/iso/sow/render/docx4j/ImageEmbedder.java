package com.avaya.eproject.iso.sow.render.docx4j;

import org.docx4j.dml.CTPoint2D;
import org.docx4j.dml.wordprocessingDrawing.Anchor;
import org.docx4j.dml.wordprocessingDrawing.CTPosH;
import org.docx4j.dml.wordprocessingDrawing.CTPosV;
import org.docx4j.dml.wordprocessingDrawing.CTWrapSquare;
import org.docx4j.dml.wordprocessingDrawing.Inline;
import org.docx4j.dml.wordprocessingDrawing.STRelFromH;
import org.docx4j.dml.wordprocessingDrawing.STRelFromV;
import org.docx4j.dml.wordprocessingDrawing.STWrapText;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.Part;
import org.docx4j.openpackaging.parts.WordprocessingML.BinaryPartAbstractImage;
import org.docx4j.wml.Drawing;
import org.docx4j.wml.ObjectFactory;
import org.docx4j.wml.P;
import org.docx4j.wml.R;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.InputStream;

/**
 * Ports {@code newImage(sourcePart, bytes, …)} / {@code setAnchor(anchor, image)}
 * (documentooxmlcommon.rs §Images). Embeds a classpath image as either an inline drawing (header
 * logos, cover logo) or a page-anchored drawing (cover sidebar), returning the wrapping paragraph.
 *
 * <p>Image bytes are read from {@code classpath:/images/<name>} (the assets copied from the legacy
 * {@code common/web/common/images}).
 */
@Component
public class ImageEmbedder {

    private final ObjectFactory factory = new ObjectFactory();
    private final org.docx4j.dml.wordprocessingDrawing.ObjectFactory dmlFactory =
            new org.docx4j.dml.wordprocessingDrawing.ObjectFactory();

    private int docPrId = 1;

    /** Read an image asset's bytes from {@code classpath:/images/<name>}. */
    public byte[] load(String name) {
        try (InputStream in = new ClassPathResource("images/" + name).getInputStream()) {
            return StreamUtils.copyToByteArray(in);
        } catch (Exception e) {
            throw new IllegalStateException("Missing image asset: images/" + name, e);
        }
    }

    /** Legacy {@code newImage(..., anchor=false)} — an inline image in its own paragraph. */
    public P inlineImage(WordprocessingMLPackage pkg, Part sourcePart, String imageName, String altText) {
        Inline inline = createInline(pkg, sourcePart, imageName, altText);
        return wrap(inline, null);
    }

    /** Legacy {@code newImage(..., anchor=true)} — a page-anchored image (cover sidebar). */
    public P anchoredImage(WordprocessingMLPackage pkg, Part sourcePart, String imageName, String altText,
                           boolean isSdd) {
        Inline inline = createInline(pkg, sourcePart, imageName, altText);
        Anchor anchor = buildAnchor(inline, isSdd);
        return wrap(null, anchor);
    }

    private Inline createInline(WordprocessingMLPackage pkg, Part sourcePart, String imageName, String altText) {
        try {
            BinaryPartAbstractImage imagePart =
                    BinaryPartAbstractImage.createImagePart(pkg, sourcePart, load(imageName));
            int id = docPrId++;
            return imagePart.createImageInline("images/" + imageName, altText, id, id + 1000, false);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to embed image " + imageName, e);
        }
    }

    private P wrap(Inline inline, Anchor anchor) {
        P p = factory.createP();
        R r = factory.createR();
        p.getContent().add(r);
        Drawing drawing = factory.createDrawing();
        r.getContent().add(drawing);
        drawing.getAnchorOrInline().add(anchor != null ? anchor : inline);
        return p;
    }

    /** Legacy {@code setAnchor} — page-relative positioning with square text wrap (cover sidebar). */
    private Anchor buildAnchor(Inline image, boolean isSdd) {
        Anchor anchor = dmlFactory.createAnchor();

        CTPoint2D simplePos = new CTPoint2D();
        simplePos.setX(0L);
        simplePos.setY(0L);
        anchor.setSimplePos(simplePos);
        anchor.setSimplePosAttr(false);

        long posH = isSdd ? 457200L : -466725L;
        long posV = isSdd ? -19050L : -457200L;

        CTPosH ctPosH = new CTPosH();
        ctPosH.setRelativeFrom(STRelFromH.PAGE);
        ctPosH.setPosOffset((int) posH);
        anchor.setPositionH(ctPosH);

        CTPosV ctPosV = new CTPosV();
        ctPosV.setRelativeFrom(STRelFromV.PARAGRAPH);
        ctPosV.setPosOffset((int) posV);
        anchor.setPositionV(ctPosV);

        anchor.setAllowOverlap(true);
        anchor.setLayoutInCell(true);
        anchor.setLocked(false);
        anchor.setBehindDoc(false);
        anchor.setRelativeHeight(251658240L);

        anchor.setDistR(114300L);
        anchor.setDistL(114300L);
        anchor.setDistB(0L);
        anchor.setDistT(0L);

        anchor.setExtent(image.getExtent());
        anchor.setEffectExtent(image.getEffectExtent());
        anchor.setGraphic(image.getGraphic());
        anchor.setCNvGraphicFramePr(image.getCNvGraphicFramePr());
        anchor.setDocPr(image.getDocPr());

        CTWrapSquare wrapSquare = new CTWrapSquare();
        wrapSquare.setWrapText(STWrapText.BOTH_SIDES);
        anchor.setWrapSquare(wrapSquare);
        return anchor;
    }
}
