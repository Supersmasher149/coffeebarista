package com.wally.coffee.explore.plot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A line chart as one inline SVG with a legend under it. Bands, reference lines and marks sit on top of the data; each
 * data point (every few, for long series) shows its value on hover. A NaN in a series breaks the line there.
 */
public final class LineChart {
    private static final AtomicInteger IDS = new AtomicInteger();

    public enum Symbol { DOT, CROSS }

    private record Series(String name, String color, boolean dashed, double[] xs, double[] ys) {}

    private record Band(boolean horizontal, double from, double to, String color, String label) {}

    private record Ref(boolean horizontal, double at, String color, String label) {}

    private record Mark(double x, double y, Symbol symbol, String color, String label) {}

    private final String xTitle;
    private final String yTitle;
    private final List<Series> series = new ArrayList<>();
    private final List<Band> bands = new ArrayList<>();
    private final List<Ref> refs = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private double xMin = Double.NaN;
    private double xMax = Double.NaN;
    private double yMin = Double.NaN;
    private double yMax = Double.NaN;
    private String aria = "chart";

    public LineChart(String xTitle, String yTitle) {
        this.xTitle = xTitle;
        this.yTitle = yTitle;
        this.aria = yTitle + " against " + xTitle;
    }

    public LineChart xRange(double min, double max) {
        this.xMin = min;
        this.xMax = max;
        return this;
    }

    public LineChart yRange(double min, double max) {
        this.yMin = min;
        this.yMax = max;
        return this;
    }

    public LineChart series(String name, String color, boolean dashed, double[] xs, double[] ys) {
        if (xs.length != ys.length) throw new IllegalArgumentException("x and y differ in length for " + name);
        this.series.add(new Series(name, color, dashed, xs, ys));
        return this;
    }

    public LineChart bandX(double from, double to, String color, String label) {
        this.bands.add(new Band(false, from, to, color, label));
        return this;
    }

    public LineChart bandY(double from, double to, String color, String label) {
        this.bands.add(new Band(true, from, to, color, label));
        return this;
    }

    public LineChart lineX(double at, String color, String label) {
        this.refs.add(new Ref(false, at, color, label));
        return this;
    }

    public LineChart lineY(double at, String color, String label) {
        this.refs.add(new Ref(true, at, color, label));
        return this;
    }

    public LineChart mark(double x, double y, Symbol symbol, String color, String label) {
        this.marks.add(new Mark(x, y, symbol, color, label));
        return this;
    }

    public String render() {
        double[] range = ranges();
        Frame f = new Frame(range[0], range[1], range[2], range[3]);
        int id = IDS.incrementAndGet();
        StringBuilder sb = new StringBuilder();
        sb.append("<svg class=\"plot\" viewBox=\"0 0 ").append((int) Frame.W).append(' ').append((int) Frame.H)
                .append("\" role=\"img\" aria-label=\"").append(Svg.esc(this.aria)).append("\">");
        sb.append("<clipPath id=\"clip").append(id).append("\"><rect x=\"").append(Svg.n(Frame.LEFT)).append("\" y=\"")
                .append(Svg.n(Frame.TOP)).append("\" width=\"").append(Svg.n(Frame.W - Frame.LEFT - Frame.RIGHT))
                .append("\" height=\"").append(Svg.n(Frame.H - Frame.TOP - Frame.BOTTOM)).append("\"/></clipPath>");
        sb.append("<g clip-path=\"url(#clip").append(id).append(")\">");
        for (Band band : this.bands) {
            drawBand(sb, f, band);
        }
        sb.append("</g>");
        sb.append(f.axes(this.xTitle, this.yTitle, Frame.nice(f.x0, f.x1, 8), Frame.nice(f.y0, f.y1, 6)));
        sb.append("<g clip-path=\"url(#clip").append(id).append(")\">");
        for (Ref ref : this.refs) {
            drawRef(sb, f, ref);
        }
        for (Series s : this.series) {
            drawSeries(sb, f, s);
        }
        sb.append("</g>");
        for (Band band : this.bands) {
            drawBandLabel(sb, f, band);
        }
        for (Ref ref : this.refs) {
            drawRefLabel(sb, f, ref);
        }
        for (Mark mark : this.marks) {
            drawMark(sb, f, mark);
        }
        sb.append("</svg>");
        sb.append(legend());
        return sb.toString();
    }

