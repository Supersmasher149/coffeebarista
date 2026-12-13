package com.wally.coffee.explore.plot;

import java.util.ArrayList;
import java.util.List;

/** The plotting area of one chart: maps data to pixels and draws the grid, axes and their labels. */
public final class Frame {
    public static final double W = 640;
    public static final double H = 340;
    public static final double LEFT = 64;
    public static final double RIGHT = 18;
    public static final double TOP = 16;
    public static final double BOTTOM = 52;

    public record Tick(double value, String label) {}

    public final double x0;
    public final double x1;
    public final double y0;
    public final double y1;

    public Frame(double x0, double x1, double y0, double y1) {
        if (!(x1 > x0) || !(y1 > y0)) {
            throw new IllegalArgumentException("empty chart range " + x0 + ".." + x1 + ", " + y0 + ".." + y1);
        }
        this.x0 = x0;
        this.x1 = x1;
        this.y0 = y0;
        this.y1 = y1;
    }

    public double px(double x) {
        return LEFT + (x - this.x0) / (this.x1 - this.x0) * (W - LEFT - RIGHT);
    }

    public double py(double y) {
        return H - BOTTOM - (y - this.y0) / (this.y1 - this.y0) * (H - TOP - BOTTOM);
    }

    /** Round-numbered ticks covering {@code lo} to {@code hi}, about {@code target} of them. */
    public static List<Tick> nice(double lo, double hi, int target) {
        double raw = (hi - lo) / target;
        double magnitude = Math.pow(10, Math.floor(Math.log10(raw)));
        double f = raw / magnitude;
        double step = (f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10) * magnitude;
        int decimals = Math.max(0, (int) Math.ceil(-Math.log10(step) - 1e-9));
        List<Tick> ticks = new ArrayList<>();
        for (double v = Math.ceil(lo / step - 1e-9) * step; v <= hi + step * 1e-6; v += step) {
            ticks.add(new Tick(v, Svg.label(v, decimals)));
        }
        return ticks;
    }

    /** Grid lines, axis lines, tick labels and axis titles. */
    public String axes(String xTitle, String yTitle, List<Tick> xTicks, List<Tick> yTicks) {
        StringBuilder sb = new StringBuilder();
        double left = LEFT;
        double right = W - RIGHT;
        double top = TOP;
        double bottom = H - BOTTOM;
        for (Tick t : yTicks) {
            double y = py(t.value());
            sb.append("<line class=\"grid\" x1=\"").append(Svg.n(left)).append("\" x2=\"").append(Svg.n(right))
                    .append("\" y1=\"").append(Svg.n(y)).append("\" y2=\"").append(Svg.n(y)).append("\"/>");
            sb.append("<text class=\"tick\" text-anchor=\"end\" x=\"").append(Svg.n(left - 6)).append("\" y=\"")
                    .append(Svg.n(y + 3.5)).append("\">").append(Svg.esc(t.label())).append("</text>");
        }
        for (Tick t : xTicks) {
            double x = px(t.value());
            sb.append("<line class=\"grid\" x1=\"").append(Svg.n(x)).append("\" x2=\"").append(Svg.n(x))
                    .append("\" y1=\"").append(Svg.n(top)).append("\" y2=\"").append(Svg.n(bottom)).append("\"/>");
            sb.append("<text class=\"tick\" text-anchor=\"middle\" x=\"").append(Svg.n(x)).append("\" y=\"")
                    .append(Svg.n(bottom + 16)).append("\">").append(Svg.esc(t.label())).append("</text>");
        }
        sb.append("<line class=\"axis\" x1=\"").append(Svg.n(left)).append("\" x2=\"").append(Svg.n(right))
                .append("\" y1=\"").append(Svg.n(bottom)).append("\" y2=\"").append(Svg.n(bottom)).append("\"/>");
        sb.append("<line class=\"axis\" x1=\"").append(Svg.n(left)).append("\" x2=\"").append(Svg.n(left))
                .append("\" y1=\"").append(Svg.n(top)).append("\" y2=\"").append(Svg.n(bottom)).append("\"/>");
        sb.append("<text class=\"title\" text-anchor=\"middle\" x=\"").append(Svg.n((left + right) / 2)).append("\" y=\"")
                .append(Svg.n(H - 10)).append("\">").append(Svg.esc(xTitle)).append("</text>");
        sb.append("<text class=\"title\" text-anchor=\"middle\" transform=\"rotate(-90 14 ").append(Svg.n((top + bottom) / 2))
                .append(")\" x=\"14\" y=\"").append(Svg.n((top + bottom) / 2)).append("\">").append(Svg.esc(yTitle)).append("</text>");
        return sb.toString();
    }
}
