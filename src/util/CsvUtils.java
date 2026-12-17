package util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/**
 * Small, dependency-free CSV helper used by the import/export utilities.
 *
 * <p>Supports quoted fields, embedded commas, embedded newlines and escaped
 * double quotes ("") exactly like RFC 4180. Also protects exports against
 * spreadsheet formula injection.</p>
 */
public final class CsvUtils {

    /** Maximum characters accepted for a single uploaded CSV file (2 MB). */
    public static final long MAX_CSV_FILE_SIZE_BYTES = 2L * 1024L * 1024L;

    private CsvUtils() {
    }

    /**
     * Parses all rows of a CSV character stream using try-with-resources at the
     * call site.
     */
    public static List<List<String>> readAll(Reader reader) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        BufferedReader br = reader instanceof BufferedReader
                ? (BufferedReader) reader
                : new BufferedReader(reader);

        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int ch;
        boolean anyChar = false;

        while ((ch = br.read()) != -1) {
            anyChar = true;
            char c = (char) ch;

            if (inQuotes) {
                if (c == '"') {
                    int next = br.read();
                    if (next == '"') {
                        field.append('"');
                    } else {
                        inQuotes = false;
                        if (next == -1) {
                            break;
                        }
                        if (next == ',') {
                            currentRow.add(field.toString());
                            field.setLength(0);
                        } else if (next == '\n') {
                            currentRow.add(field.toString());
                            field.setLength(0);
                            rows.add(currentRow);
                            currentRow = new ArrayList<>();
                        } else if (next == '\r') {
                            // swallow CR; LF handled on next iteration
                        } else {
                            field.append((char) next);
                        }
                    }
                } else {
                    field.append(c);
                }
            } else {
                if (c == '"' && field.length() == 0) {
                    inQuotes = true;
                } else if (c == ',') {
                    currentRow.add(field.toString());
                    field.setLength(0);
                } else if (c == '\n') {
                    currentRow.add(field.toString());
                    field.setLength(0);
                    rows.add(currentRow);
                    currentRow = new ArrayList<>();
                } else if (c == '\r') {
                    // ignore CR (CRLF line endings)
                } else {
                    field.append(c);
                }
            }
        }

        if (inQuotes) {
            throw new IOException("Malformed CSV: unterminated quoted field.");
        }

        if (anyChar && (field.length() > 0 || !currentRow.isEmpty())) {
            currentRow.add(field.toString());
            rows.add(currentRow);
        }

        // Strip a UTF-8 BOM that Excel sometimes writes on the first header cell
        if (!rows.isEmpty() && !rows.get(0).isEmpty()) {
            List<String> header = rows.get(0);
            String first = header.get(0);
            if (!first.isEmpty() && first.charAt(0) == '\uFEFF') {
                header.set(0, first.substring(1));
            }
        }
        return rows;
    }

    /**
     * Escapes one CSV value: quotes are doubled, fields containing commas,
     * quotes or newlines are wrapped in quotes, and values that would make a
     * spreadsheet evaluate a formula are prefixed with a single quote so Excel /
     * LibreOffice never executes them.
     *
     * <p>Phone numbers and signed numbers (for example {@code +91-9876543210} or
     * {@code -12.50}) are recognised as plain data and are NOT prefixed, so an
     * exported file can be re-imported without corrupting the value.</p>
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String safe = value;
        if (!safe.isEmpty() && isFormulaRisk(safe)) {
            safe = "'" + safe;
        }
        boolean needsQuotes = safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0
                || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
        String escaped = safe.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }

    /**
     * True when the value starts with a character that a spreadsheet treats as
     * the beginning of a formula and the remainder is not ordinary numeric data.
     */
    private static boolean isFormulaRisk(String value) {
        char first = value.charAt(0);
        if (first != '=' && first != '+' && first != '-' && first != '@'
                && first != '\t' && first != '\r') {
            return false;
        }
        // A leading sign followed only by digits/phone punctuation is data
        if (first == '+' || first == '-') {
            String tail = value.substring(1);
            if (tail.isEmpty()) {
                return true;
            }
            for (int i = 0; i < tail.length(); i++) {
                char c = tail.charAt(i);
                boolean numeric = Character.isDigit(c) || c == ' ' || c == '-'
                        || c == '(' || c == ')' || c == '.' || c == '/';
                if (!numeric) {
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    public static String toCsvLine(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(values.get(i)));
        }
        return sb.toString();
    }
}