    private double[] ranges() {
        double xlo = Double.POSITIVE_INFINITY, xhi = Double.NEGATIVE_INFINITY, ylo = Double.POSITIVE_INFINITY, yhi = Double.NEGATIVE_INFINITY;
        for (Series s : this.series) {
            for (int i = 0; i < s.xs.length; i++) {
                if (Double.isNaN(s.ys[i])) continue;
                xlo = Math.min(xlo, s.xs[i]);
                xhi = Math.max(xhi, s.xs[i]);
                ylo = Math.min(ylo, s.ys[i]);
                yhi = Math.max(yhi, s.ys[i]);
            }
        }
        if (xlo > xhi) throw new IllegalStateException("chart has no data: " + this.aria);
        double pad = (yhi - ylo) * 0.05;
        if (pad == 0) pad = 1;
        return new double[] {
                Double.isNaN(this.xMin) ? xlo : this.xMin, Double.isNaN(this.xMax) ? xhi : this.xMax,
                Double.isNaN(this.yMin) ? ylo - pad : this.yMin, Double.isNaN(this.yMax) ? yhi + pad : this.yMax };
    }

    private static void drawBand(StringBuilder sb, Frame f, Band band) {
        double a = band.horizontal ? f.py(band.to) : f.px(band.from);
        double b = band.horizontal ? f.py(band.from) : f.px(band.to);
        if (band.horizontal) {
            sb.append("<rect x=\"").append(Svg.n(Frame.LEFT)).append("\" y=\"").append(Svg.n(a)).append("\" width=\"")
                    .append(Svg.n(Frame.W - Frame.LEFT - Frame.RIGHT)).append("\" height=\"").append(Svg.n(b - a));
        } else {
            sb.append("<rect x=\"").append(Svg.n(a)).append("\" y=\"").append(Svg.n(Frame.TOP)).append("\" width=\"")
                    .append(Svg.n(b - a)).append("\" height=\"").append(Svg.n(Frame.H - Frame.TOP - Frame.BOTTOM));
        }
        sb.append("\" fill=\"").append(band.color).append("\" fill-opacity=\"0.22\"><title>").append(Svg.esc(band.label))
                .append("</title></rect>");
    }

    private static void drawBandLabel(StringBuilder sb, Frame f, Band band) {
        if (band.label.isEmpty()) return;
        if (band.horizontal) {
            double y = Math.max(Frame.TOP + 10, f.py(band.to) - 3);
            sb.append("<text class=\"note\" text-anchor=\"end\" x=\"").append(Svg.n(Frame.W - Frame.RIGHT - 4)).append("\" y=\"")
                    .append(Svg.n(y)).append("\">").append(Svg.esc(band.label)).append("</text>");
        } else {
            double cx = (Math.max(f.px(band.from), Frame.LEFT) + Math.min(f.px(band.to), Frame.W - Frame.RIGHT)) / 2 + 3.5;
            double base = Frame.H - Frame.BOTTOM - 5;
            sb.append("<text class=\"note\" transform=\"rotate(-90 ").append(Svg.n(cx)).append(' ').append(Svg.n(base))
                    .append(")\" x=\"").append(Svg.n(cx)).append("\" y=\"").append(Svg.n(base)).append("\">")
                    .append(Svg.esc(band.label)).append("</text>");
        }
    }

    private static void drawRef(StringBuilder sb, Frame f, Ref ref) {
        double p = ref.horizontal ? f.py(ref.at) : f.px(ref.at);
        if (ref.horizontal) {
            sb.append("<line class=\"ref\" stroke=\"").append(ref.color).append("\" x1=\"").append(Svg.n(Frame.LEFT)).append("\" x2=\"")
                    .append(Svg.n(Frame.W - Frame.RIGHT)).append("\" y1=\"").append(Svg.n(p)).append("\" y2=\"").append(Svg.n(p));
        } else {
            sb.append("<line class=\"ref\" stroke=\"").append(ref.color).append("\" x1=\"").append(Svg.n(p)).append("\" x2=\"")
                    .append(Svg.n(p)).append("\" y1=\"").append(Svg.n(Frame.TOP)).append("\" y2=\"").append(Svg.n(Frame.H - Frame.BOTTOM));
        }
        sb.append("\"><title>").append(Svg.esc(ref.label)).append("</title></line>");
    }

