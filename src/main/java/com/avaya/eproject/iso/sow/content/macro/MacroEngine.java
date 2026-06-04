package com.avaya.eproject.iso.sow.content.macro;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reimplements the legacy {@code replaceVariables(text)} macro/variable-replacement language from
 * documentbuildercommon.rs, running the <em>exact</em> stored JS expressions in a sandboxed GraalVM
 * Polyglot JS context (plan §3.3 recommendation — lowest pricing/layout-drift risk).
 *
 * <p>Supported forms (legacy §1c):
 * <ul>
 *   <li>{@code <@ expr @>} — evaluate a JS expression; on error emit a red error span (legacy {@code translateVars}).</li>
 *   <li>{@code {{preprocess COND}} … {{/preprocess}}} — include the block only if {@code COND} is truthy.</li>
 *   <li>{@code {{locationRepeater COND}} … {{/locationRepeater}}} — repeat per location, substituting
 *       {@code @#@} → "location &lt;name&gt;" and nested {@code <! expr !>}.</li>
 *   <li>{@code <! expr !>} — nested variable inside a repeater (and standalone).</li>
 * </ul>
 *
 * <p>The macro root object (an {@link OfferMacroRoot}) is placed in scope via a JS {@code with(root)}
 * wrapper so the legacy bare-function calls ({@code sumFields(...)}, {@code getFirst(...)}, …) resolve
 * unchanged. Host access is {@link HostAccess#EXPLICIT}: only methods annotated
 * {@link HostAccess.Export} on the facade are reachable; no {@code Java.type} / reflection.
 */
@Component
public class MacroEngine {

    private static final Logger log = LoggerFactory.getLogger(MacroEngine.class);

    private static final Pattern PREPROCESS =
            Pattern.compile("\\{\\{preprocess\\s+(.*?)\\}\\}(.*?)\\{\\{/preprocess\\}\\}", Pattern.DOTALL);
    private static final Pattern LOCATION_REPEATER =
            Pattern.compile("\\{\\{locationRepeater\\s*(.*?)\\}\\}(.*?)\\{\\{/locationRepeater\\}\\}", Pattern.DOTALL);
    private static final Pattern EXPR = Pattern.compile("<@(.*?)@>", Pattern.DOTALL);
    private static final Pattern NESTED = Pattern.compile("<!(.*?)!>", Pattern.DOTALL);

    /** Expand all macros in a content fragment against the supplied macro root. */
    public String expand(String text, OfferMacroRoot root) {
        if (text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        try (Context js = newContext()) {
            js.getBindings("js").putMember("root", root);
            // Expose the legacy global `data` object (so content's `data.get(key, default)` resolves).
            js.getBindings("js").putMember("data", root.getData());
            String afterBlocks = expandBlocks(text, js, root);
            return expandInline(afterBlocks, js);
        }
    }

    private String expandBlocks(String text, Context js, OfferMacroRoot root) {
        // {{preprocess COND}} … {{/preprocess}}
        Matcher pp = PREPROCESS.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (pp.find()) {
            String cond = pp.group(1).trim();
            String body = pp.group(2);
            String replacement = evalCondition(js, cond) ? body : "";
            pp.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        pp.appendTail(sb);

        // {{locationRepeater COND}} … {{/locationRepeater}}
        Matcher lr = LOCATION_REPEATER.matcher(sb.toString());
        StringBuilder out = new StringBuilder();
        while (lr.find()) {
            String body = lr.group(2);
            StringBuilder repeated = new StringBuilder();
            List<String> locations = root.getLocationNames();
            for (String loc : locations) {
                String chunk = body.replace("@#@", "location " + loc);
                repeated.append(expandInline(chunk, js));
            }
            lr.appendReplacement(out, Matcher.quoteReplacement(repeated.toString()));
        }
        lr.appendTail(out);
        return out.toString();
    }

    /** Expand {@code <@ expr @>} then nested {@code <! expr !>} forms. */
    private String expandInline(String text, Context js) {
        StringBuilder sb = new StringBuilder();
        Matcher m = EXPR.matcher(text);
        while (m.find()) {
            String value = evalToString(js, m.group(1).trim());
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        m.appendTail(sb);

        StringBuilder out = new StringBuilder();
        Matcher n = NESTED.matcher(sb.toString());
        while (n.find()) {
            String value = evalToString(js, n.group(1).trim());
            n.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        n.appendTail(out);
        return out.toString();
    }

    private String evalToString(Context js, String expr) {
        try {
            Value v = evaluate(js, expr);
            return v == null || v.isNull() ? "" : v.toString();
        } catch (RuntimeException e) {
            log.warn("Macro expression failed: {}", expr, e);
            // Legacy renders a red error span and logs.
            return "<span style=\"color:red\">[macro error: " + escape(expr) + "]</span>";
        }
    }

    /** Evaluate a {@code {{preprocess COND}}} condition; an error (e.g. an un-ported helper) → false. */
    private boolean evalCondition(Context js, String cond) {
        try {
            return isTruthy(evaluate(js, cond));
        } catch (RuntimeException e) {
            log.warn("Macro condition failed (treating as false): {}", cond, e);
            return false;
        }
    }

    private Value evaluate(Context js, String expr) {
        // with(root){ return (expr); } so legacy bare helper calls resolve against the facade.
        String wrapped = "(function(){ with(root){ return (" + expr + "); } })()";
        return js.eval("js", wrapped);
    }

    private boolean isTruthy(Value v) {
        if (v == null || v.isNull()) {
            return false;
        }
        if (v.isBoolean()) {
            return v.asBoolean();
        }
        if (v.isNumber()) {
            return v.asDouble() != 0;
        }
        if (v.isString()) {
            String s = v.asString();
            return !s.isEmpty() && !"false".equalsIgnoreCase(s) && !"0".equals(s);
        }
        return true;
    }

    private Context newContext() {
        return Context.newBuilder("js")
                .allowHostAccess(HostAccess.EXPLICIT)
                .allowHostClassLookup(name -> false)
                .build();
    }

    private static String escape(String s) {
        return s.replace("<", "&lt;").replace(">", "&gt;");
    }
}
