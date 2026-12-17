package util;

import dao.ApplicationDAO;
import dao.ClassDAO;
import dao.ClassEnrollmentDAO;
import dao.PlacementDriveDAO;
import dao.QuizDAO;
import dao.QuizSubmissionDAO;
import dao.StudentDAO;
import exception.EligibilityException;
import model.Application;
import model.Application.ApplicationStatus;
import model.ClassEntity;
import model.ClassEnrollment;
import model.PlacementDrive;
import model.Quiz;
import model.QuizSubmission;
import model.Student;
import service.PlacementService;
import service.ReportModels;
import service.ReportService;
import service.StudentService;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Milestone 6 verification - Lambda expressions and the Stream API.
 *
 * <p>Every check compares a Stream-based ReportService result against an
 * independently computed value from raw DAO records (plain loops), so the test
 * proves the analytics really run on live MySQL data instead of being mocked.
 * The suite only reads seed data and never deletes or mutates it.</p>
 */
public class Step6AnalyticsTest {

    private static final String EVIDENCE_FILE = "evidence/step6_verification.txt";
    private static int testsRun = 0;
    private static int testsPassed = 0;

    public static void main(String[] args) {
        PrintStream consoleOut = System.out;
        PrintStream consoleErr = System.err;

        try {
            java.nio.file.Files.createDirectories(java.nio.file.Paths.get("evidence"));
            FileOutputStream fos = new FileOutputStream(EVIDENCE_FILE);
            PrintStream dualOut = new PrintStream(new TeeOutputStream(System.out, fos), true, "UTF-8");
            System.setOut(dualOut);
            System.setErr(dualOut);

            runSuite();

        } catch (Exception e) {
            consoleErr.println("Error running Step6AnalyticsTest: " + e.getMessage());
            e.printStackTrace(consoleErr);
        } finally {
            System.setOut(consoleOut);
            System.setErr(consoleErr);
            consoleOut.println("Step6AnalyticsTest complete. Evidence recorded in: " + EVIDENCE_FILE);
        }
    }

