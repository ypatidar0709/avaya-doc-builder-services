package com.avaya.eproject.iso.sow.render;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Entities;
import org.jsoup.parser.Tag;
import org.springframework.stereotype.Component;

/**
 * Replaces the legacy JTidy {@code tidyHtml} step with jsoup XHTML output (plan §3.5).
 * Produces well-formed XHTML the docx4j XHTML importer can consume, and reproduces the legacy
 * {@code Avaya Inc.} → {@code Avaya LLC} text fix.
 */
@Component
public class HtmlTidy {

    public String toXhtml(String html) {
        Document doc = Jsoup.parse(html == null ? "" : html);
        wrapStrayListItems(doc);
        doc.outputSettings()
                .syntax(Document.OutputSettings.Syntax.xml)
                .escapeMode(Entities.EscapeMode.xhtml)
                .charset("UTF-8")
                .prettyPrint(false);
        String xhtml = doc.html();
        // Legacy typography/entity fix.
        return xhtml.replace("Avaya Inc.", "Avaya LLC");
    }

    /**
     * Some source content fragments contain {@code <li>} elements with no enclosing {@code <ul>}/
     * {@code <ol>} (the legacy JTidy wrapped these). The docx4j XHTML importer NPEs on a list item
     * without list state, so wrap each stray {@code <li>} in its own {@code <ul>}.
     */
    private void wrapStrayListItems(Document doc) {
        for (Element li : doc.select("li")) {
            Element parent = li.parent();
            if (parent == null) {
                continue;
            }
            String parentTag = parent.tagName();
            if (parentTag.equals("ul") || parentTag.equals("ol")) {
                continue;
            }
            Element ul = new Element(Tag.valueOf("ul"), "");
            li.replaceWith(ul);
            ul.appendChild(li);
        }
    }
}
