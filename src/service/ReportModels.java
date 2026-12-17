package service;

import model.Student;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Result objects returned by ReportService. Kept in one file so the analytics
 * contract is easy to read during viva.
 */
public final class ReportModels {

    private ReportModels() {
    }

    /** Total, average, minimum and maximum CGPA (min/max null when no records). */
    public static class CgpaStatistics {
        private final int count;
        private final double average;
        private final Double min;
        private final Double max;

        public CgpaStatistics(int count, double average, Double min, Double max) {
            this.count = count;
            this.average = average;
            this.min = min;
            this.max = max;
        }

        public int getCount() { return count; }
        public double getAverage() { return average; }
        public Double getMin() { return min; }
        public Double getMax() { return max; }

        @Override
        public String toString() {
            return String.format("CGPA[count=%d, avg=%.2f, min=%s, max=%s]", count, average, min, max);
        }
    }

    /** Department-wise distribution and average CGPA. */
    public static class DepartmentStat {
        private final String department;
        private final long studentCount;
        private final double averageCgpa;

        public DepartmentStat(String department, long studentCount, double averageCgpa) {
            this.department = department;
            this.studentCount = studentCount;
            this.averageCgpa = averageCgpa;
        }

        public String getDepartment() { return department; }
        public long getStudentCount() { return studentCount; }
        public double getAverageCgpa() { return averageCgpa; }

        @Override
        public String toString() {
            return String.format("Dept[%s: students=%d, avgCgpa=%.2f]", department, studentCount, averageCgpa);
        }
    }

    /** Attendance statistics derived from CLASS_ENROLLMENT records. */
    public static class AttendanceStatistics {
        private final int enrollmentCount;
        private final double averageAttendance;
        private final double minAttendance;
        private final double maxAttendance;
        private final int belowThresholdCount;
        private final double threshold;

        public AttendanceStatistics(int enrollmentCount, double averageAttendance, double minAttendance,
                                    double maxAttendance, int belowThresholdCount, double threshold) {
            this.enrollmentCount = enrollmentCount;
            this.averageAttendance = averageAttendance;
            this.minAttendance = minAttendance;
            this.maxAttendance = maxAttendance;
            this.belowThresholdCount = belowThresholdCount;
            this.threshold = threshold;
        }

        public int getEnrollmentCount() { return enrollmentCount; }
        public double getAverageAttendance() { return averageAttendance; }
        public double getMinAttendance() { return minAttendance; }
        public double getMaxAttendance() { return maxAttendance; }
        public int getBelowThresholdCount() { return belowThresholdCount; }
        public double getThreshold() { return threshold; }
    }

    /** One at-risk student row (existing 60% / failing-grade academic rule). */
    public static class AtRiskStudent {
        private final int studentId;
        private final String rollNumber;
        private final String studentName;
        private final String department;
        private final int classId;
        private final String classCode;
        private final double attendancePercentage;
        private final String grade;
        private final String riskReason;

        public AtRiskStudent(int studentId, String rollNumber, String studentName, String department,
                             int classId, String classCode, double attendancePercentage,
                             String grade, String riskReason) {
            this.studentId = studentId;
            this.rollNumber = rollNumber;
            this.studentName = studentName;
            this.department = department;
            this.classId = classId;
            this.classCode = classCode;
            this.attendancePercentage = attendancePercentage;
            this.grade = grade;
            this.riskReason = riskReason;
        }

        public int getStudentId() { return studentId; }
        public String getRollNumber() { return rollNumber; }
        public String getStudentName() { return studentName; }
        public String getDepartment() { return department; }
        public int getClassId() { return classId; }
        public String getClassCode() { return classCode; }
        public double getAttendancePercentage() { return attendancePercentage; }
        public String getGrade() { return grade; }
        public String getRiskReason() { return riskReason; }
    }

    /** Quiz-wise performance statistics. */
    public static class QuizPerformance {
        private final int quizId;
        private final String quizTitle;
        private final int classId;
        private final String classCode;
        private final int totalMarks;
        private final int passingMarks;
        private final int submissionCount;
        private final double averageScore;
        private final double highestScore;
        private final double lowestScore;
        private final long passedCount;

