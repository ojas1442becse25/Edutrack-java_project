package service;

import dao.ApplicationDAO;
import dao.ClassDAO;
import dao.ClassEnrollmentDAO;
import dao.CompanyDAO;
import dao.PlacementDriveDAO;
import dao.QuizDAO;
import dao.QuizSubmissionDAO;
import dao.StudentDAO;
import dao.TeacherDAO;
import exception.EligibilityException;
import exception.InvalidDataException;
import exception.RecordNotFoundException;
import model.Application;
import model.Application.ApplicationStatus;
import model.ClassEnrollment;
import model.ClassEntity;
import model.Company;
import model.PlacementDrive;
import model.PlacementDrive.DriveStatus;
import model.Quiz;
import model.QuizSubmission;
import model.Student;
import model.Student.StudentStatus;
import service.ReportModels.AcademicReport;
import service.ReportModels.AttendanceStatistics;
import service.ReportModels.AtRiskStudent;
import service.ReportModels.CgpaStatistics;
import service.ReportModels.ClassPerformance;
import service.ReportModels.DepartmentStat;
import service.ReportModels.DriveStat;
import service.ReportModels.EligibleCandidate;
import service.ReportModels.PlacementReport;
import service.ReportModels.QuizPerformance;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Milestone 6 - Lambda expressions and Stream API.
 *
 * <p>Every analytics number is computed in Java from real MySQL records fetched
 * once through the existing DAOs, then processed with the Stream API. No SQL
 * aggregation and no frontend calculations are used for the statistics.</p>
 */
public class ReportService {

    /** Existing academic at-risk rule: attendance below 60% or failing grade F. */
    public static final double AT_RISK_ATTENDANCE_THRESHOLD = 60.0;
    public static final String FAILING_GRADE = "F";
    public static final int DEFAULT_TOP_STUDENTS = 5;

    private final StudentDAO studentDAO;
    private final TeacherDAO teacherDAO;
    private final ClassDAO classDAO;
    private final ClassEnrollmentDAO enrollmentDAO;
    private final QuizDAO quizDAO;
    private final QuizSubmissionDAO submissionDAO;
    private final CompanyDAO companyDAO;
    private final PlacementDriveDAO driveDAO;
    private final ApplicationDAO applicationDAO;
    private final StudentService studentService;

    public ReportService() {
        this.studentDAO = new StudentDAO();
        this.teacherDAO = new TeacherDAO();
        this.classDAO = new ClassDAO();
        this.enrollmentDAO = new ClassEnrollmentDAO();
        this.quizDAO = new QuizDAO();
        this.submissionDAO = new QuizSubmissionDAO();
        this.companyDAO = new CompanyDAO();
        this.driveDAO = new PlacementDriveDAO();
        this.applicationDAO = new ApplicationDAO();
        this.studentService = new StudentService();
    }

    // ------------------------------------------------------------------
    // Academic analytics
    // ------------------------------------------------------------------

    /** Total student count. */
    public int getTotalStudentCount() throws SQLException, InvalidDataException {
        return (int) studentDAO.findAll().stream().count();
    }

    /** Top N students by CGPA (descending), tie-broken by roll number. */
    public List<Student> getTopStudents(int limit) throws SQLException, InvalidDataException {
        int safeLimit = limit > 0 ? limit : DEFAULT_TOP_STUDENTS;
        return studentDAO.findAll().stream()
                .sorted(Comparator.comparingDouble(Student::getCgpa).reversed()
                        .thenComparing(Student::getRollNumber))
                .limit(safeLimit)
                .collect(Collectors.toList());
    }

    /** Students filtered by department and/or semester using a composed Predicate. */
    public List<Student> filterStudents(String department, Integer semester)
            throws SQLException, InvalidDataException {

        Predicate<Student> predicate = student -> true; // identity predicate
        if (department != null && !department.trim().isEmpty()
                && !"ALL".equalsIgnoreCase(department.trim())) {
            String wanted = department.trim();
            predicate = predicate.and(student -> wanted.equalsIgnoreCase(student.getDepartment()));
        }
        if (semester != null && semester > 0) {
            predicate = predicate.and(student -> student.getSemester() == semester);
        }

        final Predicate<Student> finalPredicate = predicate;
        return studentDAO.findAll().stream()
                .filter(finalPredicate)
                .sorted(Comparator.comparing(Student::getRollNumber))
                .collect(Collectors.toList());
    }

