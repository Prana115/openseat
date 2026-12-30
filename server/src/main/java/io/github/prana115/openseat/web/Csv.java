package io.github.prana115.openseat.web;

import java.util.Arrays;
import java.util.stream.Collectors;

final class Csv {
    private Csv() {}

    static String row(Object... cells) {
        return Arrays.stream(cells).map(Csv::cell).collect(Collectors.joining(",", "", "\n"));
    }

    /**
     * Attendees type their own names, and Excel runs a cell that starts with = + - or @ as a
     * formula. A leading apostrophe makes it plain text.
     */
    private static String cell(Object value) {
        if (value == null) return "";
        var text = value.toString();
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