        public QuizPerformance(int quizId, String quizTitle, int classId, String classCode,
                               int totalMarks, int passingMarks, int submissionCount,
                               double averageScore, double highestScore, double lowestScore,
                               long passedCount) {
            this.quizId = quizId;
            this.quizTitle = quizTitle;
            this.classId = classId;
            this.classCode = classCode;
            this.totalMarks = totalMarks;
            this.passingMarks = passingMarks;
            this.submissionCount = submissionCount;
            this.averageScore = averageScore;
            this.highestScore = highestScore;
            this.lowestScore = lowestScore;
            this.passedCount = passedCount;
        }

        public int getQuizId() { return quizId; }
        public String getQuizTitle() { return quizTitle; }
        public int getClassId() { return classId; }
        public String getClassCode() { return classCode; }
        public int getTotalMarks() { return totalMarks; }
        public int getPassingMarks() { return passingMarks; }
        public int getSubmissionCount() { return submissionCount; }
        public double getAverageScore() { return averageScore; }
        public double getHighestScore() { return highestScore; }
        public double getLowestScore() { return lowestScore; }
        public long getPassedCount() { return passedCount; }
    }

    /** Class-wise performance statistics (attendance + quiz average). */
    public static class ClassPerformance {
        private final int classId;
        private final String classCode;
        private final String courseName;
        private final int enrolledCount;
        private final double averageAttendance;
        private final int atRiskCount;
        private final int quizCount;
        private final double averageQuizScore;

        public ClassPerformance(int classId, String classCode, String courseName, int enrolledCount,
                                double averageAttendance, int atRiskCount, int quizCount,
                                double averageQuizScore) {
            this.classId = classId;
            this.classCode = classCode;
            this.courseName = courseName;
            this.enrolledCount = enrolledCount;
            this.averageAttendance = averageAttendance;
            this.atRiskCount = atRiskCount;
            this.quizCount = quizCount;
            this.averageQuizScore = averageQuizScore;
        }

        public int getClassId() { return classId; }
        public String getClassCode() { return classCode; }
        public String getCourseName() { return courseName; }
        public int getEnrolledCount() { return enrolledCount; }
        public double getAverageAttendance() { return averageAttendance; }
        public int getAtRiskCount() { return atRiskCount; }
        public int getQuizCount() { return quizCount; }
        public double getAverageQuizScore() { return averageQuizScore; }
    }

    /** An eligible candidate for a placement drive, ranked by CGPA. */
    public static class EligibleCandidate {
        private final int studentId;
        private final String rollNumber;
        private final String studentName;
        private final String department;
        private final int semester;
        private final double cgpa;
        private final boolean alreadyApplied;

        public EligibleCandidate(int studentId, String rollNumber, String studentName,
                                 String department, int semester, double cgpa, boolean alreadyApplied) {
            this.studentId = studentId;
            this.rollNumber = rollNumber;
            this.studentName = studentName;
            this.department = department;
            this.semester = semester;
            this.cgpa = cgpa;
            this.alreadyApplied = alreadyApplied;
        }

        public int getStudentId() { return studentId; }
        public String getRollNumber() { return rollNumber; }
        public String getStudentName() { return studentName; }
        public String getDepartment() { return department; }
        public int getSemester() { return semester; }
        public double getCgpa() { return cgpa; }
        public boolean isAlreadyApplied() { return alreadyApplied; }
    }

    /** Placement drive summary with offer counts taken from real application statuses. */
    public static class DriveStat {
        private final int driveId;
        private final String jobTitle;
        private final String companyName;
        private final String status;
        private final double packageLpa;
        private final double minCgpaCriteria;
        private final int applicationCount;
        private final long offeredCount;

