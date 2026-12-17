package service;

import exception.DuplicateRecordException;
import exception.InvalidDataException;
import model.Student;
import model.Student.StudentStatus;
import util.CsvUtils;
import util.ImportResult;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Milestone 7 - CSV bulk student import.
 *
 * <p>Reads through BufferedReader/FileReader (character streams) with
 * try-with-resources, validates headers and each field, then imports valid rows
 * one by one through StudentService so existing validation, duplicate checks and
 * JDBC constraints are never bypassed.</p>
 */
public class StudentImportService {

    /** Required CSV header, in template order. */
    public static final List<String> REQUIRED_HEADERS = Arrays.asList(
            "roll_number", "first_name", "last_name", "email", "phone",
            "department", "semester", "cgpa", "enrollment_year", "status");

    /** Hard cap for a single uploaded CSV file (2 MB). */
    public static final long MAX_IMPORT_FILE_BYTES = CsvUtils.MAX_CSV_FILE_SIZE_BYTES;

    private final StudentService studentService;

    public StudentImportService() {
        this.studentService = new StudentService();
    }

    public StudentImportService(StudentService studentService) {
        this.studentService = studentService != null ? studentService : new StudentService();
    }

    /** Downloadable template containing the real Student columns plus sample rows. */
    public static String buildTemplateCsv() {
        return String.join(",", REQUIRED_HEADERS) + "\r\n"
                + "CS2026101,Tanvi,Patel,tanvi.patel@student.edu,+91-9000000101,Computer Science,4,8.40,2026,ACTIVE\r\n"
                + "IT2026102,Aditya,Rao,aditya.rao@student.edu,+91-9000000102,Information Technology,4,7.60,2026,ACTIVE\r\n";
    }

