package com.avaya.eproject.iso.sow.content.selection;

import java.util.Map;
import java.util.StringTokenizer;
import java.util.function.BiPredicate;

/**
 * 1:1 port of the legacy {@code project.configurator.engine.Operators} — the comparator set used by
 * content-selection criteria ({@code content_criteria.comparator}). Each operator tests an interview
 * value against the criterion's {@code value_to_compare}.
 */
public final class Operators {

    /** A comparator: {@code test(interviewValue, valueToCompare)}. */
    public interface Operator extends BiPredicate<Object, String> {
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static int asInt(Object v) {
        if (v == null) {
            return 0;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(v.toString().trim());
        } catch (NumberFormatException nfe) {
            return 0;
        }
    }

    public static final Operator EQUALS = (v, cv) -> str(v).equals(cv);
    public static final Operator NOT_EQUALS = (v, cv) -> !EQUALS.test(v, cv);
    public static final Operator GREATER_THAN = (v, cv) -> asInt(v) > asInt(cv);
    public static final Operator LESS_THAN_OR_EQUAL_TO = (v, cv) -> !GREATER_THAN.test(v, cv);
    public static final Operator REGEX = (v, cv) -> str(v).matches(cv);
    public static final Operator NOT_REGEX = (v, cv) -> !REGEX.test(v, cv);

    /** {@code inlist}: first char of {@code valueToCompare} is the delimiter, e.g. {@code |New|Migration}. */
    public static final Operator INLIST = (v, cv) -> {
        String s = str(v);
        String delim = String.valueOf(cv.charAt(0));
        StringTokenizer t = new StringTokenizer(cv.substring(1), delim);
        while (t.hasMoreTokens()) {
            if (t.nextToken().equals(s)) {
                return true;
            }
        }
        return false;
    };
    public static final Operator NOT_INLIST = (v, cv) -> !INLIST.test(v, cv);

    public static final Map<String, Operator> OPERATORS = Map.of(
            "=", EQUALS,
            "!=", NOT_EQUALS,
            ">", GREATER_THAN,
            "<=", LESS_THAN_OR_EQUAL_TO,
            "regex", REGEX,
            "!regex", NOT_REGEX,
            "inlist", INLIST,
            "!inlist", NOT_INLIST);

    private Operators() {
    }
}
