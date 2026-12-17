# Milestone 6 & 7 — Lambda Expressions, Stream API, Generics and File Handling (CSV)

EduTrack · Core Java Console Application · MySQL 8.0 · JDBC · No external dependencies beyond MySQL Connector/J

This document summarizes Milestones 6 and 7 implemented in the pure Java console architecture on top of Milestones 1–5.

---

## 1. Syllabus Concepts Demonstrated

### Milestone 6 — Lambda Expressions and the Stream API

| Concept | Implementation Location |
|---|---|
| Lambda expressions | `ReportService.filterStudents` (`student -> true`), Stream filters and sorting in `ReportService`, console `forEach` rendering |
| `Predicate<T>` & composition (`and`) | `ReportService.filterStudents` combines department and semester filters with `Predicate.and(...)` |
| `Function<T, R>` | `CsvExporter.addColumn(header, Function<T, String>)`, `Collectors.toMap(..., Function.identity())` |
| `Consumer<T>` | `statusCounts.forEach((status, count) -> ...)` in `AdminMenu` & `Step6AnalyticsTest` |
| Method references | `Student::getCgpa`, `Student::getDepartment`, `ClassEnrollment::getAttendancePercentage`, `QuizSubmission::getScoreObtained` |
| Stream pipelines | `filter`, `map`, `sorted`, `distinct`, `limit`, `collect` across `ReportService` |
| Collectors & summarizing | `groupingBy`, `counting`, `averagingDouble`, `summarizingDouble` in `ReportService` |
| Multi-key `Comparator` | `Comparator.comparingDouble(Student::getCgpa).reversed().thenComparing(Student::getRollNumber)` |
| Empty-dataset safety | `toCgpaStatistics`, `toAttendanceStatistics`, `buildQuizPerformance` return zero defaults instead of `NaN` or division errors |

### Milestone 7 — Generics and File Handling

| Concept | Implementation Location |
|---|---|
| Generic interface `<T, ID>` | `src/dao/Repository.java` (`Repository<T, ID>`) |
| Multiple DAO implementations | `StudentDAO implements Repository<Student, Integer>`, `TeacherDAO implements Repository<Teacher, Integer>` |
| Generic default method | `Repository.existsById(ID)` |
| Generic classes | `util/CsvExporter<T>` (+ `CsvExporter.Column<T>`), `util/ImportResult<T>` (+ `ImportError`) |
| Generic methods | `CsvReportService.write(CsvExporter<T>, List<T>)`, `Step7GenericsAndCsvTest.describe(Repository<T, ID>, String)` |
| Checked exception preservation | `Repository<T, ID>` preserves `SQLException`, `DuplicateRecordException`, `InvalidDataException`, `RecordNotFoundException` |
| Character stream I/O | `BufferedReader`/`FileReader` in `StudentImportService`; `BufferedWriter`/`FileWriter` in `CsvExporter` & `AdminMenu` |
| Header & row-level validation | `StudentImportService.validateHeader`, row-numbered `Row N [REJECTED]` & `Row N [SKIPPED]` diagnostics |
| Partial success & no overwrite | Valid CSV rows persist through `StudentService.registerStudent`; duplicates are skipped without modifying existing MySQL rows |
| RFC 4180 CSV & formula safety | `CsvUtils.readAll` / `CsvUtils.escape` handles quotes, embedded commas/newlines, and prefixes risky formula cells (`=`, `+`, `-`, `@`) while keeping phone numbers and signed decimals intact |

---

## 2. Key Files & Methods

### Milestone 6 & 7 Source Files

