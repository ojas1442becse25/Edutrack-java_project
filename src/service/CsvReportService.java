package service;

import exception.InvalidDataException;
import exception.RecordNotFoundException;
import dao.ApplicationDAO;
import dao.ClassDAO;
import dao.ClassEnrollmentDAO;
import model.Application;
import model.ClassEntity;
import model.ClassEnrollment;
import model.Student;
import service.ReportModels.AtRiskStudent;
import service.ReportModels.ClassPerformance;
import service.ReportModels.DepartmentStat;
import service.ReportModels.DriveStat;
import service.ReportModels.EligibleCandidate;
import service.ReportModels.QuizPerformance;
import util.CsvExporter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Milestone 7 - CSV export built on the generic CsvExporter.
 *
 * <p>All seven report types share one generic writer and one escaping
 * implementation. Each export is produced on the Java backend from real
 * database records.</p>
 */
public class CsvReportService {

    private final ReportService reportService;
    private final StudentService studentService;
    private final ApplicationDAO applicationDAO = new ApplicationDAO();

    public CsvReportService() {
        this.reportService = new ReportService();
        this.studentService = new StudentService();
    }

    public CsvReportService(ReportService reportService, StudentService studentService) {
        this.reportService = reportService != null ? reportService : new ReportService();
        this.studentService = studentService != null ? studentService : new StudentService();
    }

    // ------------------------------------------------------------------
    // Column definitions (reused by both file export and HTTP download)
    // ------------------------------------------------------------------

    private static CsvExporter<Student> studentExporter() {
        return new CsvExporter<Student>()
                .addColumn("student_id", s -> text(s.getStudentId()))
                .addColumn("roll_number", Student::getRollNumber)
                .addColumn("first_name", Student::getFirstName)
                .addColumn("last_name", Student::getLastName)
                .addColumn("email", Student::getEmail)
                .addColumn("phone", s -> text(s.getPhone()))
                .addColumn("department", Student::getDepartment)
                .addColumn("semester", s -> text(s.getSemester()))
                .addColumn("cgpa", s -> String.format("%.2f", s.getCgpa()))
                .addColumn("enrollment_year", s -> text(s.getEnrollmentYear()))
                .addColumn("status", s -> text(s.getStatus()));
    }

    private static CsvExporter<DepartmentStat> departmentExporter() {
        return new CsvExporter<DepartmentStat>()
                .addColumn("department", DepartmentStat::getDepartment)
                .addColumn("student_count", d -> text(d.getStudentCount()))
                .addColumn("average_cgpa", d -> String.format("%.2f", d.getAverageCgpa()));
    }

    private static CsvExporter<AtRiskStudent> atRiskExporter() {
        return new CsvExporter<AtRiskStudent>()
                .addColumn("student_id", a -> text(a.getStudentId()))
                .addColumn("roll_number", AtRiskStudent::getRollNumber)
                .addColumn("student_name", AtRiskStudent::getStudentName)
                .addColumn("department", AtRiskStudent::getDepartment)
                .addColumn("class_code", AtRiskStudent::getClassCode)
                .addColumn("attendance_percentage", a -> String.format("%.2f", a.getAttendancePercentage()))
                .addColumn("grade", a -> text(a.getGrade()))
                .addColumn("risk_reason", AtRiskStudent::getRiskReason);
    }

    private static CsvExporter<QuizPerformance> quizExporter() {
        return new CsvExporter<QuizPerformance>()
                .addColumn("quiz_id", q -> text(q.getQuizId()))
                .addColumn("class_code", QuizPerformance::getClassCode)
                .addColumn("quiz_title", QuizPerformance::getQuizTitle)
                .addColumn("total_marks", q -> text(q.getTotalMarks()))
                .addColumn("passing_marks", q -> text(q.getPassingMarks()))
                .addColumn("submission_count", q -> text(q.getSubmissionCount()))
                .addColumn("average_score", q -> String.format("%.2f", q.getAverageScore()))
                .addColumn("highest_score", q -> String.format("%.2f", q.getHighestScore()))
                .addColumn("lowest_score", q -> String.format("%.2f", q.getLowestScore()))
                .addColumn("passed_count", q -> text(q.getPassedCount()));
    }