    /** Unique, alphabetically sorted department names. */
    public List<String> getUniqueDepartments() throws SQLException, InvalidDataException {
        return studentDAO.findAll().stream()
                .map(Student::getDepartment)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    /** Department -> student count, ordered by department name. */
    public Map<String, Long> getDepartmentWiseStudentCount() throws SQLException, InvalidDataException {
        return studentDAO.findAll().stream()
                .collect(Collectors.groupingBy(
                        Student::getDepartment,
                        TreeMap::new,
                        Collectors.counting()));
    }

    /** Department -> average CGPA, ordered by department name. */
    public Map<String, Double> getDepartmentWiseAverageCgpa() throws SQLException, InvalidDataException {
        return studentDAO.findAll().stream()
                .collect(Collectors.groupingBy(
                        Student::getDepartment,
                        TreeMap::new,
                        Collectors.averagingDouble(Student::getCgpa)));
    }

    /** Combined department count + average CGPA table. */
    public List<DepartmentStat> getDepartmentStatistics() throws SQLException, InvalidDataException {
        List<Student> students = studentDAO.findAll();
        Map<String, Long> counts = students.stream()
                .collect(Collectors.groupingBy(Student::getDepartment, Collectors.counting()));
        Map<String, Double> averages = students.stream()
                .collect(Collectors.groupingBy(Student::getDepartment,
                        Collectors.averagingDouble(Student::getCgpa)));

        return counts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER))
                .map(entry -> new DepartmentStat(
                        entry.getKey(),
                        entry.getValue(),
                        averages.getOrDefault(entry.getKey(), 0.0)))
                .collect(Collectors.toList());
    }

    /** Overall count / average / min / max CGPA using Collectors.summarizingDouble. */
    public CgpaStatistics getCgpaStatistics() throws SQLException, InvalidDataException {
        return toCgpaStatistics(studentDAO.findAll());
    }

    /** Same statistics over an already fetched list (used by reports/tests). */
    public CgpaStatistics toCgpaStatistics(List<Student> students) {
        if (students == null || students.isEmpty()) {
            return new CgpaStatistics(0, 0.0, null, null);
        }
        java.util.DoubleSummaryStatistics summary = students.stream()
                .collect(Collectors.summarizingDouble(Student::getCgpa));
        return new CgpaStatistics(
                (int) summary.getCount(),
                Math.round(summary.getAverage() * 100.0) / 100.0,
                summary.getMin(),
                summary.getMax());
    }

    /** Attendance statistics across all class enrollments. */
    public AttendanceStatistics getAttendanceStatistics() throws SQLException, InvalidDataException {
        return toAttendanceStatistics(enrollmentDAO.findAll());
    }

    public AttendanceStatistics toAttendanceStatistics(List<ClassEnrollment> enrollments) {
        if (enrollments == null || enrollments.isEmpty()) {
            return new AttendanceStatistics(0, 0.0, 0.0, 0.0, 0, AT_RISK_ATTENDANCE_THRESHOLD);
        }
        java.util.DoubleSummaryStatistics summary = enrollments.stream()
                .collect(Collectors.summarizingDouble(ClassEnrollment::getAttendancePercentage));
        long belowThreshold = enrollments.stream()
                .filter(e -> e.getAttendancePercentage() < AT_RISK_ATTENDANCE_THRESHOLD)
                .count();
        return new AttendanceStatistics(
                (int) summary.getCount(),
                Math.round(summary.getAverage() * 100.0) / 100.0,
                summary.getMin(),
                summary.getMax(),
                (int) belowThreshold,
                AT_RISK_ATTENDANCE_THRESHOLD);
    }

    /** At-risk students across all classes using the existing 60% / F grade rule. */
    public List<AtRiskStudent> getAtRiskStudents() throws SQLException, InvalidDataException {
        List<ClassEnrollment> enrollments = enrollmentDAO.findAll();
        List<Student> students = studentDAO.findAll();
        Map<Integer, Student> studentById = students.stream()
                .collect(Collectors.toMap(Student::getStudentId, Function.identity(), (a, b) -> a));
        Map<Integer, ClassEntity> classById = classDAO.findAll().stream()
                .collect(Collectors.toMap(ClassEntity::getClassId, Function.identity(), (a, b) -> a));

        return enrollments.stream()
                .filter(ReportService::isAtRisk)
                .map(enrollment -> toAtRiskStudent(enrollment, studentById, classById))
                .sorted(Comparator.comparingDouble(AtRiskStudent::getAttendancePercentage))
                .collect(Collectors.toList());
    }

    private static boolean isAtRisk(ClassEnrollment enrollment) {
        boolean lowAttendance = enrollment.getAttendancePercentage() < AT_RISK_ATTENDANCE_THRESHOLD;
        boolean failingGrade = enrollment.getGrade() != null
                && FAILING_GRADE.equalsIgnoreCase(enrollment.getGrade());
        return lowAttendance || failingGrade;
    }

    private static AtRiskStudent toAtRiskStudent(ClassEnrollment enrollment,
                                                 Map<Integer, Student> studentById,
                                                 Map<Integer, ClassEntity> classById) {
        Student student = studentById.get(enrollment.getStudentId());
        ClassEntity classEntity = classById.get(enrollment.getClassId());
        boolean lowAttendance = enrollment.getAttendancePercentage() < AT_RISK_ATTENDANCE_THRESHOLD;
        boolean failingGrade = enrollment.getGrade() != null
                && FAILING_GRADE.equalsIgnoreCase(enrollment.getGrade());

        String reason = (lowAttendance && failingGrade)
                ? String.format("Critical: Low Attendance (%.2f%%) AND Failing Grade (F)", enrollment.getAttendancePercentage())
                : lowAttendance
                ? String.format("Warning: Low Attendance (%.2f%% < %.0f%%)", enrollment.getAttendancePercentage(), AT_RISK_ATTENDANCE_THRESHOLD)
                : "Warning: Failing Grade (F)";

        return new AtRiskStudent(
                enrollment.getStudentId(),
                student != null ? student.getRollNumber() : "N/A",
                student != null ? student.getFullName() : "Unknown",
                student != null ? student.getDepartment() : "N/A",
                enrollment.getClassId(),
                classEntity != null ? classEntity.getClassCode() : "N/A",
                enrollment.getAttendancePercentage(),
                enrollment.getGrade(),
                reason);
    }

    /** Quiz-wise performance using one submission fetch grouped by quiz. */
    public List<QuizPerformance> getQuizPerformance() throws SQLException, InvalidDataException {
        List<Quiz> quizzes = quizDAO.findAll();
        List<QuizSubmission> submissions = submissionDAO.findAll();
        Map<Integer, ClassEntity> classById = classDAO.findAll().stream()
                .collect(Collectors.toMap(ClassEntity::getClassId, Function.identity(), (a, b) -> a));

        return buildQuizPerformance(quizzes, submissions, classById);
    }

    private List<QuizPerformance> buildQuizPerformance(List<Quiz> quizzes, List<QuizSubmission> submissions,
                                                       Map<Integer, ClassEntity> classById) {
        Map<Integer, List<QuizSubmission>> submissionsByQuiz = submissions.stream()
                .collect(Collectors.groupingBy(QuizSubmission::getQuizId));

        return quizzes.stream()
                .map(quiz -> {
                    List<QuizSubmission> quizSubmissions = submissionsByQuiz
                            .getOrDefault(quiz.getQuizId(), java.util.Collections.emptyList());
                    java.util.DoubleSummaryStatistics scores = quizSubmissions.stream()
                            .collect(Collectors.summarizingDouble(QuizSubmission::getScoreObtained));
                    long passed = quizSubmissions.stream()
                            .filter(submission -> submission.getScoreObtained() >= quiz.getPassingMarks())
                            .count();
                    ClassEntity classEntity = classById.get(quiz.getClassId());
                    return new QuizPerformance(
                            quiz.getQuizId(),
                            quiz.getTitle(),
                            quiz.getClassId(),
                            classEntity != null ? classEntity.getClassCode() : "N/A",
                            quiz.getTotalMarks(),
                            quiz.getPassingMarks(),
                            quizSubmissions.size(),
                            quizSubmissions.isEmpty() ? 0.0 : round2(scores.getAverage()),
                            quizSubmissions.isEmpty() ? 0.0 : scores.getMax(),
                            quizSubmissions.isEmpty() ? 0.0 : scores.getMin(),
                            passed);
                })
                .sorted(Comparator.comparingInt(QuizPerformance::getQuizId))
                .collect(Collectors.toList());
    }

    /** Class-wise performance (attendance + quiz average + at-risk count). */
    public List<ClassPerformance> getClassPerformance() throws SQLException, InvalidDataException {
        return buildClassPerformance(classDAO.findAll(), enrollmentDAO.findAll(),
                quizDAO.findAll(), submissionDAO.findAll());
    }

    private List<ClassPerformance> buildClassPerformance(List<ClassEntity> classes,
                                                         List<ClassEnrollment> enrollments,
                                                         List<Quiz> quizzes,
                                                         List<QuizSubmission> submissions) {

        Map<Integer, List<ClassEnrollment>> enrollmentsByClass = enrollments.stream()
                .collect(Collectors.groupingBy(ClassEnrollment::getClassId));
        Map<Integer, Integer> classIdByQuiz = quizzes.stream()
                .collect(Collectors.toMap(Quiz::getQuizId, Quiz::getClassId, (a, b) -> a));
        Map<Integer, List<QuizSubmission>> submissionsByClass = submissions.stream()
                .filter(submission -> classIdByQuiz.containsKey(submission.getQuizId()))
                .collect(Collectors.groupingBy(submission -> classIdByQuiz.get(submission.getQuizId())));
        Map<Integer, Long> quizCountByClass = quizzes.stream()
                .collect(Collectors.groupingBy(Quiz::getClassId, Collectors.counting()));

        return classes.stream()
                .map(classEntity -> {
                    List<ClassEnrollment> classEnrollments = enrollmentsByClass
                            .getOrDefault(classEntity.getClassId(), java.util.Collections.emptyList());
                    List<QuizSubmission> classSubmissions = submissionsByClass
                            .getOrDefault(classEntity.getClassId(), java.util.Collections.emptyList());

                    double averageAttendance = classEnrollments.isEmpty() ? 0.0
                            : round2(classEnrollments.stream()
                                    .collect(Collectors.averagingDouble(ClassEnrollment::getAttendancePercentage)));
                    int atRisk = (int) classEnrollments.stream()
                            .filter(ReportService::isAtRisk)
                            .count();
                    double averageQuizScore = classSubmissions.isEmpty() ? 0.0
                            : round2(classSubmissions.stream()
                                    .collect(Collectors.averagingDouble(QuizSubmission::getScoreObtained)));

                    return new ClassPerformance(
                            classEntity.getClassId(),
                            classEntity.getClassCode(),
                            classEntity.getCourseName(),
                            classEnrollments.size(),
                            averageAttendance,
                            atRisk,
                            quizCountByClass.getOrDefault(classEntity.getClassId(), 0L).intValue(),
                            averageQuizScore);
                })
                .sorted(Comparator.comparing(ClassPerformance::getClassCode))
                .collect(Collectors.toList());
    }

    /** Whole academic analytics snapshot used by the dashboard and CSV export. */
    public AcademicReport getAcademicReport(String department, Integer semester)
            throws SQLException, InvalidDataException {

        List<Student> allStudents = studentDAO.findAll();
        List<Student> filtered = filterStudents(department, semester);
        Set<Integer> filteredIds = filtered.stream()
                .map(Student::getStudentId)
                .collect(Collectors.toSet());
        List<ClassEnrollment> enrollments = enrollmentDAO.findAll().stream()
                .filter(enrollment -> filteredIds.contains(enrollment.getStudentId()))
                .collect(Collectors.toList());
        List<Quiz> quizzes = quizDAO.findAll();
        List<QuizSubmission> submissions = submissionDAO.findAll();
        Map<Integer, ClassEntity> classById = classDAO.findAll().stream()
                .collect(Collectors.toMap(ClassEntity::getClassId, Function.identity(), (a, b) -> a));

        List<ClassPerformance> classPerformance = buildClassPerformance(
                new ArrayList<>(classById.values()), enrollmentDAO.findAll(), quizzes, submissions);

        Map<Integer, Student> studentById = allStudents.stream()
                .collect(Collectors.toMap(Student::getStudentId, Function.identity(), (a, b) -> a));

        List<AtRiskStudent> atRisk = enrollments.stream()
                .filter(ReportService::isAtRisk)
                .map(enrollment -> toAtRiskStudent(enrollment, studentById, classById))
                .sorted(Comparator.comparingDouble(AtRiskStudent::getAttendancePercentage))
                .collect(Collectors.toList());

        Map<String, Long> filteredDepartmentCounts = filtered.stream()
                .collect(Collectors.groupingBy(Student::getDepartment, Collectors.counting()));
        Map<String, Double> filteredDepartmentAverages = filtered.stream()
                .collect(Collectors.groupingBy(Student::getDepartment,
                        Collectors.averagingDouble(Student::getCgpa)));
        List<DepartmentStat> filteredDepartmentStats = filteredDepartmentCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER))
                .map(entry -> new DepartmentStat(entry.getKey(), entry.getValue(),
                        round2(filteredDepartmentAverages.getOrDefault(entry.getKey(), 0.0))))
                .collect(Collectors.toList());

        return new AcademicReport(
                filtered.size(),
                toCgpaStatistics(filtered),
                filtered.stream()
                        .sorted(Comparator.comparingDouble(Student::getCgpa).reversed()
                                .thenComparing(Student::getRollNumber))
                        .limit(DEFAULT_TOP_STUDENTS)
                        .collect(Collectors.toList()),
                allStudents.stream().map(Student::getDepartment).distinct()
                        .sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.toList()),
                filteredDepartmentStats,
                toAttendanceStatistics(enrollments),
                atRisk,
                buildQuizPerformance(quizzes, submissions, classById),
                classPerformance);
    }

    // ------------------------------------------------------------------
    // Placement analytics
    // ------------------------------------------------------------------

    /** Eligible candidates for a drive, reusing PlacementService eligibility rules. */
    public List<EligibleCandidate> getEligibleCandidates(int driveId)
            throws SQLException, InvalidDataException, RecordNotFoundException {

        Optional<PlacementDrive> driveOptional = driveDAO.findById(driveId);
        if (!driveOptional.isPresent()) {
            throw new RecordNotFoundException("Placement drive with ID #" + driveId + " does not exist.");
        }
        PlacementDrive drive = driveOptional.get();

        List<Student> students = studentDAO.findAll();
        Set<Integer> applicantIds = applicationDAO.findByDriveId(driveId).stream()
                .map(Application::getStudentId)
                .collect(Collectors.toSet());

        return students.stream()
                .filter(student -> isEligible(drive, student))
                .sorted(Comparator.comparingDouble(Student::getCgpa).reversed()
                        .thenComparing(Student::getRollNumber))
                .map(student -> new EligibleCandidate(
                        student.getStudentId(),
                        student.getRollNumber(),
                        student.getFullName(),
                        student.getDepartment(),
                        student.getSemester(),
                        student.getCgpa(),
                        applicantIds.contains(student.getStudentId())))
                .collect(Collectors.toList());
    }

    /** Returns true when the student satisfies the shared placement rules. */
    private static boolean isEligible(PlacementDrive drive, Student student) {
        try {
            PlacementService.validateStudentEligibility(drive, student);
            return true;
        } catch (EligibilityException e) {
            return false;
        }
    }

    /** Human-readable eligibility reason (used by the student dashboard). */
    public static String eligibilityReason(PlacementDrive drive, Student student) {
        try {
            PlacementService.validateStudentEligibility(drive, student);
            return "Eligible";
        } catch (EligibilityException e) {
            return e.getMessage();
        }
    }

    /** Application counts grouped by the existing application status enum. */
    public Map<String, Long> getApplicationStatusCounts() throws SQLException, InvalidDataException {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            counts.put(status.name(), 0L);
        }
        Map<String, Long> observed = applicationDAO.findAll().stream()
                .collect(Collectors.groupingBy(
                        application -> application.getStatus().name(),
                        Collectors.counting()));
        counts.putAll(observed);
        return counts;
    }

    /** Average CGPA of students who actually applied, computed without N+1 queries. */
    public double getAverageApplicantCgpa() throws SQLException, InvalidDataException {
        List<Application> applications = applicationDAO.findAll();
        if (applications.isEmpty()) {
            return 0.0;
        }
        Map<Integer, Student> studentById = studentDAO.findAll().stream()
                .collect(Collectors.toMap(Student::getStudentId, Function.identity(), (a, b) -> a));

        double average = applications.stream()
                .map(Application::getStudentId)
                .distinct()
                .map(studentById::get)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.averagingDouble(Student::getCgpa));
        return round2(average);
    }

    public int getApplicantCount() throws SQLException, InvalidDataException {
        return (int) applicationDAO.findAll().stream()
                .map(Application::getStudentId)
                .distinct()
                .count();
    }

    public long getOfferedCount() throws SQLException, InvalidDataException {
        return applicationDAO.findAll().stream()
                .filter(application -> application.getStatus() == ApplicationStatus.OFFERED)
                .count();
    }

    public int getTotalDriveCount() throws SQLException, InvalidDataException {
        return driveDAO.findAll().size();
    }

    public int getActiveDriveCount() throws SQLException, InvalidDataException {
        return (int) driveDAO.findAll().stream()
                .filter(drive -> drive.getStatus() == DriveStatus.UPCOMING
                        || drive.getStatus() == DriveStatus.IN_PROGRESS)
                .count();
    }

    /** Drive-wise application and offer statistics. */
    public List<DriveStat> getDriveStatistics() throws SQLException, InvalidDataException {
        List<PlacementDrive> drives = driveDAO.findAll();
        Map<Integer, Company> companyById = companyDAO.findAll().stream()
                .collect(Collectors.toMap(Company::getCompanyId, Function.identity(), (a, b) -> a));
        Map<Integer, List<Application>> applicationsByDrive = applicationDAO.findAll().stream()
                .collect(Collectors.groupingBy(Application::getDriveId));

        return drives.stream()
                .map(drive -> {
                    List<Application> driveApplications = applicationsByDrive
                            .getOrDefault(drive.getDriveId(), java.util.Collections.emptyList());
                    long offered = driveApplications.stream()
                            .filter(application -> application.getStatus() == ApplicationStatus.OFFERED)
                            .count();
                    Company company = companyById.get(drive.getCompanyId());
                    return new DriveStat(
                            drive.getDriveId(),
                            drive.getJobTitle(),
                            company != null ? company.getCompanyName() : "N/A",
                            drive.getStatus().name(),
                            drive.getPackageLpa(),
                            drive.getMinCgpaCriteria(),
                            driveApplications.size(),
                            offered);
                })
                .sorted(Comparator.comparingInt(DriveStat::getDriveId))
                .collect(Collectors.toList());
    }

    /** Whole placement analytics snapshot. */
    public PlacementReport getPlacementReport() throws SQLException, InvalidDataException {
        List<PlacementDrive> drives = driveDAO.findAll();
        return new PlacementReport(
                drives.size(),
                (int) drives.stream()
                        .filter(drive -> drive.getStatus() == DriveStatus.UPCOMING
                                || drive.getStatus() == DriveStatus.IN_PROGRESS)
                        .count(),
                getApplicationStatusCounts(),
                getAverageApplicantCgpa(),
                getApplicantCount(),
                getOfferedCount(),
                getDriveStatistics());
    }

    // ------------------------------------------------------------------
    // Teacher and student scoped analytics
    // ------------------------------------------------------------------

    /** Teacher analytics limited to the teacher's own assigned classes. */
    public ReportModels.TeacherReport getTeacherReport(int teacherId)
            throws SQLException, InvalidDataException, RecordNotFoundException {

        if (!teacherDAO.findById(teacherId).isPresent()) {
            throw new RecordNotFoundException("Teacher with ID #" + teacherId + " does not exist.");
        }

        List<ClassEntity> classes = classDAO.findClassesByTeacherId(teacherId);
        Set<Integer> classIds = classes.stream()
                .map(ClassEntity::getClassId)
                .collect(Collectors.toSet());

        List<ClassEnrollment> enrollments = enrollmentDAO.findAll().stream()
                .filter(enrollment -> classIds.contains(enrollment.getClassId()))
                .collect(Collectors.toList());
        List<Quiz> quizzes = quizDAO.findAll().stream()
                .filter(quiz -> classIds.contains(quiz.getClassId()))
                .collect(Collectors.toList());
        List<QuizSubmission> submissions = submissionDAO.findAll().stream()
                .filter(submission -> quizzes.stream()
                        .anyMatch(quiz -> quiz.getQuizId().equals(submission.getQuizId())))
                .collect(Collectors.toList());
        List<Student> students = studentDAO.findAll();

        Map<Integer, Student> studentById = students.stream()
                .collect(Collectors.toMap(Student::getStudentId, Function.identity(), (a, b) -> a));
        Map<Integer, ClassEntity> classById = classes.stream()
                .collect(Collectors.toMap(ClassEntity::getClassId, Function.identity(), (a, b) -> a));

        List<AtRiskStudent> atRisk = enrollments.stream()
                .filter(ReportService::isAtRisk)
                .map(enrollment -> toAtRiskStudent(enrollment, studentById, classById))
                .sorted(Comparator.comparingDouble(AtRiskStudent::getAttendancePercentage))
                .collect(Collectors.toList());

        return new ReportModels.TeacherReport(
                teacherId,
                classes.size(),
                (int) enrollments.stream().map(ClassEnrollment::getStudentId).distinct().count(),
                enrollments.isEmpty() ? 0.0 : round2(enrollments.stream()
                        .collect(Collectors.averagingDouble(ClassEnrollment::getAttendancePercentage))),
                atRisk,
                buildQuizPerformance(quizzes, submissions, classById),
                buildClassPerformance(classes, enrollments, quizzes, submissions),
                enrollments.stream()
                        .filter(enrollment -> enrollment.getGrade() != null)
                        .map(enrollment -> {
                            Student student = studentById.get(enrollment.getStudentId());
                            ClassEntity classEntity = classById.get(enrollment.getClassId());
                            return new ReportModels.StudentPerformanceRow(
                                    enrollment.getStudentId(),
                                    student != null ? student.getRollNumber() : "N/A",
                                    student != null ? student.getFullName() : "Unknown",
                                    classEntity != null ? classEntity.getClassCode() : "N/A",
                                    enrollment.getAttendancePercentage(),
                                    enrollment.getGrade());
                        })
                        .sorted(Comparator.comparing(ReportModels.StudentPerformanceRow::getStudentName))
                        .collect(Collectors.toList()));
    }

    /** Logged-in student's own academic summary plus per-drive placement eligibility. */
    public ReportModels.StudentDashboard getStudentDashboard(int studentId)
            throws SQLException, InvalidDataException, RecordNotFoundException {

        Student student = studentService.getStudentById(studentId);

        List<ReportModels.DriveEligibility> eligibility = driveDAO.findAll().stream()
                .map(drive -> new ReportModels.DriveEligibility(
                        drive.getDriveId(),
                        drive.getJobTitle(),
                        drive.getPackageLpa(),
                        drive.getMinCgpaCriteria(),
                        drive.getStatus().name(),
                        isEligible(drive, student),
                        eligibilityReason(drive, student)))
                .sorted(Comparator.comparingInt(ReportModels.DriveEligibility::getDriveId))
                .collect(Collectors.toList());

        return new ReportModels.StudentDashboard(
                studentService.getAcademicSummary(studentId),
                eligibility);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