| File | Responsibility |
|---|---|
| `src/dao/Repository.java` | Generic `Repository<T, ID>` contract (`create`, `findById`, `findAll`, `update`, `delete`, `existsById`) |
| `src/util/ImportResult.java` | Generic `ImportResult<T>` tracking `totalRows`, `importedCount`, `rejectedCount`, `skippedCount`, and row errors |
| `src/util/CsvUtils.java` | RFC 4180 parser (`readAll`) and formula-safe CSV escaping (`escape`, `toCsvLine`) |
| `src/util/CsvExporter.java` | Generic `CsvExporter<T>` with `addColumn(header, Function<T, String>)` and `export`/`write` |
| `src/service/ReportModels.java` | Analytics DTOs (`CgpaStatistics`, `DepartmentStat`, `AttendanceStatistics`, `AtRiskStudent`, `QuizPerformance`, `ClassPerformance`, `EligibleCandidate`, `DriveStat`, `AcademicReport`, `PlacementReport`, `TeacherReport`, `StudentDashboard`, `DriveEligibility`) |
| `src/service/ReportService.java` | All Stream API academic, placement, teacher-scoped, and student-scoped analytics methods |
| `src/service/StudentImportService.java` | `importStudentsFromFile(File)`, `importStudents(Reader)`, `buildTemplateCsv()` |
| `src/service/CsvReportService.java` | Generic CSV exports for all 10 report types (`exportByKey`, `write`) |
| `src/util/Step6AnalyticsTest.java` | Milestone 6 verification suite → `evidence/step6_verification.txt` |
| `src/util/Step7GenericsAndCsvTest.java` | Milestone 7 verification suite → `evidence/step7_verification.txt` |
| `sql/samples/*.csv` | Sample CSV files (`students_valid.csv`, `students_invalid.csv`, `students_duplicates.csv`) |

### `ReportService` Methods

```java
getTotalStudentCount()                        getTopStudents(int limit)
filterStudents(String dept, Integer sem)      getUniqueDepartments()
getDepartmentWiseStudentCount()               getDepartmentWiseAverageCgpa()
getDepartmentStatistics()                     getCgpaStatistics()
toCgpaStatistics(List<Student>)               getAttendanceStatistics()
toAttendanceStatistics(List<ClassEnrollment>) getAtRiskStudents()
getQuizPerformance()                          getClassPerformance()
getAcademicReport(String dept, Integer sem)   getEligibleCandidates(int driveId)
getApplicationStatusCounts()                  getAverageApplicantCgpa()
getApplicantCount()                           getOfferedCount()
getTotalDriveCount()                          getActiveDriveCount()
getDriveStatistics()                          getPlacementReport()
getTeacherReport(int teacherId)               getStudentDashboard(int studentId)
```

---

## 3. Console Menu Integration

All Milestone 6 & 7 features are directly accessible from the interactive Java console menus:

* **Admin Portal (`AdminMenu`)**:
  * **Option 8**: View & Filter Student Directory (composed `Predicate<Student>` filter by department and semester)
  * **Option 10**: Academic Analytics Reports (filtered `AcademicReport` with Department Summary, Top 5 Students, Class Performance, At-Risk Students, and Quiz Performance tables)
  * **Option 11**: Placement Analytics Reports (`PlacementReport`, Application Status counts, Drive Statistics, and Eligible Candidate ranking per drive)
  * **Option 12**: CSV Import & Export Centre (download template, bulk import students with tabular error reporting, and export all 10 CSV reports)
* **Teacher Portal (`TeacherMenu`)**:
  * **Option 9**: My Class Analytics Report (`TeacherReport` scoped strictly to assigned classes)
  * **Option 10**: Export My Class Analytics to CSV
* **Student Portal (`StudentMenu`)**:
  * **Option 5**: Placement Eligibility Dashboard (`StudentDashboard` showing eligibility and rule reasons across all drives)

---

## 4. Verification Results

### Milestone 6 (`util.Step6AnalyticsTest`)
* **51 / 51 checks passed** against live MySQL data (cross-checked against plain loop baselines and empty-collection edge cases).

### Milestone 7 (`util.Step7GenericsAndCsvTest`)
* **54 / 54 checks passed** covering generic `Repository<T, ID>`, valid/invalid/duplicate CSV imports, header validation, malformed quotes, 2 MB limit, column reordering, formula neutralization, phone/numeric preservation, buffered file round-trips, and cleanup preserving seed rows.