    private static CsvExporter<EligibleCandidate> candidateExporter() {
        return new CsvExporter<EligibleCandidate>()
                .addColumn("student_id", c -> text(c.getStudentId()))
                .addColumn("roll_number", EligibleCandidate::getRollNumber)
                .addColumn("student_name", EligibleCandidate::getStudentName)
                .addColumn("department", EligibleCandidate::getDepartment)
                .addColumn("semester", c -> text(c.getSemester()))
                .addColumn("cgpa", c -> String.format("%.2f", c.getCgpa()))
                .addColumn("already_applied", c -> String.valueOf(c.isAlreadyApplied()));
    }

    private static CsvExporter<DriveStat> driveExporter() {
        return new CsvExporter<DriveStat>()
                .addColumn("drive_id", d -> text(d.getDriveId()))
                .addColumn("company", DriveStat::getCompanyName)
                .addColumn("job_title", DriveStat::getJobTitle)
                .addColumn("status", DriveStat::getStatus)
                .addColumn("package_lpa", d -> String.format("%.2f", d.getPackageLpa()))
                .addColumn("min_cgpa", d -> String.format("%.2f", d.getMinCgpaCriteria()))
                .addColumn("application_count", d -> text(d.getApplicationCount()))
                .addColumn("offered_count", d -> text(d.getOfferedCount()));
    }

    private static CsvExporter<ClassPerformance> classPerformanceExporter() {
        return new CsvExporter<ClassPerformance>()
                .addColumn("class_id", c -> text(c.getClassId()))
                .addColumn("class_code", ClassPerformance::getClassCode)
                .addColumn("course_name", ClassPerformance::getCourseName)
                .addColumn("enrolled_count", c -> text(c.getEnrolledCount()))
                .addColumn("average_attendance", c -> String.format("%.2f", c.getAverageAttendance()))
                .addColumn("at_risk_count", c -> text(c.getAtRiskCount()))
                .addColumn("quiz_count", c -> text(c.getQuizCount()))
                .addColumn("average_quiz_score", c -> String.format("%.2f", c.getAverageQuizScore()));
    }

    // ------------------------------------------------------------------
    // Report export methods
    // ------------------------------------------------------------------

    /** Full student master report (respects optional department/semester filters). */
    public String exportStudents(String department, Integer semester)
            throws SQLException, InvalidDataException, IOException {
        List<Student> students = reportService.filterStudents(department, semester);
        return write(studentExporter(), students);
    }

    /** Academic performance report: one row per student with CGPA and department stats. */
    public String exportAcademicPerformance()
            throws SQLException, InvalidDataException, IOException {
        List<Student> students = studentService.getAllStudents();
        double averageCgpa = reportService.toCgpaStatistics(students).getAverage();
        CsvExporter<Student> exporter = new CsvExporter<Student>()
                .addColumn("roll_number", Student::getRollNumber)
                .addColumn("student_name", Student::getFullName)
                .addColumn("department", Student::getDepartment)
                .addColumn("semester", s -> text(s.getSemester()))
                .addColumn("cgpa", s -> String.format("%.2f", s.getCgpa()))
                .addColumn("enrollment_year", s -> text(s.getEnrollmentYear()))
                .addColumn("status", s -> text(s.getStatus()))
                .addColumn("above_average", s -> booleanText(s.getCgpa() >= averageCgpa));
        return write(exporter, students);
    }

    public String exportDepartmentAnalytics() throws SQLException, InvalidDataException, IOException {
        return write(departmentExporter(), reportService.getDepartmentStatistics());
    }

    public String exportAttendanceReport() throws SQLException, InvalidDataException, IOException {
        List<ClassEnrollment> enrollments = new ClassEnrollmentDAO().findAll();

        Map<Integer, Student> studentById = studentService.getAllStudents().stream()
                .collect(Collectors.toMap(Student::getStudentId, Function.identity(), (a, b) -> a));
        Map<Integer, ClassEntity> classById = new ClassDAO().findAll().stream()
                .collect(Collectors.toMap(ClassEntity::getClassId, Function.identity(), (a, b) -> a));

        CsvExporter<ClassEnrollment> exporter = new CsvExporter<ClassEnrollment>()
                .addColumn("enrollment_id", e -> text(e.getEnrollmentId()))
                .addColumn("roll_number", e -> studentLabel(e.getStudentId(), studentById, true))
                .addColumn("student_name", e -> studentLabel(e.getStudentId(), studentById, false))
                .addColumn("class_code", e -> {
                    ClassEntity c = classById.get(e.getClassId());
                    return c != null ? c.getClassCode() : "N/A";
                })
                .addColumn("attendance_percentage", e -> String.format("%.2f", e.getAttendancePercentage()))
                .addColumn("grade", e -> text(e.getGrade()))
                .addColumn("status", e -> text(e.getStatus()));

        return write(exporter, enrollments);
    }