        public DriveStat(int driveId, String jobTitle, String companyName, String status,
                         double packageLpa, double minCgpaCriteria, int applicationCount,
                         long offeredCount) {
            this.driveId = driveId;
            this.jobTitle = jobTitle;
            this.companyName = companyName;
            this.status = status;
            this.packageLpa = packageLpa;
            this.minCgpaCriteria = minCgpaCriteria;
            this.applicationCount = applicationCount;
            this.offeredCount = offeredCount;
        }

        public int getDriveId() { return driveId; }
        public String getJobTitle() { return jobTitle; }
        public String getCompanyName() { return companyName; }
        public String getStatus() { return status; }
        public double getPackageLpa() { return packageLpa; }
        public double getMinCgpaCriteria() { return minCgpaCriteria; }
        public int getApplicationCount() { return applicationCount; }
        public long getOfferedCount() { return offeredCount; }
    }

    /** Full academic analytics snapshot for dashboards and CSV export. */
    public static class AcademicReport {
        private final int totalStudents;
        private final CgpaStatistics cgpaStatistics;
        private final List<Student> topStudents;
        private final List<String> departments;
        private final List<DepartmentStat> departmentStats;
        private final AttendanceStatistics attendance;
        private final List<AtRiskStudent> atRiskStudents;
        private final List<QuizPerformance> quizPerformance;
        private final List<ClassPerformance> classPerformance;

        public AcademicReport(int totalStudents, CgpaStatistics cgpaStatistics, List<Student> topStudents,
                              List<String> departments, List<DepartmentStat> departmentStats,
                              AttendanceStatistics attendance, List<AtRiskStudent> atRiskStudents,
                              List<QuizPerformance> quizPerformance, List<ClassPerformance> classPerformance) {
            this.totalStudents = totalStudents;
            this.cgpaStatistics = cgpaStatistics;
            this.topStudents = topStudents;
            this.departments = departments;
            this.departmentStats = departmentStats;
            this.attendance = attendance;
            this.atRiskStudents = atRiskStudents;
            this.quizPerformance = quizPerformance;
            this.classPerformance = classPerformance;
        }

        public int getTotalStudents() { return totalStudents; }
        public CgpaStatistics getCgpaStatistics() { return cgpaStatistics; }
        public List<Student> getTopStudents() { return topStudents; }
        public List<String> getDepartments() { return departments; }
        public List<DepartmentStat> getDepartmentStats() { return departmentStats; }
        public AttendanceStatistics getAttendance() { return attendance; }
        public List<AtRiskStudent> getAtRiskStudents() { return atRiskStudents; }
        public List<QuizPerformance> getQuizPerformance() { return quizPerformance; }
        public List<ClassPerformance> getClassPerformance() { return classPerformance; }
    }

    /** Full placement analytics snapshot. */
    public static class PlacementReport {
        private final int totalDrives;
        private final int activeDrives;
        private final Map<String, Long> applicationStatusCounts;
        private final double averageApplicantCgpa;
        private final int applicantCount;
        private final long offeredCount;
        private final List<DriveStat> driveStats;

        public PlacementReport(int totalDrives, int activeDrives, Map<String, Long> applicationStatusCounts,
                               double averageApplicantCgpa, int applicantCount, long offeredCount,
                               List<DriveStat> driveStats) {
            this.totalDrives = totalDrives;
            this.activeDrives = activeDrives;
            this.applicationStatusCounts = new LinkedHashMap<>(applicationStatusCounts);
            this.averageApplicantCgpa = averageApplicantCgpa;
            this.applicantCount = applicantCount;
            this.offeredCount = offeredCount;
            this.driveStats = driveStats;
        }

        public int getTotalDrives() { return totalDrives; }
        public int getActiveDrives() { return activeDrives; }
        public Map<String, Long> getApplicationStatusCounts() { return applicationStatusCounts; }
        public double getAverageApplicantCgpa() { return averageApplicantCgpa; }
        public int getApplicantCount() { return applicantCount; }
        public long getOfferedCount() { return offeredCount; }
        public List<DriveStat> getDriveStats() { return driveStats; }
    }

