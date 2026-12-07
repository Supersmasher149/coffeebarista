package com.wally.coffee.explore.plot;

import java.util.Locale;

/** Tiny helpers for writing SVG and HTML by hand. */
public final class Svg {
    private Svg() {}

    public static String esc(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** A number for an attribute: one decimal is plenty for pixels. */
    public static String n(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("not a finite number in a chart: " + value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** A value for a label: trailing zeros trimmed, at most {@code decimals} places. */
    public static String label(double value, int decimals) {
        String text = String.format(Locale.ROOT, "%." + decimals + "f", value);
        if (text.contains(".")) {
            text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return text.equals("-0") ? "0" : text;
    }
}
