package main;

import exception.DuplicateRecordException;
import exception.EligibilityException;
import exception.InvalidDataException;
import exception.RecordNotFoundException;
import model.ClassEntity;
import model.ClassEntity.ClassStatus;
import model.ClassEnrollment;
import model.ClassProgressLog;
import model.ClassResource;
import model.ClassResource.ResourceType;
import model.Quiz;
import model.Quiz.QuizStatus;
import model.QuizSubmission;
import model.QuizSubmission.SubmissionStatus;
import model.Student;
import model.Teacher;
import service.ClassService;
import service.ClassService.AtRiskStudentReport;
import service.QuizService;
import service.ReportModels;
import service.ReportService;
import service.StudentService;
import service.TeacherService;
import util.CsvExporter;
import util.InputValidator;
import util.MenuUtils;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TeacherMenu {

    private final TeacherService teacherService;
    private final ClassService classService;
    private final QuizService quizService;
    private final InputValidator validator;
    private final StudentService studentService = new StudentService();
    private final ReportService reportService = new ReportService();

    public TeacherMenu(TeacherService teacherService, ClassService classService,
                       QuizService quizService, InputValidator validator) {
        this.teacherService = teacherService;
        this.classService = classService;
        this.quizService = quizService;
        this.validator = validator;
    }

    public void run() {
        MenuUtils.printHeader("FACULTY & INSTRUCTOR PORTAL - LOGIN");
        System.out.println("Seed Quick-Login Hint: 'alan.turing@edutrack.edu' or 'grace.hopper@edutrack.edu'");

        String email = validator.readEmail("Enter your registered faculty email: ");
        Teacher teacher;
        try {
            teacher = teacherService.getTeacherByEmail(email);
        } catch (RecordNotFoundException e) {
            System.out.println(MenuUtils.errorBanner("Faculty email not found in records. Returning to main menu."));
            return;
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Database error during login: " + e.getMessage()));
            return;
        }

        System.out.println(MenuUtils.successBanner("Welcome, " + teacher.getDesignation() + " " + teacher.getFullName() + "!"));

        boolean exitMenu = false;
        while (!exitMenu) {
            MenuUtils.printHeader("FACULTY DASHBOARD - " + teacher.getFullName());
            System.out.println("   1. View My Assigned Courses & Classes");
            System.out.println("   2. Create New Course Section");
            System.out.println("   3. Manage Enrollments, Attendance & Grades");
            System.out.println("   4. Log & View Daily Teaching Progress");
            System.out.println("   5. Share & View Course Learning Resources");
            System.out.println("   6. Author, Publish & Manage Course Quizzes");
            System.out.println("   7. Review Quiz Submissions & Grade Feedback");
            System.out.println("   8. View Early-Warning At-Risk Students (<60% Attendance / Failing F)");
            System.out.println("   9. My Class Analytics Report (Lambda + Stream API)");
            System.out.println("  10. Export My Class Analytics to CSV");
            System.out.println("  11. Logout / Return to Main Menu");

            int choice = validator.readInt("\nSelect an action [1-11]: ", 1, 11);
            switch (choice) {
                case 1: viewAssignedClasses(teacher.getTeacherId()); break;
                case 2: createCourseSection(teacher.getTeacherId()); break;
                case 3: manageEnrollments(teacher.getTeacherId(), teacher.getEmail()); break;
                case 4: logTeachingProgress(teacher.getTeacherId()); break;
                case 5: shareCourseResource(teacher.getTeacherId()); break;
                case 6: manageQuizzes(teacher.getTeacherId()); break;
                case 7: reviewQuizSubmissions(teacher.getTeacherId()); break;
                case 8: checkAtRiskStudents(teacher.getTeacherId()); break;
                case 9: classAnalytics(teacher.getTeacherId()); break;
                case 10: exportClassAnalytics(teacher.getTeacherId()); break;
                case 11: exitMenu = true; break;
            }
        }
    }

    private void viewAssignedClasses(int teacherId) {
        MenuUtils.printSubHeader("MY ASSIGNED COURSES");
        try {
            List<ClassEntity> classes = teacherService.getAssignedClasses(teacherId);
            if (classes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No courses currently assigned to your profile."));
                return;
            }
            System.out.printf("%-8s | %-10s | %-34s | %-4s | %-7s | %-8s | %-11s%n",
                    "ClassID", "Code", "Course Name", "Sem", "Credits", "Capacity", "Status");
            MenuUtils.printLine(96);
            for (ClassEntity c : classes) {
                System.out.printf("%-8d | %-10s | %-34s | %-4d | %-7d | %-8d | %-11s%n",
                        c.getClassId(),
                        MenuUtils.truncate(c.getClassCode(), 10),
                        MenuUtils.truncate(c.getCourseName(), 34),
                        c.getSemester(),
                        c.getCredits(),
                        c.getMaxCapacity(),
                        c.getStatus());
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to retrieve assigned classes: " + e.getMessage()));
        }
    }

    private void createCourseSection(int teacherId) {
        MenuUtils.printSubHeader("CREATE NEW COURSE SECTION");
        try {
            String code = validator.readNonEmptyString("Course Code (e.g., CS401): ", 30).toUpperCase();
            String name = validator.readNonEmptyString("Course Name: ", 100);
            int sem = validator.readInt("Semester [1-8]: ", 1, 8);
            String year = validator.readNonEmptyString("Academic Year (e.g., 2026-2027): ", 20);
            int credits = validator.readInt("Credits [1-10]: ", 1, 10);
            int capacity = validator.readInt("Max Enrollment Capacity [10-200]: ", 10, 200);

            ClassEntity ce = new ClassEntity(code, name, teacherId, sem, year, credits, capacity, ClassStatus.ONGOING);
            ClassEntity created = classService.createClass(ce);
            System.out.println(MenuUtils.successBanner("Course section created successfully! Class ID: " + created.getClassId()));
        } catch (DuplicateRecordException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Creation failed: " + e.getMessage()));
        }
    }

    private void manageEnrollments(int teacherId, String teacherEmail) {
        MenuUtils.printSubHeader("MANAGE CLASS ENROLLMENTS, ATTENDANCE & GRADES");
        try {
            ClassEntity clazz = selectOwnedClass(teacherId);
            if (clazz == null) {
                return;
            }

            List<ClassEnrollment> enrollments = classService.getEnrollmentsByClass(clazz.getClassId());
            Map<Integer, Student> studentMap = buildStudentMap();

            System.out.println("\nEnrolled Students in " + clazz.getClassCode() + " - " + clazz.getCourseName() + ":");
            if (enrollments.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No students enrolled in this class yet."));
            } else {
                System.out.printf("%-8s | %-11s | %-24s | %-10s | %-6s | %-10s%n",
                        "EnrollID", "Roll No", "Student Name", "Attendance", "Grade", "Status");
                MenuUtils.printLine(82);
                for (ClassEnrollment e : enrollments) {
                    Student s = studentMap.get(e.getStudentId());
                    System.out.printf("%-8d | %-11s | %-24s | %-10s | %-6s | %-10s%n",
                            e.getEnrollmentId(),
                            s != null ? s.getRollNumber() : "#" + e.getStudentId(),
                            MenuUtils.truncate(s != null ? s.getFullName() : "Unknown", 24),
                            String.format("%.2f%%", e.getAttendancePercentage()),
                            MenuUtils.safe(e.getGrade(), "-"),
                            e.getStatus());
                }
            }

            System.out.println("\nActions: 1. Enroll a Student | 2. Update Attendance & Grade | 0. Back");
            int action = validator.readInt("Select [0-2]: ", 0, 2);
            if (action == 1) {
                System.out.println("\nAvailable Students:");
                System.out.printf("%-9s | %-12s | %-24s | %-22s | %-6s%n",
                        "StudentID", "Roll No", "Full Name", "Department", "Sem");
                MenuUtils.printLine(82);
                for (Student s : studentService.getAllStudents()) {
                    System.out.printf("%-9d | %-12s | %-24s | %-22s | %-6d%n",
                            s.getStudentId(),
                            MenuUtils.truncate(s.getRollNumber(), 12),
                            MenuUtils.truncate(s.getFullName(), 24),
                            MenuUtils.truncate(s.getDepartment(), 22),
                            s.getSemester());
                }
                int studentId = validator.readInt("\nEnter Student ID to enroll (0 to cancel): ", 0, Integer.MAX_VALUE);
                if (studentId > 0) {
                    ClassEnrollment created = classService.enrollStudent(clazz.getClassId(), studentId, teacherEmail);
                    System.out.println(MenuUtils.successBanner("Student enrolled! Enrollment ID #" + created.getEnrollmentId()));
                }
            } else if (action == 2) {
                if (enrollments.isEmpty()) {
                    System.out.println(MenuUtils.infoBanner("No enrollments to update."));
                    return;
                }
                int enrollId = validator.readInt("Enter Enrollment ID: ", 1, Integer.MAX_VALUE);
                double attendance = validator.readDouble("Attendance Percentage [0.00 - 100.00]: ", 0.0, 100.0);
                String grade = validator.readOptionalString("Final Grade (A+, A, B+, B, C+, C, D, F, I, or blank)", "", 5);
                if (grade != null && grade.trim().isEmpty()) {
                    grade = null;
                } else if (grade != null) {
                    grade = grade.trim().toUpperCase();
                }
                classService.updateAttendanceAndGrade(enrollId, attendance, grade);
                System.out.println(MenuUtils.successBanner("Attendance & grade updated for Enrollment #" + enrollId + "!"));
            }
        } catch (EligibilityException | DuplicateRecordException | RecordNotFoundException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to manage enrollments: " + e.getMessage()));
        }
    }

    private void logTeachingProgress(int teacherId) {
        MenuUtils.printSubHeader("TEACHING PROGRESS DIARY");
        try {
            ClassEntity clazz = selectOwnedClass(teacherId);
            if (clazz == null) {
                return;
            }

            List<ClassProgressLog> existingLogs = classService.getProgressLogs(clazz.getClassId());
            if (!existingLogs.isEmpty()) {
                System.out.println("\nRecent Logs for " + clazz.getClassCode() + ":");
                System.out.printf("%-6s | %-11s | %-6s | %-34s | %-28s%n",
                        "LogID", "Date", "Hours", "Topic Covered", "Remarks");
                MenuUtils.printLine(95);
                for (ClassProgressLog l : existingLogs) {
                    System.out.printf("%-6d | %-11s | %-6.2f | %-34s | %-28s%n",
                            l.getLogId(),
                            l.getLogDate(),
                            l.getHoursSpent(),
                            MenuUtils.truncate(l.getTopicCovered(), 34),
                            MenuUtils.truncate(MenuUtils.safe(l.getRemarks(), "-"), 28));
                }
            }

            if (validator.readConfirmation("\nAdd a new teaching progress entry?")) {
                LocalDate date = validator.readDate("Date of lecture");
                String topic = validator.readNonEmptyString("Topic Covered: ", 200);
                double hours = validator.readDouble("Lecture/Lab Hours Spent (0.5 to 12.0): ", 0.5, 12.0);
                String remarks = validator.readOptionalString("Remarks / Assignment Given", "Covered syllabus requirements", 255);

                ClassProgressLog log = classService.logProgress(clazz.getClassId(), date, topic, hours, remarks);
                System.out.println(MenuUtils.successBanner("Teaching progress saved successfully (Log ID #" + log.getLogId() + ")"));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to record progress: " + e.getMessage()));
        }
    }

    private void shareCourseResource(int teacherId) {
        MenuUtils.printSubHeader("COURSE MATERIALS & LEARNING RESOURCES");
        try {
            ClassEntity clazz = selectOwnedClass(teacherId);
            if (clazz == null) {
                return;
            }

            List<ClassResource> existing = classService.getResources(clazz.getClassId());
            if (!existing.isEmpty()) {
                System.out.println("\nExisting Resources for " + clazz.getClassCode() + ":");
                System.out.printf("%-6s | %-11s | %-32s | %-36s%n", "ResID", "Type", "Title", "URL");
                MenuUtils.printLine(92);
                for (ClassResource r : existing) {
                    System.out.printf("%-6d | %-11s | %-32s | %-36s%n",
                            r.getResourceId(),
                            r.getResourceType(),
                            MenuUtils.truncate(r.getTitle(), 32),
                            MenuUtils.truncate(r.getResourceUrl(), 36));
                }
            }

            if (validator.readConfirmation("\nUpload a new resource link?")) {
                String title = validator.readNonEmptyString("Resource Title: ", 150);
                System.out.println("Select Resource Type: 1. SYLLABUS, 2. NOTES, 3. ASSIGNMENT, 4. VIDEO, 5. SLIDES, 6. OTHER");
                int typeChoice = validator.readInt("Choice [1-6]: ", 1, 6);
                ResourceType type = ResourceType.values()[typeChoice - 1];
                String url = validator.readNonEmptyString("Document URL / Cloud Link: ", 255);

                ClassResource res = classService.addResource(clazz.getClassId(), title, type, url);
                System.out.println(MenuUtils.successBanner("Course material uploaded successfully (Resource ID #" + res.getResourceId() + ")"));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to upload resource: " + e.getMessage()));
        }
    }

    private void manageQuizzes(int teacherId) {
        MenuUtils.printSubHeader("COURSE QUIZZES MANAGEMENT");
        try {
            ClassEntity clazz = selectOwnedClass(teacherId);
            if (clazz == null) {
                return;
            }

            List<Quiz> quizzes = quizService.getQuizzesByClass(clazz.getClassId());
            if (quizzes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No quizzes authored yet for " + clazz.getClassCode() + "."));
            } else {
                System.out.printf("%n%-6s | %-34s | %-6s | %-5s | %-16s | %-10s%n",
                        "QuizID", "Title", "Total", "Pass", "Due Date", "Status");
                MenuUtils.printLine(88);
                for (Quiz q : quizzes) {
                    String due = q.getDueDate() != null ? q.getDueDate().toString().replace('T', ' ') : "N/A";
                    if (due.length() > 16) {
                        due = due.substring(0, 16);
                    }
                    System.out.printf("%-6d | %-34s | %-6d | %-5d | %-16s | %-10s%n",
                            q.getQuizId(),
                            MenuUtils.truncate(q.getTitle(), 34),
                            q.getTotalMarks(),
                            q.getPassingMarks(),
                            due,
                            q.getStatus());
                }
            }

            System.out.println("\nActions: 1. Author & Publish New Quiz | 2. Publish Quiz | 3. Close Quiz | 0. Back");
            int action = validator.readInt("Select [0-3]: ", 0, 3);
            if (action == 1) {
                String title = validator.readNonEmptyString("Quiz Title: ", 150);
                int total = validator.readInt("Total Marks [5-100]: ", 5, 100);
                int pass = validator.readInt("Passing Cutoff Marks [1-" + total + "]: ", 1, total);
                LocalDateTime due = validator.readDateTime("Submission Due Date & Time");

                Quiz quiz = new Quiz(clazz.getClassId(), title, total, pass, due, QuizStatus.PUBLISHED);
                Quiz created = quizService.createQuiz(quiz);
                System.out.println(MenuUtils.successBanner("Quiz published to students! Quiz ID #" + created.getQuizId()));
            } else if (action == 2 && !quizzes.isEmpty()) {
                int quizId = validator.readInt("Enter Quiz ID to publish: ", 1, Integer.MAX_VALUE);
                quizService.publishQuiz(quizId);
                System.out.println(MenuUtils.successBanner("Quiz #" + quizId + " is now PUBLISHED."));
            } else if (action == 3 && !quizzes.isEmpty()) {
                int quizId = validator.readInt("Enter Quiz ID to close: ", 1, Integer.MAX_VALUE);
                quizService.closeQuiz(quizId);
                System.out.println(MenuUtils.successBanner("Quiz #" + quizId + " is now CLOSED."));
            }
        } catch (RecordNotFoundException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to manage quizzes: " + e.getMessage()));
        }
    }

    private void reviewQuizSubmissions(int teacherId) {
        MenuUtils.printSubHeader("REVIEW & EVALUATE QUIZ SUBMISSIONS");
        try {
            List<ClassEntity> classes = teacherService.getAssignedClasses(teacherId);
            if (classes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No courses assigned to you."));
                return;
            }

            List<Quiz> myQuizzes = new ArrayList<>();
            Map<Integer, String> classCodes = new HashMap<>();
            for (ClassEntity c : classes) {
                classCodes.put(c.getClassId(), c.getClassCode());
                myQuizzes.addAll(quizService.getQuizzesByClass(c.getClassId()));
            }

            if (myQuizzes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No quizzes exist across your classes yet."));
                return;
            }

            System.out.printf("%-6s | %-10s | %-36s | %-6s | %-10s%n",
                    "QuizID", "Class", "Title", "Marks", "Status");
            MenuUtils.printLine(78);
            for (Quiz q : myQuizzes) {
                System.out.printf("%-6d | %-10s | %-36s | %-6d | %-10s%n",
                        q.getQuizId(),
                        classCodes.getOrDefault(q.getClassId(), "N/A"),
                        MenuUtils.truncate(q.getTitle(), 36),
                        q.getTotalMarks(),
                        q.getStatus());
            }

            int quizId = validator.readInt("\nEnter Quiz ID to view submissions (0 to cancel): ", 0, Integer.MAX_VALUE);
            if (quizId == 0) {
                return;
            }

            Quiz quiz = quizService.getQuizById(quizId);
            List<QuizSubmission> submissions = quizService.getSubmissionsByQuiz(quizId);
            if (submissions.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No submissions recorded yet for Quiz #" + quizId + "."));
                return;
            }

            Map<Integer, Student> studentMap = buildStudentMap();
            System.out.printf("%n%-6s | %-11s | %-22s | %-7s | %-10s | %-28s%n",
                    "SubID", "Roll No", "Student Name", "Score", "Status", "Feedback / Remarks");
            MenuUtils.printLine(96);
            for (QuizSubmission s : submissions) {
                Student st = studentMap.get(s.getStudentId());
                System.out.printf("%-6d | %-11s | %-22s | %-7.2f | %-10s | %-28s%n",
                        s.getSubmissionId(),
                        st != null ? st.getRollNumber() : "#" + s.getStudentId(),
                        MenuUtils.truncate(st != null ? st.getFullName() : "Unknown", 22),
                        s.getScoreObtained(),
                        s.getStatus(),
                        MenuUtils.truncate(MenuUtils.safe(s.getRemarks(), "None"), 28));
            }

            if (validator.readConfirmation("\nDo you wish to grade or add feedback to a submission?")) {
                int subId = validator.readInt("Enter Submission ID to evaluate: ", 1, Integer.MAX_VALUE);
                double newScore = validator.readDouble(
                        "Enter Adjusted/Evaluated Score (0.00 to " + quiz.getTotalMarks() + "): ",
                        0.0, quiz.getTotalMarks());
                String feedback = validator.readNonEmptyString("Teacher Feedback Notes: ", 255);
                quizService.evaluateSubmission(subId, newScore, SubmissionStatus.EVALUATED, feedback);
                System.out.println(MenuUtils.successBanner("Evaluation recorded successfully!"));
            }
        } catch (RecordNotFoundException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Error reviewing submissions: " + e.getMessage()));
        }
    }

    private void checkAtRiskStudents(int teacherId) {
        MenuUtils.printSubHeader("EARLY WARNING ENGINE - AT-RISK STUDENTS");
        try {
            ClassEntity clazz = selectOwnedClass(teacherId);
            if (clazz == null) {
                return;
            }

            List<AtRiskStudentReport> reports = classService.getAtRiskStudents(clazz.getClassId());
            if (reports.isEmpty()) {
                System.out.println(MenuUtils.successBanner("Good news! All enrolled students have >=60% attendance and passing grades."));
                return;
            }

            System.out.println(MenuUtils.warningBanner(reports.size() + " student(s) flagged for academic intervention!"));
            System.out.printf("%-11s | %-22s | %-10s | %-6s | %-38s%n",
                    "Roll No", "Student Name", "Attendance", "Grade", "Intervention Reason");
            MenuUtils.printLine(96);
            for (AtRiskStudentReport r : reports) {
                System.out.printf("%-11s | %-22s | %-10s | %-6s | %-38s%n",
                        MenuUtils.truncate(r.getRollNumber(), 11),
                        MenuUtils.truncate(r.getStudentName(), 22),
                        String.format("%.2f%%", r.getAttendancePercentage()),
                        MenuUtils.safe(r.getGrade(), "N/A"),
                        MenuUtils.truncate(r.getRiskReason(), 38));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to run at-risk analysis: " + e.getMessage()));
        }
    }

    private void classAnalytics(int teacherId) {
        MenuUtils.printSubHeader("MY CLASS ANALYTICS (LAMBDA + STREAM API)");
        try {
            ReportModels.TeacherReport report = reportService.getTeacherReport(teacherId);

            System.out.println("  Assigned Classes   : " + report.getClassCount());
            System.out.println("  Enrolled Students  : " + report.getStudentCount());
            System.out.printf("  Average Attendance : %.2f%%%n", report.getAverageAttendance());
            System.out.println("  At-Risk Students   : " + report.getAtRiskStudents().size());

            MenuUtils.printSubHeader("CLASS-WISE SUMMARY");
            if (report.getClassPerformance().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No classes assigned."));
            } else {
                System.out.printf("%-7s | %-10s | %-30s | %-8s | %-10s | %-7s | %-8s%n",
                        "ClassID", "Code", "Course Name", "Enrolled", "Avg Att%", "AtRisk", "QuizAvg");
                MenuUtils.printLine(96);
                for (ReportModels.ClassPerformance c : report.getClassPerformance()) {
                    System.out.printf("%-7d | %-10s | %-30s | %-8d | %-10s | %-7d | %-8.2f%n",
                            c.getClassId(),
                            MenuUtils.truncate(c.getClassCode(), 10),
                            MenuUtils.truncate(c.getCourseName(), 30),
                            c.getEnrolledCount(),
                            String.format("%.2f%%", c.getAverageAttendance()),
                            c.getAtRiskCount(),
                            c.getAverageQuizScore());
                }
            }

            MenuUtils.printSubHeader("GRADED STUDENT PERFORMANCE");
            if (report.getStudentPerformance().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No graded enrollments in your classes yet."));
            } else {
                System.out.printf("%-12s | %-24s | %-10s | %-10s | %-6s%n",
                        "Roll No", "Student Name", "Class", "Attendance", "Grade");
                MenuUtils.printLine(74);
                for (ReportModels.StudentPerformanceRow row : report.getStudentPerformance()) {
                    System.out.printf("%-12s | %-24s | %-10s | %-10s | %-6s%n",
                            MenuUtils.truncate(row.getRollNumber(), 12),
                            MenuUtils.truncate(row.getStudentName(), 24),
                            MenuUtils.truncate(row.getClassCode(), 10),
                            String.format("%.2f%%", row.getAttendancePercentage()),
                            MenuUtils.safe(row.getGrade(), "-"));
                }
            }

            MenuUtils.printSubHeader("QUIZ PERFORMANCE IN MY CLASSES");
            if (report.getQuizPerformance().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No quizzes or submissions recorded in your classes."));
            } else {
                System.out.printf("%-6s | %-8s | %-32s | %-7s | %-7s | %-7s%n",
                        "QuizID", "Class", "Quiz Title", "Submits", "Avg", "Passed");
                MenuUtils.printLine(80);
                for (ReportModels.QuizPerformance q : report.getQuizPerformance()) {
                    System.out.printf("%-6d | %-8s | %-32s | %-7d | %-7.2f | %-7d%n",
                            q.getQuizId(),
                            MenuUtils.truncate(q.getClassCode(), 8),
                            MenuUtils.truncate(q.getQuizTitle(), 32),
                            q.getSubmissionCount(),
                            q.getAverageScore(),
                            q.getPassedCount());
                }
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to build class analytics: " + e.getMessage()));
        }
    }

    private void exportClassAnalytics(int teacherId) {
        MenuUtils.printSubHeader("EXPORT MY CLASS ANALYTICS (CSV)");
        try {
            ReportModels.TeacherReport report = reportService.getTeacherReport(teacherId);
            String defaultName = "teacher_" + teacherId + "_analytics.csv";
            String path = validator.readOptionalString("Output file path", defaultName, 255);

            CsvExporter<ReportModels.StudentPerformanceRow> exporter =
                    new CsvExporter<ReportModels.StudentPerformanceRow>()
                            .addColumn("roll_number", ReportModels.StudentPerformanceRow::getRollNumber)
                            .addColumn("student_name", ReportModels.StudentPerformanceRow::getStudentName)
                            .addColumn("class_code", ReportModels.StudentPerformanceRow::getClassCode)
                            .addColumn("attendance_percentage",
                                    row -> String.format("%.2f", row.getAttendancePercentage()))
                            .addColumn("grade", row -> row.getGrade() == null ? "" : row.getGrade());

            int rows = exporter.export(report.getStudentPerformance(), path);
            System.out.println(MenuUtils.successBanner(rows + " row(s) exported to "
                    + new File(path).getAbsolutePath()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Export failed: " + e.getMessage()));
        }
    }

    private ClassEntity selectOwnedClass(int teacherId) throws Exception {
        List<ClassEntity> classes = teacherService.getAssignedClasses(teacherId);
        if (classes.isEmpty()) {
            System.out.println(MenuUtils.infoBanner("No courses currently assigned to your profile."));
            return null;
        }
        viewAssignedClasses(teacherId);
        int classId = validator.readInt("\nEnter Class ID (0 to cancel): ", 0, Integer.MAX_VALUE);
        if (classId == 0) {
            return null;
        }
        ClassEntity clazz = classService.getClassById(classId);
        if (clazz.getTeacherId() != teacherId) {
            System.out.println(MenuUtils.errorBanner("Access denied: Class #" + classId + " is not assigned to you."));
            return null;
        }
        return clazz;
    }

    private Map<Integer, Student> buildStudentMap() throws Exception {
        Map<Integer, Student> map = new HashMap<>();
        for (Student s : studentService.getAllStudents()) {
            map.put(s.getStudentId(), s);
        }
        return map;
    }
}