    /** Teacher-scoped analytics: only the teacher's own classes are included. */
    public static class TeacherReport {
        private final int teacherId;
        private final int classCount;
        private final int studentCount;
        private final double averageAttendance;
        private final List<AtRiskStudent> atRiskStudents;
        private final List<QuizPerformance> quizPerformance;
        private final List<ClassPerformance> classPerformance;
        private final List<StudentPerformanceRow> studentPerformance;

        public TeacherReport(int teacherId, int classCount, int studentCount, double averageAttendance,
                             List<AtRiskStudent> atRiskStudents, List<QuizPerformance> quizPerformance,
                             List<ClassPerformance> classPerformance,
                             List<StudentPerformanceRow> studentPerformance) {
            this.teacherId = teacherId;
            this.classCount = classCount;
            this.studentCount = studentCount;
            this.averageAttendance = averageAttendance;
            this.atRiskStudents = atRiskStudents;
            this.quizPerformance = quizPerformance;
            this.classPerformance = classPerformance;
            this.studentPerformance = studentPerformance;
        }

        public int getTeacherId() { return teacherId; }
        public int getClassCount() { return classCount; }
        public int getStudentCount() { return studentCount; }
        public double getAverageAttendance() { return averageAttendance; }
        public List<AtRiskStudent> getAtRiskStudents() { return atRiskStudents; }
        public List<QuizPerformance> getQuizPerformance() { return quizPerformance; }
        public List<ClassPerformance> getClassPerformance() { return classPerformance; }
        public List<StudentPerformanceRow> getStudentPerformance() { return studentPerformance; }
    }

    /** One student's attendance and grade inside a teacher-owned class. */
    public static class StudentPerformanceRow {
        private final int studentId;
        private final String rollNumber;
        private final String studentName;
        private final String classCode;
        private final double attendancePercentage;
        private final String grade;

        public StudentPerformanceRow(int studentId, String rollNumber, String studentName,
                                     String classCode, double attendancePercentage, String grade) {
            this.studentId = studentId;
            this.rollNumber = rollNumber;
            this.studentName = studentName;
            this.classCode = classCode;
            this.attendancePercentage = attendancePercentage;
            this.grade = grade;
        }

        public int getStudentId() { return studentId; }
        public String getRollNumber() { return rollNumber; }
        public String getStudentName() { return studentName; }
        public String getClassCode() { return classCode; }
        public double getAttendancePercentage() { return attendancePercentage; }
        public String getGrade() { return grade; }
    }

    /** Whether the logged-in student can apply to a given drive, with the reason. */
    public static class DriveEligibility {
        private final int driveId;
        private final String jobTitle;
        private final double packageLpa;
        private final double minCgpaCriteria;
        private final String driveStatus;
        private final boolean eligible;
        private final String reason;

        public DriveEligibility(int driveId, String jobTitle, double packageLpa, double minCgpaCriteria,
                                String driveStatus, boolean eligible, String reason) {
            this.driveId = driveId;
            this.jobTitle = jobTitle;
            this.packageLpa = packageLpa;
            this.minCgpaCriteria = minCgpaCriteria;
            this.driveStatus = driveStatus;
            this.eligible = eligible;
            this.reason = reason;
        }

        public int getDriveId() { return driveId; }
        public String getJobTitle() { return jobTitle; }
        public double getPackageLpa() { return packageLpa; }
        public double getMinCgpaCriteria() { return minCgpaCriteria; }
        public String getDriveStatus() { return driveStatus; }
        public boolean isEligible() { return eligible; }
        public String getReason() { return reason; }
    }

    /** Logged-in student's own academic summary and eligibility list. */
    public static class StudentDashboard {
        private final StudentService.StudentAcademicSummary academicSummary;
        private final List<DriveEligibility> eligibility;

        public StudentDashboard(StudentService.StudentAcademicSummary academicSummary,
                                List<DriveEligibility> eligibility) {
            this.academicSummary = academicSummary;
            this.eligibility = eligibility;
        }

        public StudentService.StudentAcademicSummary getAcademicSummary() { return academicSummary; }
        public List<DriveEligibility> getEligibility() { return eligibility; }
    }
}