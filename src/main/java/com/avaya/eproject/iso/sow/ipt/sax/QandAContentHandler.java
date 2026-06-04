package com.avaya.eproject.iso.sow.ipt.sax;

import com.avaya.eproject.iso.sow.ipt.model.IptNode;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * SAX handler porting the legacy Rhino {@code QandAHandler} (xmlimportcommon.rs §a).
 *
 * <p>Builds an {@link IptNode} tree from the IPT Q&A XML. Every element becomes a node; attributes
 * become string keys; character data accumulates onto {@code node.data}. The legacy model-tag vs
 * collection-tag distinction is preserved structurally — both simply become parent/child nodes here
 * (model tags appear once, collection tags repeat), and consumers use {@code child()} vs
 * {@code childrenNamed()} accordingly.
 */
public class QandAContentHandler extends DefaultHandler {

    private final Deque<IptNode> stack = new ArrayDeque<>();
    private IptNode root;

    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributes) {
        IptNode node = new IptNode(qName);
        for (int i = 0; i < attributes.getLength(); i++) {
            node.putAttr(attributes.getQName(i), attributes.getValue(i));
        }
        if (stack.isEmpty()) {
            root = node;
        } else {
            stack.peek().addChild(node);
        }
        stack.push(node);
    }

    @Override
    public void characters(char[] ch, int start, int length) {
        IptNode current = stack.peek();
        if (current != null) {
            String text = new String(ch, start, length);
            if (!text.isBlank()) {
                current.appendData(text);
            }
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
        stack.pop();
    }

    /** The {@code QAndAFile} root produced by the parse (legacy {@code decode}). */
    public IptNode root() {
        return root;
    }
}
