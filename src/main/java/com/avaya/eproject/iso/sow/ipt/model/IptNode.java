package com.avaya.eproject.iso.sow.ipt.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable-after-build node of the parsed IPT Q&A tree, replacing the legacy Japple
 * {@code DataModel} (single nested model) / {@code DataModelCollection} (repeated elements).
 *
 * <p>Element classification mirrors xmlimportcommon.rs:
 * <ul>
 *   <li><b>model tags</b> ({@code QAndAFile, Header, Pricing, SOWCost, LocationData, GlobalQuestions})
 *       → a single nested node.</li>
 *   <li><b>collection tags</b> ({@code Location, Category, SubCategory, SectionHeader, Question,
 *       matcode, LocationDetails, GQuestion}) → repeated child nodes.</li>
 *   <li>other elements → stored as {@code <tag>} with their text under {@code .data}.</li>
 * </ul>
 * Element attributes become string-valued keys on the node.
 */
public class IptNode {

    private final String name;
    private final Map<String, String> attributes = new LinkedHashMap<>();
    private final List<IptNode> children = new ArrayList<>();
    private IptNode parent;
    private String data;

    public IptNode(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    public IptNode parent() {
        return parent;
    }

    public Map<String, String> attributes() {
        return attributes;
    }

    public String attr(String key) {
        return attributes.get(key);
    }

    public void putAttr(String key, String value) {
        attributes.put(key, value);
    }

    /** Element text content (legacy {@code <tag>.data}). */
    public String data() {
        return data;
    }

    public void appendData(String text) {
        this.data = (this.data == null ? text : this.data + text);
    }

    public IptNode addChild(IptNode child) {
        child.parent = this;
        children.add(child);
        return child;
    }

    public List<IptNode> children() {
        return children;
    }

    /** All direct children with the given tag name (collection-tag access). */
    public List<IptNode> childrenNamed(String tag) {
        return children.stream().filter(c -> c.name.equals(tag)).toList();
    }

    /** First direct child with the given tag name (model-tag access). */
    public Optional<IptNode> child(String tag) {
        return children.stream().filter(c -> c.name.equals(tag)).findFirst();
    }

    /** Dotted-path lookup, e.g. {@code path("Header","GeneratedByName")} → that node's data. */
    public String dataAt(String... path) {
        IptNode cur = this;
        for (String step : path) {
            Optional<IptNode> next = cur.child(step);
            if (next.isEmpty()) {
                return null;
            }
            cur = next.get();
        }
        return cur.data;
    }

    @Override
    public String toString() {
        return "IptNode{" + name + ", attrs=" + attributes.size() + ", children=" + children.size() + "}";
    }
}
