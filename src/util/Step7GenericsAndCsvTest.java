package util;

import dao.Repository;
import dao.StudentDAO;
import dao.TeacherDAO;
import exception.DuplicateRecordException;
import model.Student;
import model.Student.StudentStatus;
import model.Teacher;
import model.Teacher.TeacherStatus;
import service.CsvReportService;
import service.StudentImportService;
import service.StudentService;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class Step7GenericsAndCsvTest {

    private static final String EVIDENCE_FILE = "evidence/step7_verification.txt";
    private static final String ROLL_A = "M7TEST001";
    private static final String ROLL_B = "M7TEST002";
    private static final String ROLL_C = "M7TEST003";
    private static final String ROLL_INVALID = "M7TEST004";
    private static final String TEACHER_EMAIL = "m7.verify@edutrack.edu";

    private static int testsRun = 0;
    private static int testsPassed = 0;

    public static void main(String[] args) {
        PrintStream consoleOut = System.out;
        PrintStream consoleErr = System.err;

        try {
            Files.createDirectories(Paths.get("evidence"));
            FileOutputStream fos = new FileOutputStream(EVIDENCE_FILE);
            PrintStream dualOut = new PrintStream(new TeeOutputStream(System.out, fos), true, "UTF-8");
            System.setOut(dualOut);
            System.setErr(dualOut);

            runSuite();

        } catch (Exception e) {
            consoleErr.println("Error running Step7GenericsAndCsvTest: " + e.getMessage());
            e.printStackTrace(consoleErr);
        } finally {
            System.setOut(consoleOut);
            System.setErr(consoleErr);
            consoleOut.println("Step7GenericsAndCsvTest complete. Evidence recorded in: " + EVIDENCE_FILE);
        }
    }

    private static void runSuite() {
        System.out.println("================================================================================");
        System.out.println("EDUTRACK MILESTONE 7 - GENERICS & FILE HANDLING (CSV) VERIFICATION");
        System.out.println("Timestamp: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        System.out.println("Source of data: live MySQL database edutrack_db");
        System.out.println("================================================================================\n");

        StudentService studentService = new StudentService();
        StudentImportService importService = new StudentImportService();
        CsvReportService csvReportService = new CsvReportService();

        StudentDAO studentDAO = new StudentDAO();
        TeacherDAO teacherDAO = new TeacherDAO();

        List<Integer> studentIdsToClean = new ArrayList<>();
        Integer teacherIdToClean = null;

        try {
            for (Student stale : studentDAO.findAll()) {
                if (stale.getRollNumber() != null && stale.getRollNumber().startsWith("M7TEST")) {
                    try {
                        studentDAO.delete(stale.getStudentId());
                        System.out.println("  (pre-clean) removed stale test row " + stale.getRollNumber());
                    } catch (Exception e) {
                        System.err.println("  (pre-clean) warning for " + stale.getRollNumber() + ": " + e.getMessage());
                    }
                }
            }
            for (Teacher staleTeacher : teacherDAO.findAll()) {
                if (TEACHER_EMAIL.equalsIgnoreCase(staleTeacher.getEmail())) {
                    try {
                        teacherDAO.delete(staleTeacher.getTeacherId());
                        System.out.println("  (pre-clean) removed stale test teacher " + TEACHER_EMAIL);
                    } catch (Exception e) {
                        System.err.println("  (pre-clean) warning for teacher: " + e.getMessage());
                    }
                }
            }

            System.out.println(">>> [A] GENERIC Repository<T, ID> WIRED INTO TWO DAOs");
            Repository<Student, Integer> studentRepository = studentDAO;
            Repository<Teacher, Integer> teacherRepository = teacherDAO;

            System.out.println("  StudentDAO -> " + studentRepository.getClass().getSimpleName()
                    + " implements " + Arrays.toString(studentRepository.getClass().getInterfaces()));
            System.out.println("  TeacherDAO -> " + teacherRepository.getClass().getSimpleName()
                    + " implements " + Arrays.toString(teacherRepository.getClass().getInterfaces()));

            assertCondition(studentRepository instanceof Repository,
                    "StudentDAO is usable through Repository<Student, Integer> (no casts)");
            assertCondition(teacherRepository instanceof Repository,
                    "TeacherDAO is usable through Repository<Teacher, Integer> (no casts)");

            Student repoStudent = new Student(ROLL_A, "Generic", "RepoStudent", "m7.generic.a@student.edu",
                    "+91-9000000701", "Computer Science", 4, 8.10, 2026, StudentStatus.ACTIVE);
            Student createdStudent = studentRepository.create(repoStudent);
            studentIdsToClean.add(createdStudent.getStudentId());
            assertCondition(createdStudent.getStudentId() != null && createdStudent.getStudentId() > 0,
                    "Repository<Student,Integer>.create() inserted Student #" + createdStudent.getStudentId());

            Teacher repoTeacher = new Teacher("Generic", "RepoTeacher", TEACHER_EMAIL, "+91-9000000702",
                    "Computer Science", "Visiting Faculty", LocalDate.now(), TeacherStatus.ACTIVE);
            Teacher createdTeacher = teacherRepository.create(repoTeacher);
            teacherIdToClean = createdTeacher.getTeacherId();
            assertCondition(createdTeacher.getTeacherId() != null && createdTeacher.getTeacherId() > 0,
                    "Repository<Teacher,Integer>.create() inserted Teacher #" + createdTeacher.getTeacherId());

            Optional<Student> studentById = studentRepository.findById(createdStudent.getStudentId());
            Optional<Teacher> teacherById = teacherRepository.findById(createdTeacher.getTeacherId());
            assertCondition(studentById.isPresent()
                            && ROLL_A.equals(studentById.get().getRollNumber()),
                    "findById on the generic Student repository returned " + ROLL_A);
            assertCondition(teacherById.isPresent()
                            && TEACHER_EMAIL.equals(teacherById.get().getEmail()),
                    "findById on the generic Teacher repository returned " + TEACHER_EMAIL);

            assertCondition(studentRepository.existsById(createdStudent.getStudentId())
                            && teacherRepository.existsById(createdTeacher.getTeacherId()),
                    "Default method existsById() works for both entity types");

            assertCondition(studentRepository.findAll().stream()
                            .anyMatch(s -> s.getStudentId().equals(createdStudent.getStudentId()))
                            && teacherRepository.findAll().stream()
                            .anyMatch(t -> t.getTeacherId().equals(createdTeacher.getTeacherId())),
                    "findAll() exposes the created rows through both generic repositories");

            createdStudent.setCgpa(8.55);
            boolean updated = studentRepository.update(createdStudent);
            Optional<Student> afterUpdate = studentRepository.findById(createdStudent.getStudentId());
            assertCondition(updated && afterUpdate.isPresent()
                            && Math.abs(afterUpdate.get().getCgpa() - 8.55) < 0.001,
                    "update() through the generic repository persisted CGPA 8.55");

            boolean studentDeleted = studentRepository.delete(createdStudent.getStudentId());
            studentIdsToClean.remove(createdStudent.getStudentId());
            assertCondition(studentDeleted && !studentRepository.existsById(createdStudent.getStudentId()),
                    "delete() through the generic repository removed the student");

            boolean teacherDeleted = teacherRepository.delete(createdTeacher.getTeacherId());
            teacherIdToClean = null;
            assertCondition(teacherDeleted && !teacherRepository.existsById(createdTeacher.getTeacherId()),
                    "delete() through the generic repository removed the teacher");

            boolean duplicateRejected = false;
            try {
                studentRepository.create(new Student("CS2023001", "Dup", "Check", "m7.dup.check@student.edu",
                        "+91-9000000703", "Computer Science", 4, 7.00, 2026, StudentStatus.ACTIVE));
            } catch (DuplicateRecordException e) {
                duplicateRejected = true;
            }
            assertCondition(duplicateRejected,
                    "Duplicate roll number is rejected by the DAO (checked exception preserved)");

            String studentSummary = describe(studentRepository, "Student");
            String teacherSummary = describe(teacherRepository, "Teacher");
            System.out.println("  " + studentSummary);
            System.out.println("  " + teacherSummary);
            assertCondition(studentSummary.contains("Student") && teacherSummary.contains("Teacher"),
                    "One generic helper method (describe) works for both repositories with compile-time types");

            System.out.println("\n>>> [B] CSV IMPORT: 3 VALID ROWS + 1 INVALID ROW");
            String validCsv = header() + "\n"
                    + "M7TEST001,Aarav,Mehta,m7.aarav@student.edu,+91-9000000711,Computer Science,4,8.40,2026,ACTIVE\n"
                    + "M7TEST002,Diya,Shah,m7.diya@student.edu,+91-9000000712,Information Technology,4,7.65,2026,ACTIVE\n"
                    + "M7TEST003,Kabir,Singh,m7.kabir@student.edu,+91-9000000713,Computer Science,6,9.05,2026,ACTIVE\n"
                    + "M7TEST004,Bad,Row,m7.bad.row@student.edu,+91-9000000714,Computer Science,99,8.00,2026,ACTIVE\n";

            ImportResult<Student> importResult = importService.importStudents(new StringReader(validCsv));
            System.out.println("  " + importResult);
            for (ImportResult.ImportError error : importResult.getErrors()) {
                System.out.println("    " + error);
            }
            importResult.getImportedRecords().forEach(s -> studentIdsToClean.add(s.getStudentId()));

            assertCondition(importResult.getTotalRows() == 4,
                    "Importer counted 4 data rows (header excluded)");
            assertCondition(importResult.getImportedCount() == 3,
                    "3 valid rows were imported (got " + importResult.getImportedCount() + ")");
            assertCondition(importResult.getRejectedCount() == 1,
                    "1 invalid row was rejected (got " + importResult.getRejectedCount() + ")");
            assertCondition(importResult.getSkippedCount() == 0,
                    "No rows were skipped in a first-time import");

            boolean rowNumberReported = importResult.getErrors().stream()
                    .anyMatch(e -> e.getType() == ImportResult.ErrorType.REJECTED
                            && e.getRowNumber() == 5
                            && e.getReason().toLowerCase(Locale.ROOT).contains("semester"));
            assertCondition(rowNumberReported,
                    "Rejection points at physical row 5 with the semester reason (partial success)");

            boolean importedRollsOk = importResult.getImportedRecords().stream()
                    .map(Student::getRollNumber)
                    .collect(java.util.stream.Collectors.toList())
                    .containsAll(Arrays.asList(ROLL_A, ROLL_B, ROLL_C));
            assertCondition(importedRollsOk, "Imported records contain " + ROLL_A + ", " + ROLL_B + ", " + ROLL_C);

            boolean invalidRowAbsent = studentDAO.findAll().stream()
                    .noneMatch(s -> ROLL_INVALID.equals(s.getRollNumber()));
            assertCondition(invalidRowAbsent, "The invalid row (" + ROLL_INVALID + ") was never persisted");

            System.out.println("\n>>> [C] PERSISTENCE AND DUPLICATE HANDLING");
            Student persisted = studentService.getStudentByRollNumber(ROLL_B);
            System.out.printf("  Reloaded %s -> %s | %s | sem %d | CGPA %.2f%n",
                    persisted.getRollNumber(), persisted.getFullName(),
                    persisted.getDepartment(), persisted.getSemester(), persisted.getCgpa());
            assertCondition("Diya".equals(persisted.getFirstName())
                            && Math.abs(persisted.getCgpa() - 7.65) < 0.001,
                    "Imported row is committed to MySQL and readable through StudentService");

            String duplicateCsv = header() + "\n"
                    + "M7TEST002,CHANGED,NAME,m7.diya@student.edu,+91-9000000999,Computer Science,8,1.00,2026,ACTIVE\n";

            ImportResult<Student> duplicateResult = importService.importStudents(new StringReader(duplicateCsv));
            System.out.println("  " + duplicateResult);
            for (ImportResult.ImportError error : duplicateResult.getErrors()) {
                System.out.println("    " + error);
            }

            assertCondition(duplicateResult.getSkippedCount() == 1 && duplicateResult.getImportedCount() == 0,
                    "Duplicate roll number row was skipped, not imported");
            assertCondition(duplicateResult.getErrors().stream()
                            .anyMatch(e -> e.getType() == ImportResult.ErrorType.SKIPPED
                                    && e.getReason().toLowerCase(Locale.ROOT).contains("duplicate")),
                    "Skip reason explicitly mentions the duplicate key");

            Student untouched = studentService.getStudentByRollNumber(ROLL_B);
            System.out.printf("  After duplicate attempt: %s | sem %d | CGPA %.2f%n",
                    untouched.getFullName(), untouched.getSemester(), untouched.getCgpa());
            assertCondition("Diya".equals(untouched.getFirstName())
                            && untouched.getSemester() == 4
                            && Math.abs(untouched.getCgpa() - 7.65) < 0.001,
                    "Existing record was NOT overwritten by the duplicate import (no silent update)");

            String emailDuplicateCsv = header() + "\n"
                    + "M7TEST900,Other,Person,m7.aarav@student.edu,+91-9000000719,Computer Science,4,8.00,2026,ACTIVE\n";
            ImportResult<Student> emailDup = importService.importStudents(new StringReader(emailDuplicateCsv));
            assertCondition(emailDup.getSkippedCount() == 1 && emailDup.getImportedCount() == 0,
                    "Duplicate email (different roll number) is also skipped");

            System.out.println("\n>>> [D] HEADER VALIDATION AND MALFORMED INPUT");
            String badHeaderCsv = "roll_number,first_name,last_name,email,department\n"
                    + "M7TEST800,Test,User,m7.test800@student.edu,Computer Science\n";

            String headerMessage = "";
            boolean headerRejected = false;
            try {
                importService.importStudents(new StringReader(badHeaderCsv));
            } catch (IOException e) {
                headerRejected = true;
                headerMessage = e.getMessage();
            }
            System.out.println("  header error -> " + headerMessage);
            assertCondition(headerRejected
                            && headerMessage.contains("phone")
                            && headerMessage.contains("semester"),
                    "Missing required headers are rejected with the exact missing column names");

            String unterminatedCsv = header() + "\n"
                    + "M7TEST801,Broken,Quote,\"m7.broken@student.edu,+91-9000000721,Computer Science,4,8.00,2026,ACTIVE\n";

            boolean malformedRejected = false;
            String malformedMessage = "";
            try {
                importService.importStudents(new StringReader(unterminatedCsv));
            } catch (IOException e) {
                malformedRejected = true;
                malformedMessage = e.getMessage();
            }
            System.out.println("  malformed error -> " + malformedMessage);
            assertCondition(malformedRejected && malformedMessage.toLowerCase(Locale.ROOT).contains("unterminated"),
                    "Malformed CSV (unterminated quoted field) is rejected instead of corrupting records");

            boolean emptyRejected = false;
            try {
                importService.importStudents(new StringReader(""));
            } catch (IOException e) {
                emptyRejected = true;
            }
            assertCondition(emptyRejected, "A file without a header row is rejected");

            File missingFile = new File("evidence/does_not_exist_m7.csv");
            boolean missingFileRejected = false;
            try {
                importService.importStudentsFromFile(missingFile);
            } catch (IOException e) {
                missingFileRejected = true;
            }
            assertCondition(missingFileRejected, "importStudentsFromFile() rejects a non-existent file path");

            boolean oversizeRejected = false;
            File bigFile = File.createTempFile("edutrack-m7-big-", ".csv");
            try {
                StringBuilder sb = new StringBuilder(header()).append('\n');
                while (sb.length() < StudentImportService.MAX_IMPORT_FILE_BYTES + 4096) {
                    sb.append("M7BIG000,Big,Row,big@student.edu,+91-9000000000,Computer Science,4,8.00,2026,ACTIVE\n");
                }
                Files.write(bigFile.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
                try {
                    importService.importStudentsFromFile(bigFile);
                } catch (IOException e) {
                    oversizeRejected = e.getMessage().toLowerCase(Locale.ROOT).contains("too large");
                }
            } finally {
                Files.deleteIfExists(bigFile.toPath());
            }
            assertCondition(oversizeRejected,
                    "Files larger than " + (StudentImportService.MAX_IMPORT_FILE_BYTES / 1024)
                            + " KB are rejected before parsing");

            String reorderedCsv = "status,enrollment_year,cgpa,semester,department,phone,email,last_name,first_name,roll_number,notes\n"
                    + "ACTIVE,2026,8.20,4,Computer Science,+91-9000000731,m7.meera@student.edu,Joshi,Meera,M7TEST005,transferred\n";
            ImportResult<Student> reordered = importService.importStudents(new StringReader(reorderedCsv));
            reordered.getImportedRecords().forEach(s -> studentIdsToClean.add(s.getStudentId()));
            assertCondition(reordered.getImportedCount() == 1
                            && "M7TEST005".equals(reordered.getImportedRecords().get(0).getRollNumber())
                            && reordered.getImportedRecords().get(0).getSemester() == 4,
                    "Header-order independence: reordered columns with an extra unknown column import correctly");

            String quotedCsv = header() + "\n"
                    + "M7TEST006,\"Rao, Jr.\",Ananya,m7.quoted@student.edu,+91-9000000741,Computer Science,4,8.30,2026,ACTIVE\n";
            ImportResult<Student> quotedResult = importService.importStudents(new StringReader(quotedCsv));
            quotedResult.getImportedRecords().forEach(s -> studentIdsToClean.add(s.getStudentId()));
            assertCondition(quotedResult.getImportedCount() == 1,
                    "Quoted field containing a comma is parsed as one value, not split");

            System.out.println("\n>>> [E] CSV EXPORT THROUGH THE GENERIC EXPORTER");

            List<Student> templateRows = studentDAO.findAll().stream()
                    .filter(s -> s.getRollNumber() != null && s.getRollNumber().startsWith("M7TEST"))
                    .collect(java.util.stream.Collectors.toList());

            String exportedStudents = csvReportService.exportStudents(null, null);
            List<String> exportedLines = splitLines(exportedStudents);
            System.out.println("  students export header: " + exportedLines.get(0));

            assertCondition(exportedLines.get(0).equals(
                            "student_id,roll_number,first_name,last_name,email,phone,department,semester,cgpa,enrollment_year,status"),
                    "Student export header matches the declared column mapping exactly");
            assertCondition(exportedLines.size() == studentDAO.findAll().size() + 1,
                    "Student export has one row per student plus the header ("
                            + exportedLines.size() + " lines)");

            boolean importedRowsExported = exportedLines.stream().anyMatch(line -> line.startsWith(
                    importedRollsLinePrefix(templateRows, ROLL_A)));
            assertCondition(importedRowsExported, "Imported student " + ROLL_A + " appears in the exported CSV");

            String atRiskCsv = csvReportService.exportAtRiskStudents();
            assertCondition(splitLines(atRiskCsv).get(0).equals(
                            "student_id,roll_number,student_name,department,class_code,attendance_percentage,grade,risk_reason"),
                    "At-risk export reuses the same generic writer with its own column mapping");

            String deptCsv = csvReportService.exportDepartmentAnalytics();
            assertCondition(splitLines(deptCsv).get(0).equals("department,student_count,average_cgpa"),
                    "Department analytics export header is correct");

            String attendanceCsv = csvReportService.exportAttendanceReport();
            assertCondition(splitLines(attendanceCsv).get(0).equals(
                            "enrollment_id,roll_number,student_name,class_code,attendance_percentage,grade,status"),
                    "Attendance export header is correct");

            String quizCsv = csvReportService.exportQuizPerformance();
            assertCondition(splitLines(quizCsv).get(0).startsWith("quiz_id,class_code,quiz_title"),
                    "Quiz performance export header is correct");

            String applicationsCsv = csvReportService.exportByKey("applications", null);
            assertCondition(splitLines(applicationsCsv).get(0).equals(
                            "application_id,drive_id,roll_number,student_name,department,status,application_date,interview_feedback"),
                    "Placement application export header is correct (dispatch by report key)");

            boolean unknownKeyRejected = false;
            try {
                csvReportService.exportByKey("not-a-report", null);
            } catch (exception.InvalidDataException e) {
                unknownKeyRejected = true;
            }
            assertCondition(unknownKeyRejected, "Unknown report key is rejected instead of silently exporting nothing");

            List<List<String>> tricky = new ArrayList<>();
            tricky.add(Arrays.asList("=cmd|' /C calc'!A0", "plain,comma", "quote\"inside"));
            CsvExporter<List<String>> trickyExporter = new CsvExporter<List<String>>()
                    .addColumn("a", row -> row.get(0))
                    .addColumn("b", row -> row.get(1))
                    .addColumn("c", row -> row.get(2));
            String trickyCsv = csvReportService.write(trickyExporter, tricky);
            System.out.println("  escaped sample: " + splitLines(trickyCsv).get(1));

            List<String> trickyLine = splitLines(trickyCsv);
            assertCondition(trickyLine.get(0).equals("a,b,c"), "Generic exporter writes the header line first");
            assertCondition(trickyLine.get(1).contains("'=cmd"),
                    "Formula injection is neutralised by prefixing the cell with a single quote");
            assertCondition(trickyLine.get(1).contains("\"plain,comma\""),
                    "Cells containing commas are quoted");
            assertCondition(trickyLine.get(1).contains("\"quote\"\"inside\""),
                    "Embedded quotes are escaped by doubling them");

            String phoneCell = CsvUtils.escape("+91-9876543210");
            String negativeCell = CsvUtils.escape("-12.50");
            String realFormula = CsvUtils.escape("=1+1");
            System.out.println("  phone -> " + phoneCell + " | negative -> " + negativeCell
                    + " | formula -> " + realFormula);
            assertCondition("+91-9876543210".equals(phoneCell),
                    "Phone-number cells keep their leading '+' so exports can be re-imported unchanged");
            assertCondition("-12.50".equals(negativeCell),
                    "Negative numeric cells are not prefixed with a quote");
            assertCondition("'=1+1".equals(realFormula),
                    "True formula cells are still neutralised");

            StringBuilder longText = new StringBuilder("line1\nline2");
            CsvExporter<String> multiLine = new CsvExporter<String>().addColumn("note", s -> s);
            String multiLineCsv = csvReportService.write(multiLine,
                    java.util.Collections.singletonList(longText.toString()));
            assertCondition(multiLineCsv.contains("\"line1\nline2\""),
                    "Embedded newlines are wrapped in quotes so a record stays on one CSV field");

            File exportedFile = File.createTempFile("edutrack-m7-export-", ".csv");
            int writtenRows;
            try (BufferedWriterHolder holder = new BufferedWriterHolder(exportedFile)) {
                writtenRows = new CsvExporter<Student>()
                        .addColumn("roll_number", Student::getRollNumber)
                        .addColumn("name", Student::getFullName)
                        .write(templateRows, holder.writer);
            }
            List<String> fileLines = Files.readAllLines(exportedFile.toPath(), StandardCharsets.UTF_8);
            System.out.println("  file written: " + exportedFile.getName() + " (" + fileLines.size() + " line(s))");
            assertCondition(writtenRows == templateRows.size() && fileLines.size() == writtenRows + 1,
                    "CsvExporter.write() to a real buffered file wrote " + writtenRows + " data row(s)");
            assertCondition(fileLines.get(0).equals("roll_number,name"),
                    "File export starts with the mapped header line");
            Files.deleteIfExists(exportedFile.toPath());

            String template = StudentImportService.buildTemplateCsv();
            assertCondition(splitLines(template).get(0).equals(header()),
                    "Downloadable import template exposes the required header row");

        } catch (Exception e) {
            System.err.println("  [FAIL] Milestone 7 suite threw: " + e.getClass().getSimpleName()
                    + ": " + e.getMessage());
            testsRun++;
            e.printStackTrace();
        } finally {
            System.out.println("\n>>> [F] TEARDOWN (seed data preserved)");
            List<String> rollsToDelete = new ArrayList<>(Arrays.asList(ROLL_A, ROLL_B, ROLL_C, "M7TEST005",
                    "M7TEST006", "M7TEST900"));
            int removed = 0;
            for (String roll : rollsToDelete) {
                try {
                    Optional<Student> existing = studentDAO.findByRollNumber(roll);
                    if (existing.isPresent()) {
                        studentDAO.delete(existing.get().getStudentId());
                        removed++;
                    }
                } catch (Exception e) {
                    System.err.println("  cleanup warning for " + roll + ": " + e.getMessage());
                }
            }
            try {
                for (Student leftovers : studentDAO.findAll()) {
                    if (leftovers.getRollNumber() != null && leftovers.getRollNumber().startsWith("M7TEST")) {
                        try {
                            studentDAO.delete(leftovers.getStudentId());
                            removed++;
                        } catch (Exception e) {
                            System.err.println("  cleanup warning for student #" + leftovers.getStudentId() + ": " + e.getMessage());
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("  cleanup warning: " + e.getMessage());
            }
            for (Integer id : studentIdsToClean) {
                try {
                    if (studentDAO.findById(id).isPresent()) {
                        studentDAO.delete(id);
                        removed++;
                    }
                } catch (Exception e) {
                    System.err.println("  cleanup warning for student #" + id + ": " + e.getMessage());
                }
            }
            if (teacherIdToClean != null) {
                try {
                    if (teacherDAO.findById(teacherIdToClean).isPresent()) {
                        teacherDAO.delete(teacherIdToClean);
                        removed++;
                    }
                } catch (Exception e) {
                    System.err.println("  cleanup warning for teacher #" + teacherIdToClean + ": " + e.getMessage());
                }
            }

            try {
                long leftovers = studentDAO.findAll().stream()
                        .filter(s -> s.getRollNumber() != null && s.getRollNumber().startsWith("M7TEST"))
                        .count();
                assertCondition(leftovers == 0,
                        "Teardown removed all " + removed + " test row(s); no M7TEST records remain");
                assertCondition(studentDAO.findAll().size() >= 3,
                        "Seed students are still present after cleanup (" + studentDAO.findAll().size() + " student row(s))");
            } catch (Exception e) {
                System.err.println("  cleanup verification failed: " + e.getMessage());
            }
        }

        System.out.println("\n================================================================================");
        System.out.printf("MILESTONE 7 SUMMARY: Total Checks: %d | Passed: %d | Failed: %d%n",
                testsRun, testsPassed, (testsRun - testsPassed));
        System.out.println(testsRun == testsPassed
                ? "RESULT: MILESTONE 7 (GENERICS + CSV FILE HANDLING) VERIFICATION PASSED!"
                : "RESULT: MILESTONE 7 VERIFICATION ENCOUNTERED FAILURES.");
        System.out.println("================================================================================");
    }

    private static String header() {
        return String.join(",", StudentImportService.REQUIRED_HEADERS);
    }

    private static String importedRollsLinePrefix(List<Student> rows, String roll) {
        Optional<Student> match = rows.stream()
                .filter(s -> roll.equals(s.getRollNumber()))
                .findFirst();
        return match.map(student -> student.getStudentId() + "," + roll).orElse("###");
    }

    private static List<String> splitLines(String csv) {
        List<String> lines = new ArrayList<>();
        for (String line : csv.split("\r?\n")) {
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }

    private static <T, ID> String describe(Repository<T, ID> repository, String label)
            throws Exception {
        return "describe(" + label + ") -> " + repository.findAll().size() + " row(s) via Repository<T, ID>";
    }

    private static void assertCondition(boolean condition, String description) {
        testsRun++;
        if (condition) {
            testsPassed++;
            System.out.println("  [PASS] " + description);
        } else {
            System.err.println("  [FAIL] " + description);
        }
    }

    private static class BufferedWriterHolder implements AutoCloseable {
        final java.io.BufferedWriter writer;

        BufferedWriterHolder(File file) throws IOException {
            this.writer = new java.io.BufferedWriter(new java.io.FileWriter(file));
        }

        @Override
        public void close() throws IOException {
            writer.close();
        }
    }

    private static class TeeOutputStream extends java.io.OutputStream {
        private final java.io.OutputStream out1;
        private final java.io.OutputStream out2;

        TeeOutputStream(java.io.OutputStream out1, java.io.OutputStream out2) {
            this.out1 = out1;
            this.out2 = out2;
        }

        @Override
        public void write(int b) throws java.io.IOException {
            out1.write(b);
            out2.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) throws java.io.IOException {
            out1.write(b, off, len);
            out2.write(b, off, len);
        }

        @Override
        public void flush() throws java.io.IOException {
            out1.flush();
            out2.flush();
        }

        @Override
        public void close() throws java.io.IOException {
            try {
                out1.close();
            } finally {
                out2.close();
            }
        }
    }
}
