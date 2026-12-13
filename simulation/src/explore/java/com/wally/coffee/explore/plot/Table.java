package com.wally.coffee.explore.plot;

import java.util.List;

/** A plain HTML table. */
public final class Table {
    private Table() {}

    public static String render(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder("<div class=\"scroll\"><table><thead><tr>");
        for (String h : headers) {
            sb.append("<th>").append(Svg.esc(h)).append("</th>");
        }
        sb.append("</tr></thead><tbody>");
        for (List<String> row : rows) {
            sb.append("<tr>");
            for (String cell : row) {
                sb.append("<td>").append(Svg.esc(cell)).append("</td>");
            }
            sb.append("</tr>");
        }
        return sb.append("</tbody></table></div>").toString();
    }
}
