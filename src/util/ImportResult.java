package util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Type-safe result of a bulk CSV import.
 *
 * <p>The generic parameter T is the imported entity type, so callers work with
 * the real domain object (for example ImportResult&lt;Student&gt;) without casts.
 * Every rejected or skipped row keeps its physical CSV row number and the exact
 * reason.</p>
 *
 * @param <T> imported entity type
 */
public class ImportResult<T> {

    public enum ErrorType {
        REJECTED, SKIPPED
    }

    public static class ImportError {
        private final int rowNumber;
        private final ErrorType type;
        private final String reason;

        public ImportError(int rowNumber, ErrorType type, String reason) {
            this.rowNumber = rowNumber;
            this.type = type;
            this.reason = reason;
        }

        public int getRowNumber() {
            return rowNumber;
        }

        public ErrorType getType() {
            return type;
        }

        public String getReason() {
            return reason;
        }

        @Override
        public String toString() {
            return "Row " + rowNumber + " [" + type + "] " + reason;
        }
    }

    private final List<T> importedRecords = new ArrayList<>();
    private final List<ImportError> errors = new ArrayList<>();
    private int totalRows;

    public void countRow() {
        totalRows++;
    }

    public void addImported(T record) {
        if (record != null) {
            importedRecords.add(record);
        }
    }

    public void reject(int rowNumber, String reason) {
        errors.add(new ImportError(rowNumber, ErrorType.REJECTED, reason));
    }

    public void skip(int rowNumber, String reason) {
        errors.add(new ImportError(rowNumber, ErrorType.SKIPPED, reason));
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getImportedCount() {
        return importedRecords.size();
    }

    public int getRejectedCount() {
        return count(ErrorType.REJECTED);
    }

    public int getSkippedCount() {
        return count(ErrorType.SKIPPED);
    }

    private int count(ErrorType type) {
        int total = 0;
        for (ImportError error : errors) {
            if (error.getType() == type) {
                total++;
            }
        }
        return total;
    }

    public List<T> getImportedRecords() {
        return Collections.unmodifiableList(importedRecords);
    }

    public List<ImportError> getErrors() {
        return Collections.unmodifiableList(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    @Override
    public String toString() {
        return "ImportResult[total=" + totalRows + ", imported=" + getImportedCount()
                + ", rejected=" + getRejectedCount() + ", skipped=" + getSkippedCount() + "]";
    }
}
