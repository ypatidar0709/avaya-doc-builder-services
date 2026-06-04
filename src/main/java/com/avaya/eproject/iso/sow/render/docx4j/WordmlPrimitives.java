package com.avaya.eproject.iso.sow.render.docx4j;

import org.docx4j.wml.CTBorder;
import org.docx4j.wml.Color;
import org.docx4j.wml.HpsMeasure;
import org.docx4j.wml.ObjectFactory;
import org.docx4j.wml.P;
import org.docx4j.wml.R;
import org.docx4j.wml.RFonts;
import org.docx4j.wml.RPr;
import org.docx4j.wml.STBorder;
import org.docx4j.wml.Tbl;
import org.docx4j.wml.TblBorders;
import org.docx4j.wml.TblPr;
import org.docx4j.wml.TblWidth;
import org.docx4j.wml.Tc;
import org.docx4j.wml.TcPr;
import org.docx4j.wml.Text;
import org.docx4j.wml.Tr;
import org.springframework.stereotype.Component;

import java.math.BigInteger;

/**
 * Low-level docx4j WordML primitive library — the 1:1 port of documentooxmlcommon.rs builders
 * ({@code buildText}, {@code buildRPr}, {@code buildTbl/TblPr/TblBorders}, {@code buildTr},
 * {@code buildTc}, {@code getFontSize}, {@code setFont}).
 *
 * <p>Styling constants preserved from the legacy spec (§7):
 * default font <b>Arial Unicode MS</b>, table width <b>10800 dxa</b> centered, SDD/Heading red
 * {@code #C00000}.
 */
@Component
public class WordmlPrimitives {

    public static final String DEFAULT_FONT = "Arial Unicode MS";
    public static final String HEADING_RED = "C00000";
    public static final BigInteger TABLE_WIDTH_DXA = BigInteger.valueOf(10800);

    private final ObjectFactory factory = new ObjectFactory();

    public ObjectFactory factory() {
        return factory;
    }

    /** Half-points: Word stores font sizes ×2 (legacy {@code getFontSize(pt)}). */
    public BigInteger getFontSize(int points) {
        return BigInteger.valueOf((long) points * 2);
    }

    /** Force Arial Unicode MS across ascii/eastAsia/hAnsi/cs (legacy {@code setFont}). */
    public RFonts arialUnicodeFonts() {
        RFonts fonts = factory.createRFonts();
        fonts.setAscii(DEFAULT_FONT);
        fonts.setEastAsia(DEFAULT_FONT);
        fonts.setHAnsi(DEFAULT_FONT);
        fonts.setCs(DEFAULT_FONT);
        return fonts;
    }

    /** Legacy {@code buildRPr(fontSize, bold, color)}. */
    public RPr buildRPr(int points, boolean bold, String hexColor) {
        RPr rpr = factory.createRPr();
        rpr.setRFonts(arialUnicodeFonts());
        HpsMeasure size = factory.createHpsMeasure();
        size.setVal(getFontSize(points));
        rpr.setSz(size);
        rpr.setSzCs(size);
        if (bold) {
            org.docx4j.wml.BooleanDefaultTrue b = factory.createBooleanDefaultTrue();
            rpr.setB(b);
        }
        if (hexColor != null) {
            Color color = factory.createColor();
            color.setVal(hexColor);
            rpr.setColor(color);
        }
        return rpr;
    }

    /** Legacy {@code buildText} — a run carrying text with optional run properties. */
    public R buildText(String value, RPr rpr) {
        R run = factory.createR();
        if (rpr != null) {
            run.setRPr(rpr);
        }
        Text text = factory.createText();
        text.setValue(value == null ? "" : value);
        text.setSpace("preserve");
        run.getContent().add(text);
        return run;
    }

    public P buildParagraph(R run) {
        P p = factory.createP();
        p.getContent().add(run);
        return p;
    }

    /** Legacy {@code buildTbl} — fixed 10800 dxa, centered, single selective borders. */
    public Tbl buildTable() {
        Tbl tbl = factory.createTbl();
        TblPr tblPr = factory.createTblPr();

        TblWidth width = factory.createTblWidth();
        width.setW(TABLE_WIDTH_DXA);
        width.setType("dxa");
        tblPr.setTblW(width);

        org.docx4j.wml.JcEnumeration center = org.docx4j.wml.JcEnumeration.CENTER;
        org.docx4j.wml.Jc jc = factory.createJc();
        jc.setVal(center);
        tblPr.setJc(jc);

        tblPr.setTblBorders(singleBorders());
        tbl.setTblPr(tblPr);
        return tbl;
    }

    public TblBorders singleBorders() {
        TblBorders borders = factory.createTblBorders();
        borders.setTop(border());
        borders.setBottom(border());
        return borders;
    }

    private CTBorder border() {
        CTBorder b = factory.createCTBorder();
        b.setVal(STBorder.SINGLE);
        b.setSz(BigInteger.valueOf(4));
        b.setColor("auto");
        return b;
    }

    public Tr buildRow() {
        return factory.createTr();
    }

    public Tc buildCell(String text, RPr rpr) {
        Tc tc = factory.createTc();
        TcPr tcPr = factory.createTcPr();
        tc.setTcPr(tcPr);
        tc.getContent().add(buildParagraph(buildText(text, rpr)));
        return tc;
    }

    public void addCell(Tr row, Tc cell) {
        row.getContent().add(cell);
    }

    public void addRow(Tbl table, Tr row) {
        table.getContent().add(row);
    }
}