    /** Imports a CSV file from disk using FileReader + BufferedReader. */
    public ImportResult<Student> importStudentsFromFile(File file) throws IOException {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new IOException("CSV file does not exist or is not a regular file.");
        }
        if (file.length() == 0L) {
            throw new IOException("CSV file is empty.");
        }
        if (file.length() > MAX_IMPORT_FILE_BYTES) {
            throw new IOException("CSV file is too large. Maximum allowed size is "
                    + (MAX_IMPORT_FILE_BYTES / 1024) + " KB.");
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            return importStudents(reader);
        }
    }

    /**
     * Streams an HTTP upload into a size-capped temporary file, imports it, and
     * always deletes the temporary file.
     */
    public ImportResult<Student> importStudentsFromStream(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            throw new IOException("No upload stream was provided.");
        }
        Path tempFile = Files.createTempFile("edutrack-import-", ".csv");
        try {
            byte[] buffer = new byte[8192];
            long total = 0L;
            try (java.io.OutputStream out = Files.newOutputStream(tempFile)) {
                int read;
                while ((read = inputStream.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_IMPORT_FILE_BYTES) {
                        throw new IOException("CSV file is too large. Maximum allowed size is "
                                + (MAX_IMPORT_FILE_BYTES / 1024) + " KB.");
                    }
                    out.write(buffer, 0, read);
                }
            }
            if (total == 0L) {
                throw new IOException("Uploaded CSV file is empty.");
            }
            try (BufferedReader reader = Files.newBufferedReader(tempFile, StandardCharsets.UTF_8)) {
                return importStudents(reader);
            }
        } finally {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {
                // best-effort cleanup of the temporary upload file
            }
        }
    }

    /**
     * Imports CSV text from any Reader. Valid rows are persisted even when other
     * rows fail; duplicates are skipped and malformed rows are rejected with the
     * exact physical row number.
     */
    public ImportResult<Student> importStudents(Reader reader) throws IOException {
        try {
            return doImport(reader);
        } catch (InvalidDataException | SQLException e) {
            throw new IOException("Could not load existing students before import: " + e.getMessage(), e);
        }
    }

    private ImportResult<Student> doImport(Reader reader)
            throws IOException, InvalidDataException, SQLException {
        List<List<String>> rows = CsvUtils.readAll(reader);
        if (rows.isEmpty()) {
            throw new IOException("CSV file has no header row.");
        }

        Map<String, Integer> columnIndex = validateHeader(rows.get(0));
        ImportResult<Student> result = new ImportResult<>();

        // Load existing keys once instead of querying per row
        List<Student> existingStudents = studentService.getAllStudents();
        Set<String> existingRolls = existingStudents.stream()
                .map(student -> student.getRollNumber().toUpperCase(Locale.ROOT))
                .collect(Collectors.toCollection(HashSet::new));
        Set<String> existingEmails = existingStudents.stream()
                .map(student -> student.getEmail().toLowerCase(Locale.ROOT))
                .collect(Collectors.toCollection(HashSet::new));

        int requiredColumns = StudentImportService.REQUIRED_HEADERS.stream()
                .mapToInt(header -> columnIndex.get(header))
                .max().orElse(-1) + 1;

        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            int rowNumber = i + 1; // header is row 1
            if (isBlankRow(row)) {
                continue;
            }
            result.countRow();

            if (row.size() < requiredColumns) {
                result.reject(rowNumber, "Expected " + requiredColumns + " columns but found "
                        + row.size() + " (missing required values).");
                continue;
            }

            String roll = cell(row, columnIndex, "roll_number");
            String email = cell(row, columnIndex, "email");

            if (roll.isEmpty()) {
                result.reject(rowNumber, "roll_number is required.");
                continue;
            }
            if (email.isEmpty()) {
                result.reject(rowNumber, "email is required.");
                continue;
            }
            if (existingRolls.contains(roll.toUpperCase(Locale.ROOT))) {
                result.skip(rowNumber, "Duplicate roll number '" + roll + "' already exists; existing record kept.");
                continue;
            }
            if (existingEmails.contains(email.toLowerCase(Locale.ROOT))) {
                result.skip(rowNumber, "Duplicate email '" + email + "' already exists; existing record kept.");
                continue;
            }

            Integer semester = parseInt(cell(row, columnIndex, "semester"), "semester", rowNumber, result);
            Double cgpa = parseDouble(cell(row, columnIndex, "cgpa"), "cgpa", rowNumber, result);
            Integer enrollmentYear = parseInt(cell(row, columnIndex, "enrollment_year"),
                    "enrollment_year", rowNumber, result);
            if (semester == null || cgpa == null || enrollmentYear == null) {
                continue; // rejection reason already recorded
            }

            Student student;
            try {
                student = new Student(
                        roll,
                        cell(row, columnIndex, "first_name"),
                        cell(row, columnIndex, "last_name"),
                        email,
                        cell(row, columnIndex, "phone"),
                        cell(row, columnIndex, "department"),
                        semester,
                        cgpa,
                        enrollmentYear,
                        StudentStatus.fromString(cell(row, columnIndex, "status")));
            } catch (InvalidDataException e) {
                result.reject(rowNumber, e.getMessage());
                continue;
            }

            try {
                Student created = studentService.registerStudent(student);
                existingRolls.add(created.getRollNumber().toUpperCase(Locale.ROOT));
                existingEmails.add(created.getEmail().toLowerCase(Locale.ROOT));
                result.addImported(created);
            } catch (DuplicateRecordException e) {
                result.skip(rowNumber, e.getMessage());
            } catch (InvalidDataException | SQLException e) {
                result.reject(rowNumber, "Database validation failed: " + e.getMessage());
            }
        }
        return result;
    }

    /** Validates all required column headers exist. */
    private Map<String, Integer> validateHeader(List<String> header) throws IOException {
        Map<String, Integer> indexes = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            indexes.put(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        Set<String> missing = new LinkedHashSet<>();
        for (String required : REQUIRED_HEADERS) {
            if (!indexes.containsKey(required)) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            throw new IOException("Invalid CSV header. Missing required column(s): "
                    + String.join(", ", missing)
                    + ". Expected header: " + String.join(",", REQUIRED_HEADERS));
        }
        return indexes;
    }

    private static String cell(List<String> row, Map<String, Integer> indexes, String header) {
        Integer index = indexes.get(header);
        if (index == null || index >= row.size()) {
            return "";
        }
        String value = row.get(index);
        return value == null ? "" : value.trim();
    }

    private static boolean isBlankRow(List<String> row) {
        return row == null || row.isEmpty()
                || row.stream().allMatch(value -> value == null || value.trim().isEmpty());
    }

    private Integer parseInt(String value, String field, int rowNumber, ImportResult<Student> result) {
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            result.reject(rowNumber, "Invalid " + field + " '" + value + "' - must be a whole number.");
            return null;
        }
    }

    private Double parseDouble(String value, String field, int rowNumber, ImportResult<Student> result) {
        try {
            return Double.valueOf(value);
        } catch (NumberFormatException e) {
            result.reject(rowNumber, "Invalid " + field + " '" + value + "' - must be a decimal number.");
            return null;
        }
    }
}