    private static void runSuite() {
        System.out.println("================================================================================");
        System.out.println("EDUTRACK MILESTONE 6 - LAMBDA EXPRESSIONS & STREAM API VERIFICATION");
        System.out.println("Timestamp: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        System.out.println("Source of data: live MySQL database edutrack_db (read-only test)");
        System.out.println("================================================================================\n");

        ReportService reportService = new ReportService();
        StudentDAO studentDAO = new StudentDAO();
        PlacementDriveDAO driveDAO = new PlacementDriveDAO();
        ApplicationDAO applicationDAO = new ApplicationDAO();
        ClassEnrollmentDAO enrollmentDAO = new ClassEnrollmentDAO();
        QuizDAO quizDAO = new QuizDAO();
        QuizSubmissionDAO submissionDAO = new QuizSubmissionDAO();
        ClassDAO classDAO = new ClassDAO();

        try {
            List<Student> students = studentDAO.findAll();
            List<ClassEnrollment> enrollments = enrollmentDAO.findAll();
            List<Quiz> quizzes = quizDAO.findAll();
            List<QuizSubmission> submissions = submissionDAO.findAll();
            List<Application> applications = applicationDAO.findAll();
            List<PlacementDrive> drives = driveDAO.findAll();
            List<ClassEntity> classes = classDAO.findAll();

            System.out.println("Loaded from MySQL: " + students.size() + " students, "
                    + enrollments.size() + " enrollments, " + quizzes.size() + " quizzes, "
                    + submissions.size() + " submissions, " + drives.size() + " drives, "
                    + applications.size() + " applications, " + classes.size() + " classes\n");

            // -------------------------------------------------------------
            // 1. Functional interfaces are really used
            // -------------------------------------------------------------
            System.out.println(">>> [1] LAMBDA / FUNCTIONAL INTERFACE USAGE");
            Predicate<Student> activeOnly = student -> student.getStatus() == Student.StudentStatus.ACTIVE;
            Function<Student, String> rollOf = Student::getRollNumber;          // method reference
            Consumer<String> printRoll = roll -> System.out.println("      active roll -> " + roll);

            List<String> activeRolls = students.stream()
                    .filter(activeOnly)
                    .map(rollOf)
                    .sorted()
                    .collect(Collectors.toList());
            activeRolls.forEach(printRoll);

            long activeCount = students.stream().filter(activeOnly).count();
            assertCondition(activeCount == activeRolls.size(),
                    "Predicate + Function + Consumer: filtered " + activeCount + " ACTIVE student(s) via stream pipeline");
            assertCondition(activeCount > 0, "Seed data provides at least one ACTIVE student for the pipeline");

            // -------------------------------------------------------------
            // 2. Top-5 students by CGPA (sorted + limit)
            // -------------------------------------------------------------
            System.out.println("\n>>> [2] TOP-5 STUDENTS BY CGPA (sorted / limit)");
            List<Student> top5 = reportService.getTopStudents(5);

            List<Student> expectedTop = new ArrayList<>(students);
            expectedTop.sort(Comparator.comparingDouble(Student::getCgpa).reversed()
                    .thenComparing(Student::getRollNumber));
            List<Student> expectedTop5 = expectedTop.stream().limit(5).collect(Collectors.toList());

            for (int i = 0; i < top5.size(); i++) {
                Student s = top5.get(i);
                System.out.printf("  #%d %-12s %-22s %-24s CGPA %.2f%n",
                        i + 1, s.getRollNumber(), s.getFullName(), s.getDepartment(), s.getCgpa());
            }

            assertCondition(top5.size() == Math.min(5, students.size()),
                    "Top-5 contains " + top5.size() + " row(s) (expected min(5, " + students.size() + "))");

            boolean descending = true;
            for (int i = 1; i < top5.size(); i++) {
                if (top5.get(i - 1).getCgpa() < top5.get(i).getCgpa()) {
                    descending = false;
                    break;
                }
            }
            assertCondition(descending, "Top-5 list is ordered by CGPA descending");

            boolean sameMembers = top5.stream().map(Student::getRollNumber).collect(Collectors.toList())
                    .equals(expectedTop5.stream().map(Student::getRollNumber).collect(Collectors.toList()));
            assertCondition(sameMembers, "Top-5 rolls match an independent sorted copy of the same records");

            if (!top5.isEmpty() && top5.size() < students.size()) {
                double lowestInTop = top5.get(top5.size() - 1).getCgpa();
                double bestLeftOut = students.stream()
                        .filter(s -> top5.stream().noneMatch(t -> t.getStudentId().equals(s.getStudentId())))
                        .mapToDouble(Student::getCgpa)
                        .max().orElse(Double.NEGATIVE_INFINITY);
                assertCondition(lowestInTop >= bestLeftOut,
                        String.format("No excluded student has higher CGPA (%.2f) than the top-5 floor (%.2f)",
                                bestLeftOut, lowestInTop));
            }

            // -------------------------------------------------------------
            // 3. Department counts (groupingBy + counting)
            // -------------------------------------------------------------
            System.out.println("\n>>> [3] DEPARTMENT STUDENT COUNTS (Collectors.groupingBy + counting)");
            List<ReportModels.DepartmentStat> deptStats = reportService.getDepartmentStatistics();
            Map<String, Long> manualCounts = new HashMap<>();
            for (Student s : students) {
                manualCounts.merge(s.getDepartment(), 1L, Long::sum);
            }

            long totalFromStats = 0L;
            for (ReportModels.DepartmentStat stat : deptStats) {
                totalFromStats += stat.getStudentCount();
                System.out.printf("  %-26s %3d student(s)  avg CGPA %.2f%n",
                        stat.getDepartment(), stat.getStudentCount(), stat.getAverageCgpa());
            }
            assertCondition(totalFromStats == students.size(),
                    "Sum of department counts (" + totalFromStats + ") equals total students (" + students.size() + ")");
            assertCondition(deptStats.size() == manualCounts.size(),
                    "Department group count (" + deptStats.size() + ") matches manual grouping (" + manualCounts.size() + ")");
            boolean countsMatch = deptStats.stream()
                    .allMatch(stat -> manualCounts.getOrDefault(stat.getDepartment(), -1L) == stat.getStudentCount());
            assertCondition(countsMatch, "Every department count matches an independent loop count");

            // -------------------------------------------------------------
            // 4. Average CGPA (averagingDouble / summarizingDouble)
            // -------------------------------------------------------------
            System.out.println("\n>>> [4] CGPA STATISTICS (Collectors.summarizingDouble)");
            ReportModels.CgpaStatistics cgpa = reportService.getCgpaStatistics();
            double manualSum = 0.0;
            double manualMin = Double.MAX_VALUE;
            double manualMax = -Double.MAX_VALUE;
            for (Student s : students) {
                manualSum += s.getCgpa();
                manualMin = Math.min(manualMin, s.getCgpa());
                manualMax = Math.max(manualMax, s.getCgpa());
            }
            double manualAverage = students.isEmpty() ? 0.0 : manualSum / students.size();
            manualAverage = Math.round(manualAverage * 100.0) / 100.0;

            System.out.printf("  count=%d  average=%.2f  min=%s  max=%s%n",
                    cgpa.getCount(), cgpa.getAverage(), cgpa.getMin(), cgpa.getMax());
            assertCondition(cgpa.getCount() == students.size(),
                    "CGPA count " + cgpa.getCount() + " equals student count " + students.size());
            assertCondition(Math.abs(cgpa.getAverage() - manualAverage) < 0.011,
                    String.format("Average CGPA %.2f matches manual average %.2f", cgpa.getAverage(), manualAverage));
            assertCondition(cgpa.getMin() != null && Math.abs(cgpa.getMin() - manualMin) < 0.001,
                    "Minimum CGPA " + cgpa.getMin() + " matches manual minimum " + manualMin);
            assertCondition(cgpa.getMax() != null && Math.abs(cgpa.getMax() - manualMax) < 0.001,
                    "Maximum CGPA " + cgpa.getMax() + " matches manual maximum " + manualMax);

            // -------------------------------------------------------------
            // 5. Unique departments (map + distinct + sorted)
            // -------------------------------------------------------------
            System.out.println("\n>>> [5] UNIQUE DEPARTMENTS (map / distinct / sorted)");
            List<String> uniqueDepartments = reportService.getUniqueDepartments();
            Set<String> manualDepartments = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Student s : students) {
                manualDepartments.add(s.getDepartment());
            }
            System.out.println("  " + String.join(" | ", uniqueDepartments));
            assertCondition(uniqueDepartments.size() == manualDepartments.size(),
                    "distinct() produced " + uniqueDepartments.size() + " department(s), matching the manual set");
            assertCondition(new HashSet<>(uniqueDepartments).size() == uniqueDepartments.size(),
                    "Department list contains no duplicates");
            boolean sortedAscending = true;
            for (int i = 1; i < uniqueDepartments.size(); i++) {
                if (String.CASE_INSENSITIVE_ORDER.compare(
                        uniqueDepartments.get(i - 1), uniqueDepartments.get(i)) > 0) {
                    sortedAscending = false;
                    break;
                }
            }
            assertCondition(sortedAscending, "Department list is sorted alphabetically");

            // -------------------------------------------------------------
            // 6. Department + semester filters (composed Predicate)
            // -------------------------------------------------------------
            System.out.println("\n>>> [6] COMPOSED PREDICATE FILTERS (department + semester)");
            if (!students.isEmpty()) {
                Student sample = students.get(0);
                List<Student> deptFiltered = reportService.filterStudents(sample.getDepartment(), null);
                boolean onlyThatDept = deptFiltered.stream()
                        .allMatch(s -> sample.getDepartment().equalsIgnoreCase(s.getDepartment()));
                long manualDeptSize = students.stream()
                        .filter(s -> sample.getDepartment().equalsIgnoreCase(s.getDepartment())).count();
                assertCondition(onlyThatDept && deptFiltered.size() == manualDeptSize,
                        "Department filter '" + sample.getDepartment() + "' returned " + deptFiltered.size()
                                + " row(s), all in that department");

                List<Student> combo = reportService.filterStudents(sample.getDepartment(), sample.getSemester());
                boolean comboOk = combo.stream().allMatch(s ->
                        sample.getDepartment().equalsIgnoreCase(s.getDepartment())
                                && s.getSemester() == sample.getSemester());
                long manualCombo = students.stream()
                        .filter(s -> sample.getDepartment().equalsIgnoreCase(s.getDepartment())
                                && s.getSemester() == sample.getSemester())
                        .count();
                assertCondition(comboOk && combo.size() == manualCombo,
                        "Combined department+semester predicate returned " + combo.size() + " row(s)");
            }

            // -------------------------------------------------------------
            // 7. Attendance statistics
            // -------------------------------------------------------------
            System.out.println("\n>>> [7] ATTENDANCE STATISTICS (averagingDouble + filter count)");
            ReportModels.AttendanceStatistics attendance = reportService.getAttendanceStatistics();
            double manualAttendanceSum = 0.0;
            long manualBelow = 0L;
            for (ClassEnrollment e : enrollments) {
                manualAttendanceSum += e.getAttendancePercentage();
                if (e.getAttendancePercentage() < ReportService.AT_RISK_ATTENDANCE_THRESHOLD) {
                    manualBelow++;
                }
            }
            double manualAttendanceAvg = enrollments.isEmpty() ? 0.0
                    : Math.round((manualAttendanceSum / enrollments.size()) * 100.0) / 100.0;

            System.out.printf("  enrollments=%d  average=%.2f%%  min=%.2f  max=%.2f  below %.0f%%: %d%n",
                    attendance.getEnrollmentCount(), attendance.getAverageAttendance(),
                    attendance.getMinAttendance(), attendance.getMaxAttendance(),
                    attendance.getThreshold(), attendance.getBelowThresholdCount());

            assertCondition(attendance.getEnrollmentCount() == enrollments.size(),
                    "Attendance record count matches " + enrollments.size() + " enrollment row(s)");
            assertCondition(Math.abs(attendance.getAverageAttendance() - manualAttendanceAvg) < 0.011,
                    String.format("Average attendance %.2f%% matches manual average %.2f%%",
                            attendance.getAverageAttendance(), manualAttendanceAvg));
            assertCondition(attendance.getBelowThresholdCount() == manualBelow,
                    "Students below 60% attendance: " + attendance.getBelowThresholdCount()
                            + " (manual count " + manualBelow + ")");

            // -------------------------------------------------------------
            // 8. Quiz performance math
            // -------------------------------------------------------------
            System.out.println("\n>>> [8] QUIZ PERFORMANCE (groupingBy + summarizingDouble)");
            List<ReportModels.QuizPerformance> quizStats = reportService.getQuizPerformance();
            assertCondition(quizStats.size() == quizzes.size(),
                    "One performance row per quiz (" + quizStats.size() + " of " + quizzes.size() + ")");

            boolean quizMathOk = true;
            for (ReportModels.QuizPerformance stat : quizStats) {
                List<QuizSubmission> rows = submissions.stream()
                        .filter(sub -> sub.getQuizId() == stat.getQuizId())
                        .collect(Collectors.toList());
                double expectedAvg = 0.0;
                double expectedHigh = 0.0;
                double expectedLow = 0.0;
                long expectedPassed = 0L;
                if (!rows.isEmpty()) {
                    double sum = 0.0;
                    expectedHigh = -Double.MAX_VALUE;
                    expectedLow = Double.MAX_VALUE;
                    for (QuizSubmission row : rows) {
                        sum += row.getScoreObtained();
                        expectedHigh = Math.max(expectedHigh, row.getScoreObtained());
                        expectedLow = Math.min(expectedLow, row.getScoreObtained());
                    }
                    expectedAvg = Math.round((sum / rows.size()) * 100.0) / 100.0;
                    expectedPassed = rows.stream()
                            .filter(row -> row.getScoreObtained() >= stat.getPassingMarks())
                            .count();
                }
                boolean rowOk = stat.getSubmissionCount() == rows.size()
                        && Math.abs(stat.getAverageScore() - expectedAvg) < 0.011
                        && Math.abs(stat.getHighestScore() - expectedHigh) < 0.001
                        && Math.abs(stat.getLowestScore() - expectedLow) < 0.001
                        && stat.getPassedCount() == expectedPassed;
                if (!rowOk) {
                    quizMathOk = false;
                }
                System.out.printf("  %-46s n=%-2d avg=%6.2f high=%6.2f low=%6.2f passed=%d%n",
                        stat.getQuizTitle(), stat.getSubmissionCount(), stat.getAverageScore(),
                        stat.getHighestScore(), stat.getLowestScore(), stat.getPassedCount());
            }
            assertCondition(quizMathOk, "Quiz average / highest / lowest / passed counts match manual computation");

            // -------------------------------------------------------------
            // 9. At-risk rule uses the existing 60% OR grade F definition
            // -------------------------------------------------------------
            System.out.println("\n>>> [9] AT-RISK RULE (attendance < 60% OR grade F)");
            List<ReportModels.AtRiskStudent> atRisk = reportService.getAtRiskStudents();
            long manualAtRisk = enrollments.stream()
                    .filter(e -> e.getAttendancePercentage() < 60.0
                            || "F".equalsIgnoreCase(e.getGrade()))
                    .count();
            System.out.println("  flagged rows: " + atRisk.size() + " (manual " + manualAtRisk + ")");
            atRisk.forEach(row -> System.out.printf("    - %-12s %-20s %6.2f%% grade=%s : %s%n",
                    row.getRollNumber(), row.getStudentName(), row.getAttendancePercentage(),
                    row.getGrade(), row.getRiskReason()));

            assertCondition(atRisk.size() == manualAtRisk,
                    "At-risk row count matches the 60%-or-F rule applied manually");
            boolean riskRuleOk = atRisk.stream().allMatch(row ->
                    row.getAttendancePercentage() < ReportService.AT_RISK_ATTENDANCE_THRESHOLD
                            || "F".equalsIgnoreCase(row.getGrade()));
            assertCondition(riskRuleOk, "Every flagged student genuinely fails the attendance or grade rule");
            boolean sortedByRisk = true;
            for (int i = 1; i < atRisk.size(); i++) {
                if (atRisk.get(i - 1).getAttendancePercentage() > atRisk.get(i).getAttendancePercentage()) {
                    sortedByRisk = false;
                    break;
                }
            }
            assertCondition(sortedByRisk, "At-risk list is sorted by attendance ascending (worst first)");

            // -------------------------------------------------------------
            // 10. Application status counts (groupingBy + counting)
            // -------------------------------------------------------------
            System.out.println("\n>>> [10] APPLICATION STATUS COUNTS (groupingBy + counting)");
            Map<String, Long> statusCounts = reportService.getApplicationStatusCounts();
            statusCounts.forEach((status, count) -> System.out.printf("  %-18s : %d%n", status, count));

            long statusTotal = statusCounts.values().stream().mapToLong(Long::longValue).sum();
            assertCondition(statusTotal == applications.size(),
                    "Status bucket total (" + statusTotal + ") equals applications (" + applications.size() + ")");
            assertCondition(statusCounts.size() == ApplicationStatus.values().length,
                    "All " + ApplicationStatus.values().length + " application statuses are present as buckets");

            Map<String, Long> manualStatus = new HashMap<>();
            for (Application application : applications) {
                manualStatus.merge(application.getStatus().name(), 1L, Long::sum);
            }
            boolean statusMatch = manualStatus.entrySet().stream()
                    .allMatch(entry -> statusCounts.getOrDefault(entry.getKey(), 0L).equals(entry.getValue()));
            assertCondition(statusMatch, "Each status bucket matches an independent loop count");
            assertCondition(statusCounts.getOrDefault("OFFERED", 0L) == reportService.getOfferedCount(),
                    "OFFERED bucket equals getOfferedCount() = " + reportService.getOfferedCount());

            // -------------------------------------------------------------
            // 11. Placement eligibility reuses PlacementService rules
            // -------------------------------------------------------------
            System.out.println("\n>>> [11] ELIGIBLE CANDIDATES (shared PlacementService rules)");
            boolean eligibilityOk = true;
            int totalEligible = 0;

            for (PlacementDrive drive : drives) {
                List<ReportModels.EligibleCandidate> candidates = reportService.getEligibleCandidates(drive.getDriveId());
                totalEligible += candidates.size();

                List<Student> expected = students.stream()
                        .filter(s -> {
                            try {
                                PlacementService.validateStudentEligibility(drive, s);
                                return true;
                            } catch (EligibilityException e) {
                                return false;
                            }
                        })
                        .sorted(Comparator.comparingDouble(Student::getCgpa).reversed()
                                .thenComparing(Student::getRollNumber))
                        .collect(Collectors.toList());

                boolean driveOk = candidates.size() == expected.size();
                for (int i = 0; driveOk && i < candidates.size(); i++) {
                    driveOk = candidates.get(i).getStudentId() == expected.get(i).getStudentId();
                }
                boolean rulesHold = candidates.stream().allMatch(c -> c.getCgpa() >= drive.getMinCgpaCriteria());
                if (!driveOk || !rulesHold) {
                    eligibilityOk = false;
                }

                System.out.printf("  Drive #%d %-34s cutoff %.2f dept=%-40s eligible=%d%n",
                        drive.getDriveId(), drive.getJobTitle(), drive.getMinCgpaCriteria(),
                        drive.getEligibleDepartment(), candidates.size());
                candidates.forEach(c -> System.out.printf("      %-12s %-22s CGPA %.2f applied=%s%n",
                        c.getRollNumber(), c.getStudentName(), c.getCgpa(), c.isAlreadyApplied()));
            }
            assertCondition(eligibilityOk,
                    "Eligible candidate lists match an independent validateStudentEligibility() pass ("
                            + totalEligible + " candidate row(s) across " + drives.size() + " drive(s))");

            long belowCutoffExcluded = 0L;
            for (PlacementDrive drive : drives) {
                Set<Integer> eligibleIds = reportService.getEligibleCandidates(drive.getDriveId()).stream()
                        .map(ReportModels.EligibleCandidate::getStudentId)
                        .collect(Collectors.toSet());
                belowCutoffExcluded += students.stream()
                        .filter(s -> s.getCgpa() < drive.getMinCgpaCriteria())
                        .filter(s -> eligibleIds.contains(s.getStudentId()))
                        .count();
            }
            assertCondition(belowCutoffExcluded == 0L,
                    "No student below a drive's CGPA cutoff appears as eligible");

            // -------------------------------------------------------------
            // 12. Teacher-scoped analytics stay inside the teacher's classes
            // -------------------------------------------------------------
            System.out.println("\n>>> [12] TEACHER-SCOPED ANALYTICS (class ownership filter)");
            Set<Integer> teacherClassIds = classes.stream()
                    .filter(c -> c.getTeacherId() == 1)
                    .map(ClassEntity::getClassId)
                    .collect(Collectors.toSet());

            if (!teacherClassIds.isEmpty()) {
                ReportModels.TeacherReport teacherReport = reportService.getTeacherReport(1);
                Set<String> ownClassCodes = classes.stream()
                        .filter(c -> teacherClassIds.contains(c.getClassId()))
                        .map(ClassEntity::getClassCode)
                        .collect(Collectors.toSet());

                System.out.printf("  Teacher #1: classes=%d students=%d avgAttendance=%.2f%% atRisk=%d%n",
                        teacherReport.getClassCount(), teacherReport.getStudentCount(),
                        teacherReport.getAverageAttendance(), teacherReport.getAtRiskStudents().size());

                assertCondition(teacherReport.getClassCount() == teacherClassIds.size(),
                        "Teacher #1 report covers " + teacherReport.getClassCount()
                                + " class(es), matching the " + teacherClassIds.size() + " class(es) they own");
                boolean scoped = teacherReport.getClassPerformance().stream()
                        .allMatch(c -> ownClassCodes.contains(c.getClassCode()));
                assertCondition(scoped, "Every class row in the teacher report belongs to that teacher");
                boolean atRiskScoped = teacherReport.getAtRiskStudents().stream()
                        .allMatch(r -> teacherClassIds.contains(r.getClassId()));
                assertCondition(atRiskScoped, "At-risk rows are limited to the teacher's own classes");

                long expectedStudents = enrollments.stream()
                        .filter(e -> teacherClassIds.contains(e.getClassId()))
                        .map(ClassEnrollment::getStudentId)
                        .distinct().count();
                assertCondition(teacherReport.getStudentCount() == expectedStudents,
                        "Teacher student count (" + teacherReport.getStudentCount()
                                + ") equals distinct enrollments in own classes (" + expectedStudents + ")");
            } else {
                assertCondition(true, "Teacher #1 owns no classes in this dataset; scope check trivially holds");
            }

            // -------------------------------------------------------------
            // 13. Student dashboard (own summary + per-drive eligibility)
            // -------------------------------------------------------------
            System.out.println("\n>>> [13] STUDENT SELF-SERVICE DASHBOARD");
            StudentService studentService = new StudentService();
            Student anyStudent = students.get(0);
            ReportModels.StudentDashboard dashboard = reportService.getStudentDashboard(anyStudent.getStudentId());
            StudentService.StudentAcademicSummary summary = dashboard.getAcademicSummary();

            System.out.printf("  %s (%s): CGPA %.2f, courses %d, attendance %.2f%%, quizzes %d%n",
                    summary.getStudentName(), summary.getRollNumber(), summary.getCgpa(),
                    summary.getTotalEnrolledCourses(), summary.getAverageAttendance(),
                    summary.getQuizzesAttempted());

            assertCondition(summary.getStudentId() == anyStudent.getStudentId(),
                    "Dashboard summary belongs to the requested student #" + anyStudent.getStudentId());
            assertCondition(dashboard.getEligibility().size() == drives.size(),
                    "Dashboard lists eligibility for all " + drives.size() + " drive(s)");

            long manualEnrolled = enrollments.stream()
                    .filter(e -> e.getStudentId() == anyStudent.getStudentId()).count();
            assertCondition(summary.getTotalEnrolledCourses() == manualEnrolled,
                    "Enrolled course count " + summary.getTotalEnrolledCourses() + " matches DAO rows " + manualEnrolled);

            boolean eligibilityFlagOk = dashboard.getEligibility().stream().allMatch(entry -> {
                try {
                    PlacementDrive drive = driveDAO.findById(entry.getDriveId()).orElse(null);
                    if (drive == null) {
                        return false;
                    }
                    boolean expected = true;
                    try {
                        PlacementService.validateStudentEligibility(drive, anyStudent);
                    } catch (EligibilityException e) {
                        expected = false;
                    }
                    return expected == entry.isEligible();
                } catch (Exception e) {
                    return false;
                }
            });
            assertCondition(eligibilityFlagOk, "Per-drive eligible flags match validateStudentEligibility() results");

            boolean reasonsPresent = dashboard.getEligibility().stream()
                    .allMatch(entry -> entry.getReason() != null && !entry.getReason().trim().isEmpty());
            assertCondition(reasonsPresent, "Every drive eligibility row carries a human-readable reason");

            // -------------------------------------------------------------
            // 14. Empty dataset safety (no division by zero / NPE)
            // -------------------------------------------------------------
            System.out.println("\n>>> [14] EMPTY DATASET SAFETY");
            ReportModels.CgpaStatistics emptyCgpa = reportService.toCgpaStatistics(new ArrayList<>());
            assertCondition(emptyCgpa.getCount() == 0 && emptyCgpa.getAverage() == 0.0
                            && emptyCgpa.getMin() == null && emptyCgpa.getMax() == null,
                    "Empty CGPA list returns count 0, average 0.0 and null min/max (no division by zero)");

            ReportModels.AttendanceStatistics emptyAttendance =
                    reportService.toAttendanceStatistics(new ArrayList<>());
            assertCondition(emptyAttendance.getEnrollmentCount() == 0
                            && emptyAttendance.getAverageAttendance() == 0.0
                            && emptyAttendance.getBelowThresholdCount() == 0
                            && !Double.isNaN(emptyAttendance.getAverageAttendance()),
                    "Empty attendance list returns 0.00 average and no NaN");

            List<Student> noMatch = reportService.filterStudents("Department That Does Not Exist", 8);
            assertCondition(noMatch.isEmpty(), "Filter for a non-existent department returns an empty list, not an error");

            ReportModels.AcademicReport emptyReport =
                    reportService.getAcademicReport("Department That Does Not Exist", null);
            assertCondition(emptyReport.getTotalStudents() == 0
                            && emptyReport.getTopStudents().isEmpty()
                            && emptyReport.getDepartmentStats().isEmpty()
                            && emptyReport.getAtRiskStudents().isEmpty()
                            && emptyReport.getAttendance().getEnrollmentCount() == 0,
                    "Academic report for an empty filter set is fully empty and does not throw");

            int emptyQuizAverages = reportService.getQuizPerformance().stream()
                    .filter(q -> q.getSubmissionCount() == 0)
                    .filter(q -> q.getAverageScore() != 0.0 || q.getHighestScore() != 0.0 || q.getLowestScore() != 0.0)
                    .collect(Collectors.toList()).size();
            assertCondition(emptyQuizAverages == 0,
                    "Quizzes without submissions report 0.00 average/highest/lowest instead of NaN");

            List<ReportModels.EligibleCandidate> noCandidates =
                    reportService.getEligibleCandidates(drives.isEmpty() ? 0 : drives.get(0).getDriveId());
            assertCondition(noCandidates != null, "Eligible candidate query never returns null");

            // -------------------------------------------------------------
            // 15. Aggregate placement snapshot
            // -------------------------------------------------------------
            System.out.println("\n>>> [15] PLACEMENT SNAPSHOT AGGREGATES");
            ReportModels.PlacementReport placement = reportService.getPlacementReport();
            System.out.printf("  drives=%d active=%d applicants=%d avgApplicantCgpa=%.2f offers=%d%n",
                    placement.getTotalDrives(), placement.getActiveDrives(), placement.getApplicantCount(),
                    placement.getAverageApplicantCgpa(), placement.getOfferedCount());

            assertCondition(placement.getTotalDrives() == drives.size(),
                    "Snapshot drive count equals " + drives.size());
            long manualActive = drives.stream()
                    .filter(d -> d.getStatus() == PlacementDrive.DriveStatus.UPCOMING
                            || d.getStatus() == PlacementDrive.DriveStatus.IN_PROGRESS)
                    .count();
            assertCondition(placement.getActiveDrives() == manualActive,
                    "Active (UPCOMING/IN_PROGRESS) drive count = " + manualActive);

            long manualApplicants = applications.stream().map(Application::getStudentId).distinct().count();
            assertCondition(placement.getApplicantCount() == manualApplicants,
                    "Distinct applicant count " + placement.getApplicantCount() + " matches manual " + manualApplicants);

            double manualApplicantAvg;
            if (applications.isEmpty()) {
                manualApplicantAvg = 0.0;
            } else {
                Map<Integer, Student> byId = students.stream()
                        .collect(Collectors.toMap(Student::getStudentId, s -> s, (a, b) -> a));
                double sum = 0.0;
                int counted = 0;
                Set<Integer> seen = new HashSet<>();
                for (Application application : applications) {
                    if (seen.add(application.getStudentId())) {
                        Student s = byId.get(application.getStudentId());
                        if (s != null) {
                            sum += s.getCgpa();
                            counted++;
                        }
                    }
                }
                manualApplicantAvg = counted == 0 ? 0.0 : Math.round((sum / counted) * 100.0) / 100.0;
            }
            assertCondition(Math.abs(placement.getAverageApplicantCgpa() - manualApplicantAvg) < 0.011,
                    String.format("Average applicant CGPA %.2f matches manual %.2f",
                            placement.getAverageApplicantCgpa(), manualApplicantAvg));

            boolean driveStatsOk = placement.getDriveStats().size() == drives.size();
            for (ReportModels.DriveStat stat : placement.getDriveStats()) {
                long expectedApps = applications.stream()
                        .filter(a -> a.getDriveId() == stat.getDriveId()).count();
                boolean match = stat.getApplicationCount() == expectedApps;
                if (!match) {
                    driveStatsOk = false;
                }
                System.out.printf("  Drive #%d %-30s apps=%d offers=%d%n",
                        stat.getDriveId(), stat.getCompanyName(), stat.getApplicationCount(), stat.getOfferedCount());
            }
            assertCondition(driveStatsOk, "Per-drive application counts match manual counting");

            System.out.println("\n  NOTE: statistics above are computed by Java Streams over live MySQL rows;");
            System.out.println("        no SQL GROUP BY aggregation and no frontend computation is involved.");

        } catch (Exception e) {
            System.err.println("  [FAIL] Milestone 6 suite threw: " + e.getClass().getSimpleName()
                    + ": " + e.getMessage());
            testsRun++;
            e.printStackTrace();
        }

        System.out.println("\n================================================================================");
        System.out.printf("MILESTONE 6 SUMMARY: Total Checks: %d | Passed: %d | Failed: %d%n",
                testsRun, testsPassed, (testsRun - testsPassed));
        System.out.println(testsRun == testsPassed
                ? "RESULT: MILESTONE 6 (LAMBDA + STREAM API) VERIFICATION PASSED!"
                : "RESULT: MILESTONE 6 VERIFICATION ENCOUNTERED FAILURES.");
        System.out.println("================================================================================");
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
