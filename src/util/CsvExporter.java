package util;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * Reusable generic CSV exporter built on BufferedWriter/FileWriter.
 *
 * <p>Any list of records plus a column mapping (Function&lt;T, String&gt; per
 * column) can be exported. This keeps one escaping implementation for every
 * report type: student records, academic performance, department analytics,
 * attendance, at-risk students, quiz performance and placement applications.</p>
 *
 * @param <T> record type being exported
 */
public class CsvExporter<T> {

    /** One export column: header label + value extractor. */
    public static class Column<T> {
        private final String header;
        private final Function<T, String> extractor;

        public Column(String header, Function<T, String> extractor) {
            this.header = header;
            this.extractor = extractor;
        }

        public String getHeader() {
            return header;
        }

        public String valueOf(T record) {
            return extractor.apply(record);
        }
    }

    private final List<Column<T>> columns = new ArrayList<>();

    public static <T> Column<T> column(String header, Function<T, String> extractor) {
        return new Column<>(header, extractor);
    }

    public CsvExporter<T> addColumn(String header, Function<T, String> extractor) {
        columns.add(column(header, extractor));
        return this;
    }

    /** Writes header + one line per record, returns the number of data rows written. */
    public int export(List<? extends T> records, String filePath) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            return write(records, writer);
        }
    }

    /** Writes CSV content to any character sink (also used by the HTTP API). */
    public int write(List<? extends T> records, BufferedWriter writer) throws IOException {
        List<String> headers = new ArrayList<>();
        for (Column<T> column : columns) {
            headers.add(column.getHeader());
        }
        writer.write(CsvUtils.toCsvLine(headers));
        writer.newLine();

        int written = 0;
        if (records != null) {
            for (T record : records) {
                List<String> values = new ArrayList<>(columns.size());
                for (Column<T> column : columns) {
                    values.add(column.valueOf(record));
                }
                writer.write(CsvUtils.toCsvLine(values));
                writer.newLine();
                written++;
            }
        }
        writer.flush();
        return written;
    }

    /** Convenience factory for an ad-hoc header list (used by template downloads). */
    public static String headerLine(String... headers) {
        return CsvUtils.toCsvLine(Arrays.asList(headers));
    }
}