    private static void drawRefLabel(StringBuilder sb, Frame f, Ref ref) {
        if (ref.label.isEmpty()) return;
        if (ref.horizontal) {
            sb.append("<text class=\"note\" fill=\"").append(ref.color).append("\" x=\"").append(Svg.n(Frame.LEFT + 5)).append("\" y=\"")
                    .append(Svg.n(f.py(ref.at) - 3)).append("\">").append(Svg.esc(ref.label)).append("</text>");
        } else {
            double x = f.px(ref.at);
            sb.append("<text class=\"note\" fill=\"").append(ref.color).append("\" x=\"").append(Svg.n(x + 4)).append("\" y=\"")
                    .append(Svg.n(Frame.TOP + 10)).append("\">").append(Svg.esc(ref.label)).append("</text>");
        }
    }

    private static void drawSeries(StringBuilder sb, Frame f, Series s) {
        StringBuilder path = new StringBuilder();
        boolean pen = false;
        for (int i = 0; i < s.xs.length; i++) {
            if (Double.isNaN(s.ys[i])) {
                pen = false;
                continue;
            }
            path.append(pen ? 'L' : 'M').append(Svg.n(f.px(s.xs[i]))).append(' ').append(Svg.n(f.py(s.ys[i])));
            pen = true;
        }
        sb.append("<path class=\"series").append(s.dashed ? " dashed" : "").append("\" stroke=\"").append(s.color).append("\" d=\"")
                .append(path).append("\"/>");
        int every = Math.max(1, s.xs.length / 24);
        for (int i = 0; i < s.xs.length; i += every) {
            if (Double.isNaN(s.ys[i])) continue;
            sb.append("<circle class=\"hit\" cx=\"").append(Svg.n(f.px(s.xs[i]))).append("\" cy=\"").append(Svg.n(f.py(s.ys[i])))
                    .append("\" r=\"4\"><title>").append(Svg.esc(s.name)).append(": ").append(Svg.label(s.xs[i], 2)).append(", ")
                    .append(Svg.label(s.ys[i], 2)).append("</title></circle>");
        }
    }

    private static void drawMark(StringBuilder sb, Frame f, Mark m) {
        double x = f.px(m.x);
        double y = f.py(m.y);
        if (m.symbol == Symbol.CROSS) {
            sb.append("<path class=\"mark\" stroke=\"").append(m.color).append("\" d=\"M").append(Svg.n(x - 5)).append(' ')
                    .append(Svg.n(y - 5)).append('L').append(Svg.n(x + 5)).append(' ').append(Svg.n(y + 5)).append('M')
                    .append(Svg.n(x - 5)).append(' ').append(Svg.n(y + 5)).append('L').append(Svg.n(x + 5)).append(' ')
                    .append(Svg.n(y - 5)).append("\"><title>").append(Svg.esc(m.label)).append("</title></path>");
        } else {
            sb.append("<circle class=\"dot\" fill=\"").append(m.color).append("\" cx=\"").append(Svg.n(x)).append("\" cy=\"")
                    .append(Svg.n(y)).append("\" r=\"5\"><title>").append(Svg.esc(m.label)).append("</title></circle>");
        }
    }

    private String legend() {
        StringBuilder sb = new StringBuilder("<ul class=\"legend\">");
        for (Series s : this.series) {
            sb.append("<li><i class=\"swatch").append(s.dashed ? " dashed" : "").append("\" style=\"--c:").append(s.color)
                    .append("\"></i>").append(Svg.esc(s.name)).append("</li>");
        }
        for (Mark m : this.marks) {
            // One legend entry per kind of mark, taken from the label up to its first colon
            String kind = m.label.contains(":") ? m.label.substring(0, m.label.indexOf(':')) : m.label;
            String entry = "<li><i class=\"" + (m.symbol == Symbol.CROSS ? "cross" : "dotkey") + "\" style=\"--c:" + m.color + "\"></i>"
                    + Svg.esc(kind) + "</li>";
            if (sb.indexOf(entry) < 0) sb.append(entry);
        }
        return sb.append("</ul>").toString();
    }
}
