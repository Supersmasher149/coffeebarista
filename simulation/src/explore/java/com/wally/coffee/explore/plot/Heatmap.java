package com.wally.coffee.explore.plot;

import java.util.ArrayList;
import java.util.List;

/**
 * A grid of coloured cells as one inline SVG with a colour key under it. Cells are described by their edges, so the
 * rows can be a few categories; each cell says what it holds on hover. Marks sit on top.
 */
public final class Heatmap {
    private record Key(String label, String color) {}

    private record Mark(double x, double y, String label) {}

    private final String xTitle;
    private final String yTitle;
    private final double[] xEdges;
    private final double[] yEdges;
    private final String[][] colors;
    private final String[][] tips;
    private final List<Key> keys = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private List<Frame.Tick> yTicks;
    private String aria;

    /** {@code xEdges} and {@code yEdges} are ascending cell boundaries: n edges make n-1 cells. */
    public Heatmap(String xTitle, String yTitle, double[] xEdges, double[] yEdges) {
        this.xTitle = xTitle;
        this.yTitle = yTitle;
        this.xEdges = xEdges;
        this.yEdges = yEdges;
        this.colors = new String[yEdges.length - 1][xEdges.length - 1];
        this.tips = new String[yEdges.length - 1][xEdges.length - 1];
        this.aria = yTitle + " against " + xTitle;
    }

    public int columns() {
        return this.xEdges.length - 1;
    }

    public int rows() {
        return this.yEdges.length - 1;
    }

    public double xCentre(int column) {
        return (this.xEdges[column] + this.xEdges[column + 1]) / 2;
    }

    public double yCentre(int row) {
        return (this.yEdges[row] + this.yEdges[row + 1]) / 2;
    }

    public Heatmap cell(int row, int column, String color, String tip) {
        this.colors[row][column] = color;
        this.tips[row][column] = tip;
        return this;
    }

    public Heatmap key(String label, String color) {
        this.keys.add(new Key(label, color));
        return this;
    }

    /** Labels for the y axis in place of numbers, such as one per row. */
    public Heatmap yTicks(List<Frame.Tick> ticks) {
        this.yTicks = ticks;
        return this;
    }

    public Heatmap mark(double x, double y, String label) {
        this.marks.add(new Mark(x, y, label));
        return this;
    }

    public String render() {
        Frame f = new Frame(this.xEdges[0], this.xEdges[this.xEdges.length - 1], this.yEdges[0], this.yEdges[this.yEdges.length - 1]);
        StringBuilder sb = new StringBuilder();
        sb.append("<svg class=\"plot\" viewBox=\"0 0 ").append((int) Frame.W).append(' ').append((int) Frame.H)
                .append("\" role=\"img\" aria-label=\"").append(Svg.esc(this.aria)).append("\">");
        for (int r = 0; r < rows(); r++) {
            for (int c = 0; c < columns(); c++) {
                if (this.colors[r][c] == null) throw new IllegalStateException("heat map cell " + r + "," + c + " was never set");
                double x = f.px(this.xEdges[c]);
                double y = f.py(this.yEdges[r + 1]);
                sb.append("<rect x=\"").append(Svg.n(x)).append("\" y=\"").append(Svg.n(y)).append("\" width=\"")
                        .append(Svg.n(f.px(this.xEdges[c + 1]) - x + 0.4)).append("\" height=\"")
                        .append(Svg.n(f.py(this.yEdges[r]) - y + 0.4)).append("\" fill=\"").append(this.colors[r][c])
                        .append("\"><title>").append(Svg.esc(this.tips[r][c])).append("</title></rect>");
            }
        }
        List<Frame.Tick> yt = this.yTicks != null ? this.yTicks : Frame.nice(f.y0, f.y1, 6);
        sb.append(f.axes(this.xTitle, this.yTitle, Frame.nice(f.x0, f.x1, 8), yt));
        for (Mark m : this.marks) {
            sb.append("<circle class=\"dot\" fill=\"#fff\" stroke=\"#111\" cx=\"").append(Svg.n(f.px(m.x))).append("\" cy=\"")
                    .append(Svg.n(f.py(m.y))).append("\" r=\"4\"><title>").append(Svg.esc(m.label)).append("</title></circle>");
        }
        sb.append("</svg><ul class=\"legend\">");
        for (Key key : this.keys) {
            sb.append("<li><i class=\"swatch box\" style=\"--c:").append(key.color).append("\"></i>").append(Svg.esc(key.label)).append("</li>");
        }
        if (!this.marks.isEmpty()) {
            sb.append("<li><i class=\"dotkey ring\"></i>").append(Svg.esc(this.markKey)).append("</li>");
        }
        return sb.append("</ul>").toString();
    }

    private String markKey = "mark";

    public Heatmap markKey(String text) {
        this.markKey = text;
        return this;
    }
}
