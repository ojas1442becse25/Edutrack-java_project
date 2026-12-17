package main;

import exception.DuplicateRecordException;
import exception.EligibilityException;
import exception.InvalidDataException;
import exception.RecordNotFoundException;
import model.Application;
import model.ClassEntity;
import model.ClassEnrollment;
import model.ClassResource;
import model.Company;
import model.PlacementDrive;
import model.Quiz;
import model.QuizSubmission;
import model.Student;
import service.ClassService;
import service.PlacementService;
import service.QuizService;
import service.ReportModels;
import service.ReportService;
import service.StudentService;
import service.StudentService.StudentAcademicSummary;
import util.InputValidator;
import util.MenuUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StudentMenu {

    private final StudentService studentService;
    private final ClassService classService;
    private final QuizService quizService;
    private final PlacementService placementService;
    private final InputValidator validator;
    private final ReportService reportService = new ReportService();

    public StudentMenu(StudentService studentService, ClassService classService,
                       QuizService quizService, PlacementService placementService,
                       InputValidator validator) {
        this.studentService = studentService;
        this.classService = classService;
        this.quizService = quizService;
        this.placementService = placementService;
        this.validator = validator;
    }

    public void run() {
        MenuUtils.printHeader("STUDENT SELF-SERVICE PORTAL - LOGIN");
        System.out.println("Seed Quick-Login Hint: 'CS2023001' (Rahul Sharma) or 'CS2023002' (Priya Nair)");

        String roll = validator.readNonEmptyString("Enter your Student Roll Number: ", 30).toUpperCase();
        Student student;
        try {
            student = studentService.getStudentByRollNumber(roll);
        } catch (RecordNotFoundException e) {
            System.out.println(MenuUtils.errorBanner("Student roll number not found in university database."));
            return;
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Database error during login: " + e.getMessage()));
            return;
        }

        System.out.println(MenuUtils.successBanner("Welcome, " + student.getFullName()
                + "! (Semester " + student.getSemester() + " | CGPA: " + String.format("%.2f", student.getCgpa()) + ")"));

        boolean exitMenu = false;
        while (!exitMenu) {
            MenuUtils.printHeader("STUDENT DASHBOARD - " + student.getFullName());
            System.out.println("   1. View My Enrolled Courses & Academic Summary");
            System.out.println("   2. Browse Course Study Materials & Resources");
            System.out.println("   3. View & Attempt Active Course Quizzes");
            System.out.println("   4. Explore Upcoming Campus Placement Drives");
            System.out.println("   5. Placement Eligibility Dashboard (Stream API)");
            System.out.println("   6. Apply for Placement Drive (Thread-Safe Slot Allocation)");
            System.out.println("   7. Track My Placement Application Statuses");
            System.out.println("   8. Logout / Return to Main Menu");

            int choice = validator.readInt("\nSelect an action [1-8]: ", 1, 8);
            switch (choice) {
                case 1: viewAcademicPerformance(student.getStudentId()); break;
                case 2: browseCourseResources(student.getStudentId()); break;
                case 3: attemptActiveQuizzes(student.getStudentId()); break;
                case 4: viewPlacementDrives(); break;
                case 5: viewEligibilityDashboard(student.getStudentId()); break;
                case 6: applyToPlacementDrive(student); break;
                case 7: trackApplicationStatuses(student.getStudentId()); break;
                case 8: exitMenu = true; break;
            }
        }
    }

    private void viewAcademicPerformance(int studentId) {
        MenuUtils.printSubHeader("MY ACADEMIC PERFORMANCE SUMMARY");
        try {
            StudentAcademicSummary summary = studentService.getAcademicSummary(studentId);
            System.out.println("  Full Name           : " + summary.getStudentName());
            System.out.println("  Roll Number         : " + summary.getRollNumber());
            System.out.println("  Academic Department : " + summary.getDepartment());
            System.out.println("  Current Semester    : " + summary.getSemester());
            System.out.println("  Current CGPA        : " + String.format("%.2f / 10.00", summary.getCgpa()));
            System.out.println("  Total Courses Taken : " + summary.getTotalEnrolledCourses() + " (Active: " + summary.getActiveCourses() + ")");
            System.out.println("  Overall Attendance  : " + String.format("%.2f%%", summary.getAverageAttendance()));
            System.out.println("  Quizzes Attempted   : " + summary.getQuizzesAttempted() + " (Avg Score: " + String.format("%.2f", summary.getAverageQuizScore()) + ")");

            MenuUtils.printSubHeader("ENROLLED COURSES");
            List<ClassEntity> classes = studentService.getEnrolledClasses(studentId);
            if (classes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No course enrollments found."));
                return;
            }

            Map<Integer, ClassEnrollment> enrollmentMap = new HashMap<>();
            for (ClassEnrollment e : classService.getEnrollmentsByStudent(studentId)) {
                enrollmentMap.put(e.getClassId(), e);
            }

            System.out.printf("%-7s | %-9s | %-32s | %-7s | %-10s | %-5s | %-10s%n",
                    "ClassID", "Code", "Course Title", "Credits", "Attendance", "Grade", "Status");
            MenuUtils.printLine(95);
            for (ClassEntity c : classes) {
                ClassEnrollment en = enrollmentMap.get(c.getClassId());
                System.out.printf("%-7d | %-9s | %-32s | %-7d | %-10s | %-5s | %-10s%n",
                        c.getClassId(),
                        MenuUtils.truncate(c.getClassCode(), 9),
                        MenuUtils.truncate(c.getCourseName(), 32),
                        c.getCredits(),
                        en != null ? String.format("%.2f%%", en.getAttendancePercentage()) : "N/A",
                        en != null ? MenuUtils.safe(en.getGrade(), "-") : "-",
                        en != null ? en.getStatus() : c.getStatus());
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Error fetching academic metrics: " + e.getMessage()));
        }
    }

    private void browseCourseResources(int studentId) {
        MenuUtils.printSubHeader("COURSE STUDY MATERIALS & RESOURCES");
        try {
            List<ClassEntity> classes = studentService.getEnrolledClasses(studentId);
            if (classes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("You are not enrolled in any courses."));
                return;
            }

            boolean anyFound = false;
            System.out.printf("%-9s | %-6s | %-11s | %-30s | %-38s%n",
                    "Course", "ResID", "Type", "Title", "Resource Link");
            MenuUtils.printLine(104);
            for (ClassEntity c : classes) {
                List<ClassResource> resources = classService.getResources(c.getClassId());
                for (ClassResource r : resources) {
                    anyFound = true;
                    System.out.printf("%-9s | %-6d | %-11s | %-30s | %-38s%n",
                            MenuUtils.truncate(c.getClassCode(), 9),
                            r.getResourceId(),
                            r.getResourceType(),
                            MenuUtils.truncate(r.getTitle(), 30),
                            MenuUtils.truncate(r.getResourceUrl(), 38));
                }
            }
            if (!anyFound) {
                System.out.println(MenuUtils.infoBanner("No study materials uploaded in your enrolled courses yet."));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to browse resources: " + e.getMessage()));
        }
    }

    private void attemptActiveQuizzes(int studentId) {
        MenuUtils.printSubHeader("ACTIVE COURSE QUIZZES");
        try {
            List<ClassEntity> classes = studentService.getEnrolledClasses(studentId);
            if (classes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("You must be enrolled in a class to view or attempt quizzes."));
                return;
            }

            Map<Integer, QuizSubmission> submissionsByQuiz = new HashMap<>();
            for (QuizSubmission sub : quizService.getSubmissionsByStudent(studentId)) {
                submissionsByQuiz.put(sub.getQuizId(), sub);
            }

            List<Quiz> availableQuizzes = new ArrayList<>();
            Map<Integer, String> classCodes = new HashMap<>();
            for (ClassEntity c : classes) {
                classCodes.put(c.getClassId(), c.getClassCode());
                availableQuizzes.addAll(quizService.getActiveQuizzesByClass(c.getClassId()));
            }

            if (availableQuizzes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No published quizzes available for your enrolled classes."));
                return;
            }

            System.out.printf("%-6s | %-9s | %-30s | %-6s | %-5s | %-16s | %-20s%n",
                    "QuizID", "Course", "Quiz Title", "Total", "Pass", "Due Date", "Attempt Status");
            MenuUtils.printLine(106);
            for (Quiz q : availableQuizzes) {
                QuizSubmission sub = submissionsByQuiz.get(q.getQuizId());
                String due = q.getDueDate() != null ? q.getDueDate().toString().replace('T', ' ') : "N/A";
                if (due.length() > 16) {
                    due = due.substring(0, 16);
                }
                String attemptText = sub == null
                        ? "NOT ATTEMPTED"
                        : String.format("%.2f (%s)", sub.getScoreObtained(),
                                sub.getScoreObtained() >= q.getPassingMarks() ? "PASS" : "FAIL");
                System.out.printf("%-6d | %-9s | %-30s | %-6d | %-5d | %-16s | %-20s%n",
                        q.getQuizId(),
                        classCodes.getOrDefault(q.getClassId(), "N/A"),
                        MenuUtils.truncate(q.getTitle(), 30),
                        q.getTotalMarks(),
                        q.getPassingMarks(),
                        due,
                        attemptText);
            }

            int quizId = validator.readInt("\nEnter Quiz ID to attempt (0 to return): ", 0, Integer.MAX_VALUE);
            if (quizId == 0) {
                return;
            }

            Quiz quiz = quizService.getQuizById(quizId);
            System.out.println("\n  Quiz Title     : " + quiz.getTitle());
            System.out.println("  Total Marks    : " + quiz.getTotalMarks());
            System.out.println("  Passing Cutoff : " + quiz.getPassingMarks());
            System.out.println("  Submission Due : " + quiz.getDueDate());
            System.out.println("  Status         : " + quiz.getStatus());

            if (validator.readConfirmation("\nDo you wish to submit your answers now?")) {
                double score = validator.readDouble(
                        "Enter your score/marks obtained (0 to " + quiz.getTotalMarks() + "): ",
                        0.0, quiz.getTotalMarks());
                String remarks = validator.readOptionalString("Notes / Remarks", "Submitted via console portal", 255);

                quizService.submitQuiz(quizId, studentId, score, remarks);
                boolean passed = quizService.isPassed(score, quizId);

                System.out.println(MenuUtils.successBanner(String.format(
                        "Quiz submitted! Result: %s (Scored: %.2f / %d | Passing cutoff: %d)",
                        passed ? "PASS (Qualified)" : "FAIL (Below Cutoff)", score, quiz.getTotalMarks(), quiz.getPassingMarks()
                )));
            }
        } catch (EligibilityException | DuplicateRecordException | RecordNotFoundException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Quiz submission failed: " + e.getMessage()));
        }
    }

    private void viewPlacementDrives() {
        MenuUtils.printSubHeader("UPCOMING CAMPUS PLACEMENT DRIVES");
        try {
            List<PlacementDrive> drives = placementService.getActiveDrives();
            if (drives.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No active placement drives currently scheduled."));
                return;
            }

            Map<Integer, String> companyNames = buildCompanyNameMap();
            System.out.printf("%-7s | %-20s | %-26s | %-10s | %-8s | %-11s | %-11s%n",
                    "DriveID", "Company", "Role Title", "Package", "Min CGPA", "Deadline", "Status");
            MenuUtils.printLine(106);
            for (PlacementDrive d : drives) {
                System.out.printf("%-7d | %-20s | %-26s | %-10s | %-8.2f | %-11s | %-11s%n",
                        d.getDriveId(),
                        MenuUtils.truncate(companyNames.getOrDefault(d.getCompanyId(), "N/A"), 20),
                        MenuUtils.truncate(d.getJobTitle(), 26),
                        String.format("%.2f LPA", d.getPackageLpa()),
                        d.getMinCgpaCriteria(),
                        d.getLastDateToApply(),
                        d.getStatus());
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Error loading drives: " + e.getMessage()));
        }
    }

    private void viewEligibilityDashboard(int studentId) {
        MenuUtils.printSubHeader("MY PLACEMENT ELIGIBILITY DASHBOARD (STREAM API)");
        try {
            ReportModels.StudentDashboard dashboard = reportService.getStudentDashboard(studentId);
            StudentAcademicSummary summary = dashboard.getAcademicSummary();

            System.out.printf("  Student: %s (%s) | Dept: %s | Sem: %d | CGPA: %.2f | Avg Att: %.2f%%%n%n",
                    summary.getStudentName(), summary.getRollNumber(), summary.getDepartment(),
                    summary.getSemester(), summary.getCgpa(), summary.getAverageAttendance());

            List<ReportModels.DriveEligibility> items = dashboard.getEligibility();
            if (items.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No placement drives available to evaluate."));
                return;
            }

            System.out.printf("%-7s | %-28s | %-10s | %-8s | %-11s | %-8s | %-34s%n",
                    "DriveID", "Job Title", "Package", "MinCGPA", "DriveStatus", "Eligible", "Details");
            MenuUtils.printLine(119);
            for (ReportModels.DriveEligibility e : items) {
                System.out.printf("%-7d | %-28s | %-10s | %-8.2f | %-11s | %-8s | %-34s%n",
                        e.getDriveId(),
                        MenuUtils.truncate(e.getJobTitle(), 28),
                        String.format("%.2f LPA", e.getPackageLpa()),
                        e.getMinCgpaCriteria(),
                        e.getDriveStatus(),
                        e.isEligible() ? "YES" : "NO",
                        MenuUtils.truncate(e.getReason(), 34));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to compute eligibility dashboard: " + e.getMessage()));
        }
    }

    private void applyToPlacementDrive(Student student) {
        MenuUtils.printSubHeader("APPLY FOR PLACEMENT DRIVE");
        viewPlacementDrives();

        try {
            int driveId = validator.readInt("\nEnter Target Drive ID (0 to cancel): ", 0, Integer.MAX_VALUE);
            if (driveId == 0) {
                return;
            }
            PlacementDrive drive = placementService.getDriveById(driveId);

            System.out.println("\nApplication Criteria:");
            System.out.println("  - Job Title           : " + drive.getJobTitle());
            System.out.println("  - Minimum CGPA Cutoff : " + drive.getMinCgpaCriteria());
            System.out.println("  - Eligible Department : " + drive.getEligibleDepartment());
            System.out.println("  - Last Date to Apply  : " + drive.getLastDateToApply());

            if (validator.readConfirmation("\nConfirm submission of job application?")) {
                Application app = placementService.applyForDrive(driveId, student.getStudentId(), student.getRollNumber());
                System.out.println(MenuUtils.successBanner("Application submitted successfully! App ID #" + app.getApplicationId()));
            }
        } catch (EligibilityException | DuplicateRecordException | RecordNotFoundException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Application failed: " + e.getMessage()));
        }
    }

    private void trackApplicationStatuses(int studentId) {
        MenuUtils.printSubHeader("MY PLACEMENT APPLICATIONS TRACKER");
        try {
            List<Application> apps = placementService.getApplicationsByStudent(studentId);
            if (apps.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("You have not submitted any placement applications yet."));
                return;
            }

            Map<Integer, String> companyNames = buildCompanyNameMap();
            Map<Integer, PlacementDrive> driveMap = new HashMap<>();
            for (PlacementDrive d : placementService.getAllDrives()) {
                driveMap.put(d.getDriveId(), d);
            }

            System.out.printf("%-6s | %-7s | %-18s | %-24s | %-12s | %-15s | %-24s%n",
                    "AppID", "DriveID", "Company", "Job Role", "Applied On", "Status", "Feedback");
            MenuUtils.printLine(118);
            for (Application a : apps) {
                PlacementDrive d = driveMap.get(a.getDriveId());
                String company = d != null ? companyNames.getOrDefault(d.getCompanyId(), "N/A") : "N/A";
                String role = d != null ? d.getJobTitle() : "N/A";
                String appliedDate = a.getApplicationDate() != null ? a.getApplicationDate().toLocalDate().toString() : "N/A";

                System.out.printf("%-6d | %-7d | %-18s | %-24s | %-12s | %-15s | %-24s%n",
                        a.getApplicationId(),
                        a.getDriveId(),
                        MenuUtils.truncate(company, 18),
                        MenuUtils.truncate(role, 24),
                        appliedDate,
                        a.getStatus(),
                        MenuUtils.truncate(MenuUtils.safe(a.getInterviewFeedback(), "Awaiting Screening"), 24));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to retrieve applications: " + e.getMessage()));
        }
    }

    private Map<Integer, String> buildCompanyNameMap() throws Exception {
        Map<Integer, String> map = new HashMap<>();
        for (Company c : placementService.getAllCompanies()) {
            map.put(c.getCompanyId(), c.getCompanyName());
        }
        return map;
    }
}
