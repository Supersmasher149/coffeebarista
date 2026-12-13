package com.wally.coffee.explore;

import java.util.List;

import com.wally.coffee.explore.plot.Svg;

/** Puts the charts on one self-contained HTML page: inline CSS and SVG, no scripts and nothing fetched. */
public final class Page {
    private static final String CSS = """
            :root { color-scheme: light; --ink: #1f2328; --soft: #57606a; --line: #d0d7de; --bg: #fff; --card: #f6f8fa; }
            * { box-sizing: border-box; }
            body { margin: 0; font: 15px/1.5 system-ui, sans-serif; color: var(--ink); background: var(--bg); }
            header, main { max-width: 980px; margin: 0 auto; padding: 0 16px; }
            h1 { margin: 24px 0 4px; font-size: 26px; }
            h2 { margin: 40px 0 8px; font-size: 21px; border-bottom: 1px solid var(--line); padding-bottom: 4px; }
            h3 { margin: 24px 0 2px; font-size: 17px; }
            nav { display: flex; flex-wrap: wrap; gap: 6px 14px; margin: 12px 0; }
            nav a { color: #0969da; text-decoration: none; }
            p { margin: 4px 0 8px; }
            .caption { color: var(--soft); max-width: 70ch; }
            .lede { color: var(--soft); }
            section.chart { margin-bottom: 8px; }
            .panels { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 8px 16px; }
            .panel h4 { margin: 8px 0 0; font-size: 14px; }
            svg.plot { width: 100%; height: auto; display: block; background: var(--card); border: 1px solid var(--line); border-radius: 6px; }
            svg .grid { stroke: var(--line); stroke-width: 1; }
            svg .axis { stroke: var(--soft); stroke-width: 1.2; }
            svg .tick { font-size: 11px; fill: var(--soft); }
            svg .title { font-size: 12px; fill: var(--ink); }
            svg .note { font-size: 10.5px; fill: var(--soft); }
            svg .series { fill: none; stroke-width: 2.4; stroke-linejoin: round; }
            svg .series.dashed { stroke-dasharray: 7 4; }
            svg .ref { stroke-width: 1.3; stroke-dasharray: 2 3; }
            svg .mark { fill: none; stroke-width: 2.6; }
            svg .dot { stroke: #fff; stroke-width: 1.5; }
            svg .hit { fill: transparent; }
            svg .hit:hover { fill: rgba(0,0,0,.25); }
            ul.legend { display: flex; flex-wrap: wrap; gap: 2px 16px; list-style: none; margin: 6px 0 0; padding: 0; font-size: 13px; }
            ul.legend li { display: flex; align-items: center; gap: 6px; }
            .swatch { display: inline-block; width: 22px; height: 0; border-top: 3px solid var(--c); }
            .swatch.dashed { border-top-style: dashed; }
            .swatch.box { width: 14px; height: 14px; border: 0; background: var(--c); border-radius: 2px; }
            .dotkey { display: inline-block; width: 10px; height: 10px; border-radius: 50%; background: var(--c); }
            .dotkey.ring { background: #fff; border: 1.5px solid #111; }
            .cross { display: inline-block; width: 10px; text-align: center; color: var(--c); font-style: normal; font-weight: bold; }
            .cross::before { content: "\\2715"; }
            .scroll { overflow-x: auto; }
            table { border-collapse: collapse; font-size: 13px; margin-top: 8px; }
            th, td { border: 1px solid var(--line); padding: 3px 9px; text-align: right; white-space: nowrap; }
            th:first-child, td:first-child { text-align: left; }
            th { background: var(--card); }
            footer { max-width: 980px; margin: 40px auto; padding: 0 16px; color: var(--soft); font-size: 13px; }
            """;

    private Page() {}

    public static String render(List<Chart> charts) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>CoffeeBarista balance explorer</title><style>").append(CSS).append("</style></head><body>");
        sb.append("<header><h1>CoffeeBarista balance explorer</h1>")
                .append("<p class=\"lede\">Every chart here runs the simulation's own rules, so the page always shows the balance as it is now. ")
                .append("Hover a point or a cell for its value.</p><nav>");
        for (Stage stage : Stage.values()) {
            if (charts.stream().anyMatch(c -> c.stage() == stage)) {
                sb.append("<a href=\"#").append(stage.name().toLowerCase()).append("\">").append(Svg.esc(stage.title())).append("</a>");
            }
        }
        sb.append("</nav></header><main>");
        for (Stage stage : Stage.values()) {
            List<Chart> inStage = charts.stream().filter(c -> c.stage() == stage).toList();
            if (inStage.isEmpty()) continue;
            sb.append("<h2 id=\"").append(stage.name().toLowerCase()).append("\">").append(Svg.esc(stage.title())).append("</h2>");
            for (Chart chart : inStage) {
                sb.append("<section class=\"chart\" id=\"").append(chart.id()).append("\"><h3>").append(Svg.esc(chart.title()))
                        .append("</h3><p class=\"caption\">").append(Svg.esc(chart.caption())).append("</p>")
                        .append(chart.render()).append("</section>");
            }
        }
        sb.append("</main><footer>Generated by <code>./gradlew :simulation:explore</code> from simulation/src/explore. ")
                .append("Not part of the mod jar.</footer></body></html>\n");
        return sb.toString();
    }
}
