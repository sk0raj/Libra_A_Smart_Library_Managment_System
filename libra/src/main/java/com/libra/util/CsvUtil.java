package com.libra.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** Writes RFC-4180 style CSV files (quotes values that contain commas, quotes or line breaks). */
public final class CsvUtil {
    private CsvUtil() { }

    public static String escape(String value) {
        if (value == null) return "";
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n");
        String v = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + v + "\"" : v;
    }

    public static void write(Path file, List<String> header, List<List<String>> rows) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append(header.stream().map(CsvUtil::escape).collect(Collectors.joining(","))).append("\n");
        for (List<String> row : rows)
            sb.append(row.stream().map(CsvUtil::escape).collect(Collectors.joining(","))).append("\n");
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }
}