    public String exportAtRiskStudents() throws SQLException, InvalidDataException, IOException {
        return write(atRiskExporter(), reportService.getAtRiskStudents());
    }

    public String exportQuizPerformance() throws SQLException, InvalidDataException, IOException {
        return write(quizExporter(), reportService.getQuizPerformance());
    }

    /** Placement application report, optionally limited to one drive. */
    public String exportPlacementApplications(Integer driveId)
            throws SQLException, InvalidDataException, RecordNotFoundException, IOException {

        List<Application> applications = driveId != null && driveId > 0
                ? applicationDAO.findByDriveId(driveId)
                : applicationDAO.findAll();

        Map<Integer, Student> studentById = studentService.getAllStudents().stream()
                .collect(Collectors.toMap(Student::getStudentId, Function.identity(), (a, b) -> a));

        CsvExporter<Application> exporter = new CsvExporter<Application>()
                .addColumn("application_id", a -> text(a.getApplicationId()))
                .addColumn("drive_id", a -> text(a.getDriveId()))
                .addColumn("roll_number", a -> studentLabel(a.getStudentId(), studentById, true))
                .addColumn("student_name", a -> studentLabel(a.getStudentId(), studentById, false))
                .addColumn("department", a -> {
                    Student s = studentById.get(a.getStudentId());
                    return s != null ? s.getDepartment() : "N/A";
                })
                .addColumn("status", a -> text(a.getStatus()))
                .addColumn("application_date", a -> text(a.getApplicationDate()))
                .addColumn("interview_feedback", a -> text(a.getInterviewFeedback()));

        return write(exporter, applications);
    }

    private static String studentLabel(int studentId, Map<Integer, Student> studentById, boolean rollNumber) {
        Student student = studentById.get(studentId);
        if (student == null) {
            return "N/A";
        }
        return rollNumber ? student.getRollNumber() : student.getFullName();
    }

    public String exportEligibleCandidates(int driveId)
            throws SQLException, InvalidDataException, RecordNotFoundException, IOException {
        return write(candidateExporter(), reportService.getEligibleCandidates(driveId));
    }

    public String exportPlacementDrives()
            throws SQLException, InvalidDataException, IOException {
        return write(driveExporter(), reportService.getDriveStatistics());
    }

    public String exportClassPerformance()
            throws SQLException, InvalidDataException, IOException {
        return write(classPerformanceExporter(), reportService.getClassPerformance());
    }

    /** Generic dispatcher used by the HTTP API: report key -> CSV text. */
    public String exportByKey(String reportKey, Integer driveId)
            throws SQLException, InvalidDataException, RecordNotFoundException, IOException {

        String key = reportKey == null ? "students" : reportKey.trim().toLowerCase();
        switch (key) {
            case "students": return exportStudents(null, null);
            case "academic": return exportAcademicPerformance();
            case "departments": return exportDepartmentAnalytics();
            case "attendance": return exportAttendanceReport();
            case "at-risk": return exportAtRiskStudents();
            case "quiz": return exportQuizPerformance();
            case "applications": return exportPlacementApplications(driveId);
            case "eligible": return exportEligibleCandidates(driveId == null ? 0 : driveId);
            case "drives": return exportPlacementDrives();
            case "classes": return exportClassPerformance();
            default:
                throw new InvalidDataException("Unknown report type '" + reportKey + "'.");
        }
    }

    /** Writes any mapped record list to CSV text using the generic exporter. */
    public <T> String write(CsvExporter<T> exporter, List<T> records) throws IOException {
        StringWriter stringWriter = new StringWriter();
        BufferedWriter writer = new BufferedWriter(stringWriter);
        exporter.write(records, writer);
        return stringWriter.toString();
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String booleanText(boolean value) {
        return value ? "YES" : "NO";
    }
}
