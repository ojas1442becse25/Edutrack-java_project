package main;

import exception.DuplicateRecordException;
import exception.EligibilityException;
import exception.InvalidDataException;
import exception.RecordNotFoundException;
import model.Application;
import model.Application.ApplicationStatus;
import model.AuditLog;
import model.ClassEntity;
import model.Company;
import model.Company.CompanyStatus;
import model.PlacementDrive;
import model.PlacementDrive.DriveStatus;
import model.Student;
import model.Student.StudentStatus;
import model.Teacher;
import model.Teacher.TeacherStatus;
import service.AuditService;
import service.ClassService;
import service.CsvReportService;
import service.PlacementService;
import service.ReportModels;
import service.ReportService;
import service.StudentImportService;
import service.StudentService;
import service.TeacherService;
import util.ImportResult;
import util.InputValidator;
import util.MenuUtils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminMenu {

    private final PlacementService placementService;
    private final StudentService studentService;
    private final TeacherService teacherService;
    private final AuditService auditService;
    private final InputValidator validator;
    private final ClassService classService = new ClassService();
    private final ReportService reportService = new ReportService();
    private final CsvReportService csvReportService = new CsvReportService();
    private final StudentImportService studentImportService = new StudentImportService();

    public AdminMenu(PlacementService placementService, StudentService studentService,
                     TeacherService teacherService, AuditService auditService,
                     InputValidator validator) {
        this.placementService = placementService;
        this.studentService = studentService;
        this.teacherService = teacherService;
        this.auditService = auditService;
        this.validator = validator;
    }

    public void run() {
        boolean exitMenu = false;
        while (!exitMenu) {
            MenuUtils.printHeader("UNIVERSITY & PLACEMENT ADMINISTRATION");
            System.out.println("  [Placements & Operations]");
            System.out.println("   1. Register Corporate Recruiting Partner (Company)");
            System.out.println("   2. Create & Activate New Placement Drive");
            System.out.println("   3. View Placement Drives & Review Applications");
            System.out.println("   4. Update Student Application Status (Shortlist / Offer / Reject)");
            System.out.println("   5. Inspect System Audit Trail (AUDIT_LOG)");
            System.out.println("\n  [Academic Records & Enrollment]");
            System.out.println("   6. Register New Student Record");
            System.out.println("   7. Register New Faculty / Teacher Record");
            System.out.println("   8. View & Filter Student Records (Stream API)");
            System.out.println("   9. Enroll Student in Course Section (Atomic Transaction)");
            System.out.println("\n  [Analytics & Data Exchange]");
            System.out.println("  10. Academic Analytics Reports (Lambda + Stream API)");
            System.out.println("  11. Placement Analytics Reports (Lambda + Stream API)");
            System.out.println("  12. CSV Import & Export Centre (Generics + File I/O)");
            System.out.println("  13. Return to Main Menu");

            int choice = validator.readInt("\nSelect administrative action [1-13]: ", 1, 13);
            switch (choice) {
                case 1: registerCompany(); break;
                case 2: createPlacementDrive(); break;
                case 3: viewDrivesAndApplications(); break;
                case 4: updateApplicationStatus(); break;
                case 5: viewAuditLogs(); break;
                case 6: registerStudent(); break;
                case 7: registerTeacher(); break;
                case 8: viewAndFilterStudents(); break;
                case 9: enrollStudentInClass(); break;
                case 10: academicAnalytics(); break;
                case 11: placementAnalytics(); break;
                case 12: importExportCentre(); break;
                case 13: exitMenu = true; break;
            }
        }
    }

    private void registerCompany() {
        MenuUtils.printSubHeader("REGISTER RECRUITING COMPANY");
        try {
            String name = validator.readNonEmptyString("Company Name: ", 100);
            String industry = validator.readNonEmptyString("Industry Sector (e.g., FinTech, SaaS): ", 50);
            String website = validator.readOptionalString("Corporate Website URL", "https://example.com", 150);
            String contactPerson = validator.readNonEmptyString("Primary Contact Person: ", 100);
            String email = validator.readEmail("Contact Official Email: ");
            String phone = validator.readOptionalString("Contact Phone Number", "+91-9876543210", 20);
            String address = validator.readOptionalString("Corporate Office Address", "IT Park, Tech City", 255);

            Company comp = new Company(name, industry, website, contactPerson, email, phone, address, CompanyStatus.ACTIVE);
            Company registered = placementService.registerCompany(comp);
            System.out.println(MenuUtils.successBanner("Company registered successfully! Company ID #" + registered.getCompanyId()));
        } catch (DuplicateRecordException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Registration failed: " + e.getMessage()));
        }
    }

    private void createPlacementDrive() {
        MenuUtils.printSubHeader("CREATE & ACTIVATE PLACEMENT DRIVE");
        try {
            List<Company> companies = placementService.getAllCompanies();
            if (companies.isEmpty()) {
                System.out.println(MenuUtils.errorBanner("No companies registered yet. Register a company first."));
                return;
            }

            System.out.printf("%-6s | %-28s | %-22s | %-10s%n", "ID", "Company Name", "Industry", "Status");
            MenuUtils.printLine(74);
            for (Company c : companies) {
                System.out.printf("%-6d | %-28s | %-22s | %-10s%n",
                        c.getCompanyId(),
                        MenuUtils.truncate(c.getCompanyName(), 28),
                        MenuUtils.truncate(c.getIndustry(), 22),
                        c.getStatus());
            }

            int companyId = validator.readInt("\nEnter Company ID (0 to cancel): ", 0, Integer.MAX_VALUE);
            if (companyId == 0) {
                return;
            }

            String role = validator.readNonEmptyString("Job Role Title: ", 100);
            String desc = validator.readOptionalString("Job Description", "Full stack backend development", 255);
            double lpa = validator.readDouble("Annual Package (LPA, e.g. 10.5): ", 0.5, 200.0);
            double minCgpa = validator.readDouble("Minimum CGPA Eligibility Cutoff [0.0-10.0]: ", 0.0, 10.0);
            String dept = validator.readOptionalString("Eligible Department(s)", "ALL", 100);
            LocalDate driveDate = validator.readDate("Placement Drive Date");
            LocalDate applyDeadline = validator.readDate("Last Date to Apply");
            int vacancies = validator.readInt("Total Open Vacancy Slots [1-500]: ", 1, 500);

            PlacementDrive drive = new PlacementDrive(
                    companyId, role, desc, lpa, minCgpa, dept, driveDate, applyDeadline, DriveStatus.UPCOMING
            );

            PlacementDrive created = placementService.createPlacementDrive(drive, vacancies);
            System.out.println(MenuUtils.successBanner("Placement drive published! Drive ID #"
                    + created.getDriveId() + " (Capacity: " + vacancies + " slots)"));
        } catch (RecordNotFoundException | InvalidDataException | DuplicateRecordException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to create drive: " + e.getMessage()));
        }
    }

    private void viewDrivesAndApplications() {
        MenuUtils.printSubHeader("PLACEMENT DRIVES & CANDIDATE APPLICATIONS");
        try {
            List<PlacementDrive> drives = placementService.getAllDrives();
            if (drives.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No placement drives available."));
                return;
            }

            Map<Integer, String> companyNames = new HashMap<>();
            for (Company c : placementService.getAllCompanies()) {
                companyNames.put(c.getCompanyId(), c.getCompanyName());
            }

            System.out.printf("%-7s | %-20s | %-28s | %-7s | %-8s | %-10s | %-11s%n",
                    "DriveID", "Company", "Job Role", "LPA", "MinCGPA", "Deadline", "Status");
            MenuUtils.printLine(104);
            for (PlacementDrive d : drives) {
                System.out.printf("%-7d | %-20s | %-28s | %-7.2f | %-8.2f | %-10s | %-11s%n",
                        d.getDriveId(),
                        MenuUtils.truncate(companyNames.getOrDefault(d.getCompanyId(), "N/A"), 20),
                        MenuUtils.truncate(d.getJobTitle(), 28),
                        d.getPackageLpa(),
                        d.getMinCgpaCriteria(),
                        d.getLastDateToApply(),
                        d.getStatus());
            }

            int driveId = validator.readInt("\nEnter Drive ID to review applications (0 to return): ", 0, Integer.MAX_VALUE);
            if (driveId == 0) {
                return;
            }

            List<Application> apps = placementService.getApplicationsByDrive(driveId);
            if (apps.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("Zero applications submitted for Drive #" + driveId + "."));
                return;
            }

            Map<Integer, Student> studentMap = new HashMap<>();
            for (Student s : studentService.getAllStudents()) {
                studentMap.put(s.getStudentId(), s);
            }

            System.out.printf("%n%-6s | %-11s | %-22s | %-6s | %-16s | %-26s%n",
                    "AppID", "Roll No", "Student Name", "CGPA", "Status", "Interview Feedback");
            MenuUtils.printLine(100);
            for (Application a : apps) {
                Student s = studentMap.get(a.getStudentId());
                System.out.printf("%-6d | %-11s | %-22s | %-6s | %-16s | %-26s%n",
                        a.getApplicationId(),
                        s != null ? s.getRollNumber() : "#" + a.getStudentId(),
                        MenuUtils.truncate(s != null ? s.getFullName() : "Unknown", 22),
                        s != null ? String.format("%.2f", s.getCgpa()) : "N/A",
                        a.getStatus(),
                        MenuUtils.truncate(MenuUtils.safe(a.getInterviewFeedback(), "N/A"), 26));
            }
        } catch (RecordNotFoundException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Error reading drives/applications: " + e.getMessage()));
        }
    }

    private void updateApplicationStatus() {
        MenuUtils.printSubHeader("UPDATE APPLICANT STATUS");
        try {
            int appId = validator.readInt("Enter Application ID (0 to cancel): ", 0, Integer.MAX_VALUE);
            if (appId == 0) {
                return;
            }

            System.out.println("Select New Application Status:");
            System.out.println("  1. SHORTLISTED");
            System.out.println("  2. TECHNICAL_ROUND");
            System.out.println("  3. HR_ROUND");
            System.out.println("  4. OFFERED");
            System.out.println("  5. REJECTED");
            System.out.println("  6. WITHDRAWN");
            int choice = validator.readInt("Select [1-6]: ", 1, 6);

            ApplicationStatus[] options = {
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.TECHNICAL_ROUND,
                    ApplicationStatus.HR_ROUND,
                    ApplicationStatus.OFFERED,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            };
            ApplicationStatus status = options[choice - 1];
            String feedback = validator.readNonEmptyString("Enter Interview Stage Feedback / Remarks: ", 255);

            placementService.updateApplicationStatus(appId, status, feedback);
            System.out.println(MenuUtils.successBanner("Application #" + appId + " updated to " + status + "!"));
        } catch (RecordNotFoundException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Update failed: " + e.getMessage()));
        }
    }

    private void viewAuditLogs() {
        MenuUtils.printSubHeader("SYSTEM AUDIT TRAIL LOGS (Last 25 Events)");
        try {
            List<AuditLog> logs = auditService.getRecentAuditLogs(25);
            if (logs.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("Audit log table is empty."));
                return;
            }

            System.out.printf("%-6s | %-16s | %-8s | %-8s | %-18s | %-16s | %-30s%n",
                    "LogID", "Entity", "EntityID", "Action", "Performed By", "Timestamp", "Details");
            MenuUtils.printLine(116);
            for (AuditLog l : logs) {
                String ts = l.getActionTimestamp() != null
                        ? l.getActionTimestamp().toString().replace('T', ' ')
                        : "N/A";
                if (ts.length() > 16) {
                    ts = ts.substring(0, 16);
                }
                System.out.printf("%-6d | %-16s | %-8d | %-8s | %-18s | %-16s | %-30s%n",
                        l.getLogId(),
                        MenuUtils.truncate(l.getEntityName(), 16),
                        l.getEntityId(),
                        l.getActionType(),
                        MenuUtils.truncate(l.getPerformedBy(), 18),
                        ts,
                        MenuUtils.truncate(MenuUtils.safe(l.getDetails(), ""), 30));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to retrieve audit trail: " + e.getMessage()));
        }
    }

    private void registerStudent() {
        MenuUtils.printSubHeader("REGISTER NEW STUDENT RECORD");
        try {
            String roll = validator.readNonEmptyString("Student Roll Number: ", 30).toUpperCase();
            String fName = validator.readNonEmptyString("First Name: ", 50);
            String lName = validator.readNonEmptyString("Last Name: ", 50);
            String email = validator.readEmail("Student Email: ");
            String phone = validator.readOptionalString("Phone", "+91-9000000000", 20);
            String dept = validator.readNonEmptyString("Department (e.g. Computer Science): ", 50);
            int sem = validator.readInt("Semester [1-8]: ", 1, 8);
            double cgpa = validator.readDouble("CGPA [0.0 - 10.0]: ", 0.0, 10.0);
            int year = validator.readInt("Enrollment Year [2000-2035]: ", 2000, 2035);

            Student student = new Student(roll, fName, lName, email, phone, dept, sem, cgpa, year, StudentStatus.ACTIVE);
            Student created = studentService.registerStudent(student);
            System.out.println(MenuUtils.successBanner("Student onboarded successfully! Student ID #" + created.getStudentId()));
        } catch (DuplicateRecordException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Registration failed: " + e.getMessage()));
        }
    }

    private void registerTeacher() {
        MenuUtils.printSubHeader("REGISTER NEW FACULTY MEMBER");
        try {
            String fName = validator.readNonEmptyString("First Name: ", 50);
            String lName = validator.readNonEmptyString("Last Name: ", 50);
            String email = validator.readEmail("Faculty Official Email: ");
            String phone = validator.readOptionalString("Phone", "+91-9111111111", 20);
            String dept = validator.readNonEmptyString("Department: ", 50);
            String desig = validator.readOptionalString("Designation", "Assistant Professor", 50);
            LocalDate hire = validator.readDate("Hire Date");

            Teacher teacher = new Teacher(fName, lName, email, phone, dept, desig, hire, TeacherStatus.ACTIVE);
            Teacher created = teacherService.registerTeacher(teacher);
            System.out.println(MenuUtils.successBanner("Faculty onboarded successfully! Faculty ID #" + created.getTeacherId()));
        } catch (DuplicateRecordException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Registration failed: " + e.getMessage()));
        }
    }

    private void viewAndFilterStudents() {
        MenuUtils.printSubHeader("STUDENT DIRECTORY & FILTERING (STREAM API)");
        try {
            List<String> depts = reportService.getUniqueDepartments();
            System.out.println("Available Departments: " + (depts.isEmpty() ? "None" : String.join(", ", depts)));
            String dept = validator.readOptionalString("Filter by Department (Enter for ALL)", "", 50);
            Integer sem = validator.readOptionalInt("Filter by Semester [1-8] (Enter for ALL): ", 1, 8);

            List<Student> students = reportService.filterStudents(dept, sem);
            if (students.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No students match the selected filters."));
                return;
            }

            System.out.printf("%n%-5s | %-11s | %-22s | %-22s | %-4s | %-6s | %-26s | %-10s%n",
                    "ID", "Roll No", "Full Name", "Department", "Sem", "CGPA", "Email", "Status");
            MenuUtils.printLine(120);
            for (Student s : students) {
                System.out.printf("%-5d | %-11s | %-22s | %-22s | %-4d | %-6.2f | %-26s | %-10s%n",
                        s.getStudentId(),
                        MenuUtils.truncate(s.getRollNumber(), 11),
                        MenuUtils.truncate(s.getFullName(), 22),
                        MenuUtils.truncate(s.getDepartment(), 22),
                        s.getSemester(),
                        s.getCgpa(),
                        MenuUtils.truncate(s.getEmail(), 26),
                        s.getStatus());
            }
            System.out.println("\nTotal matching students: " + students.size());
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to fetch students: " + e.getMessage()));
        }
    }

    private void enrollStudentInClass() {
        MenuUtils.printSubHeader("ENROLL STUDENT IN COURSE SECTION (ATOMIC TRANSACTION)");
        try {
            List<ClassEntity> classes = classService.getAllClasses();
            if (classes.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No course sections available."));
                return;
            }

            System.out.println("Available Course Sections:");
            System.out.printf("%-7s | %-10s | %-34s | %-4s | %-8s | %-10s%n",
                    "ClassID", "Code", "Course Name", "Sem", "Capacity", "Status");
            MenuUtils.printLine(85);
            for (ClassEntity c : classes) {
                System.out.printf("%-7d | %-10s | %-34s | %-4d | %-8d | %-10s%n",
                        c.getClassId(),
                        MenuUtils.truncate(c.getClassCode(), 10),
                        MenuUtils.truncate(c.getCourseName(), 34),
                        c.getSemester(),
                        c.getMaxCapacity(),
                        c.getStatus());
            }

            int classId = validator.readInt("\nEnter Class ID (0 to cancel): ", 0, Integer.MAX_VALUE);
            if (classId == 0) {
                return;
            }

            List<Student> students = studentService.getAllStudents();
            if (students.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No students registered."));
                return;
            }

            System.out.println("\nRegistered Students:");
            System.out.printf("%-9s | %-12s | %-24s | %-22s | %-10s%n",
                    "StudentID", "Roll No", "Full Name", "Department", "Status");
            MenuUtils.printLine(86);
            for (Student s : students) {
                System.out.printf("%-9d | %-12s | %-24s | %-22s | %-10s%n",
                        s.getStudentId(),
                        MenuUtils.truncate(s.getRollNumber(), 12),
                        MenuUtils.truncate(s.getFullName(), 24),
                        MenuUtils.truncate(s.getDepartment(), 22),
                        s.getStatus());
            }

            int studentId = validator.readInt("\nEnter Student ID to enroll (0 to cancel): ", 0, Integer.MAX_VALUE);
            if (studentId == 0) {
                return;
            }

            model.ClassEnrollment enrollment = classService.enrollStudent(classId, studentId, "ADMIN_PORTAL");
            System.out.println(MenuUtils.successBanner("Student #" + studentId + " enrolled in Class #" + classId
                    + " (Enrollment ID #" + enrollment.getEnrollmentId() + " + AUDIT_LOG committed)!"));
        } catch (EligibilityException | DuplicateRecordException | RecordNotFoundException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Enrollment failed: " + e.getMessage()));
        }
    }

    private void academicAnalytics() {
        MenuUtils.printSubHeader("ACADEMIC ANALYTICS (LAMBDA + STREAM API)");
        try {
            List<String> allDepts = reportService.getUniqueDepartments();
            System.out.println("Departments: " + (allDepts.isEmpty() ? "None" : String.join(", ", allDepts)));
            String dept = validator.readOptionalString("Filter by Department (Enter for ALL)", "", 50);
            Integer sem = validator.readOptionalInt("Filter by Semester [1-8] (Enter for ALL): ", 1, 8);

            ReportModels.AcademicReport report = reportService.getAcademicReport(dept, sem);
            ReportModels.CgpaStatistics cgpa = report.getCgpaStatistics();
            ReportModels.AttendanceStatistics attendance = report.getAttendance();

            MenuUtils.printSubHeader("SNAPSHOT SUMMARY");
            System.out.println("  Total Matching Students : " + report.getTotalStudents());
            System.out.printf("  CGPA (Avg / Min / Max)  : %.2f / %s / %s%n",
                    cgpa.getAverage(),
                    cgpa.getMin() == null ? "N/A" : String.format("%.2f", cgpa.getMin()),
                    cgpa.getMax() == null ? "N/A" : String.format("%.2f", cgpa.getMax()));
            System.out.printf("  Attendance (Avg)        : %.2f%% across %d enrollment(s) (Below %.0f%%: %d)%n",
                    attendance.getAverageAttendance(),
                    attendance.getEnrollmentCount(),
                    attendance.getThreshold(),
                    attendance.getBelowThresholdCount());

            MenuUtils.printSubHeader("DEPARTMENT SUMMARY");
            if (report.getDepartmentStats().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No department statistics for the selected filter."));
            } else {
                System.out.printf("%-28s | %-10s | %-10s%n", "Department", "Students", "Avg CGPA");
                MenuUtils.printLine(54);
                for (ReportModels.DepartmentStat stat : report.getDepartmentStats()) {
                    System.out.printf("%-28s | %-10d | %-10.2f%n",
                            MenuUtils.truncate(stat.getDepartment(), 28),
                            stat.getStudentCount(),
                            stat.getAverageCgpa());
                }
            }

            MenuUtils.printSubHeader("TOP 5 STUDENTS BY CGPA");
            if (report.getTopStudents().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No matching students."));
            } else {
                System.out.printf("%-4s | %-12s | %-24s | %-22s | %-4s | %-6s%n",
                        "Rank", "Roll No", "Student Name", "Department", "Sem", "CGPA");
                MenuUtils.printLine(84);
                int rank = 1;
                for (Student student : report.getTopStudents()) {
                    System.out.printf("%-4d | %-12s | %-24s | %-22s | %-4d | %-6.2f%n",
                            rank++,
                            MenuUtils.truncate(student.getRollNumber(), 12),
                            MenuUtils.truncate(student.getFullName(), 24),
                            MenuUtils.truncate(student.getDepartment(), 22),
                            student.getSemester(),
                            student.getCgpa());
                }
            }

            MenuUtils.printSubHeader("CLASS PERFORMANCE");
            if (report.getClassPerformance().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No classes found."));
            } else {
                System.out.printf("%-8s | %-30s | %-8s | %-10s | %-7s | %-7s | %-8s%n",
                        "Code", "Course Name", "Enrolled", "Avg Att%", "AtRisk", "Quizzes", "QuizAvg");
                MenuUtils.printLine(92);
                for (ReportModels.ClassPerformance cp : report.getClassPerformance()) {
                    System.out.printf("%-8s | %-30s | %-8d | %-10s | %-7d | %-7d | %-8.2f%n",
                            MenuUtils.truncate(cp.getClassCode(), 8),
                            MenuUtils.truncate(cp.getCourseName(), 30),
                            cp.getEnrolledCount(),
                            String.format("%.2f%%", cp.getAverageAttendance()),
                            cp.getAtRiskCount(),
                            cp.getQuizCount(),
                            cp.getAverageQuizScore());
                }
            }

            MenuUtils.printSubHeader("AT-RISK STUDENTS (<60% ATTENDANCE OR GRADE F)");
            if (report.getAtRiskStudents().isEmpty()) {
                System.out.println(MenuUtils.successBanner("No at-risk enrollments found."));
            } else {
                System.out.printf("%-11s | %-20s | %-8s | %-10s | %-5s | %-36s%n",
                        "Roll No", "Student Name", "Class", "Attendance", "Grade", "Risk Reason");
                MenuUtils.printLine(102);
                for (ReportModels.AtRiskStudent ar : report.getAtRiskStudents()) {
                    System.out.printf("%-11s | %-20s | %-8s | %-10s | %-5s | %-36s%n",
                            MenuUtils.truncate(ar.getRollNumber(), 11),
                            MenuUtils.truncate(ar.getStudentName(), 20),
                            MenuUtils.truncate(ar.getClassCode(), 8),
                            String.format("%.2f%%", ar.getAttendancePercentage()),
                            MenuUtils.safe(ar.getGrade(), "N/A"),
                            MenuUtils.truncate(ar.getRiskReason(), 36));
                }
            }

            MenuUtils.printSubHeader("QUIZ PERFORMANCE");
            if (report.getQuizPerformance().isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No quizzes available."));
            } else {
                System.out.printf("%-6s | %-8s | %-30s | %-7s | %-7s | %-7s | %-7s | %-7s%n",
                        "QuizID", "Class", "Quiz Title", "Submits", "Avg", "High", "Low", "Passed");
                MenuUtils.printLine(95);
                for (ReportModels.QuizPerformance q : report.getQuizPerformance()) {
                    System.out.printf("%-6d | %-8s | %-30s | %-7d | %-7.2f | %-7.2f | %-7.2f | %-7d%n",
                            q.getQuizId(),
                            MenuUtils.truncate(q.getClassCode(), 8),
                            MenuUtils.truncate(q.getQuizTitle(), 30),
                            q.getSubmissionCount(),
                            q.getAverageScore(),
                            q.getHighestScore(),
                            q.getLowestScore(),
                            q.getPassedCount());
                }
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to build academic analytics: " + e.getMessage()));
        }
    }

    private void placementAnalytics() {
        MenuUtils.printSubHeader("PLACEMENT ANALYTICS (LAMBDA + STREAM API)");
        try {
            ReportModels.PlacementReport report = reportService.getPlacementReport();

            System.out.println("  Total Drives         : " + report.getTotalDrives());
            System.out.println("  Active Drives        : " + report.getActiveDrives());
            System.out.println("  Distinct Applicants  : " + report.getApplicantCount());
            System.out.printf("  Avg Applicant CGPA   : %.2f%n", report.getAverageApplicantCgpa());
            System.out.println("  Offers Released      : " + report.getOfferedCount());

            MenuUtils.printSubHeader("APPLICATIONS BY STATUS");
            System.out.printf("%-20s | %-10s%n", "Status", "Count");
            MenuUtils.printLine(34);
            report.getApplicationStatusCounts().forEach((status, count) ->
                    System.out.printf("%-20s | %-10d%n", status, count));

            MenuUtils.printSubHeader("DRIVE STATISTICS");
            List<ReportModels.DriveStat> driveStats = report.getDriveStats();
            if (driveStats.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No placement drives recorded yet."));
                return;
            }

            System.out.printf("%-6s | %-20s | %-26s | %-11s | %-6s | %-7s | %-6s | %-6s%n",
                    "Drive", "Company", "Job Role", "Status", "LPA", "MinCGPA", "Apps", "Offers");
            MenuUtils.printLine(108);
            for (ReportModels.DriveStat drive : driveStats) {
                System.out.printf("%-6d | %-20s | %-26s | %-11s | %-6.2f | %-7.2f | %-6d | %-6d%n",
                        drive.getDriveId(),
                        MenuUtils.truncate(drive.getCompanyName(), 20),
                        MenuUtils.truncate(drive.getJobTitle(), 26),
                        drive.getStatus(),
                        drive.getPackageLpa(),
                        drive.getMinCgpaCriteria(),
                        drive.getApplicationCount(),
                        drive.getOfferedCount());
            }

            int driveId = validator.readInt("\nEnter Drive ID to list eligible candidates (0 to skip): ", 0, Integer.MAX_VALUE);
            if (driveId == 0) {
                return;
            }

            List<ReportModels.EligibleCandidate> candidates = reportService.getEligibleCandidates(driveId);
            if (candidates.isEmpty()) {
                System.out.println(MenuUtils.infoBanner("No students currently satisfy this drive's eligibility rules."));
                return;
            }

            System.out.printf("%n%-4s | %-12s | %-24s | %-22s | %-4s | %-6s | %-8s%n",
                    "#", "Roll No", "Student Name", "Department", "Sem", "CGPA", "Applied");
            MenuUtils.printLine(94);
            int rank = 1;
            for (ReportModels.EligibleCandidate candidate : candidates) {
                System.out.printf("%-4d | %-12s | %-24s | %-22s | %-4d | %-6.2f | %-8s%n",
                        rank++,
                        MenuUtils.truncate(candidate.getRollNumber(), 12),
                        MenuUtils.truncate(candidate.getStudentName(), 24),
                        MenuUtils.truncate(candidate.getDepartment(), 22),
                        candidate.getSemester(),
                        candidate.getCgpa(),
                        candidate.isAlreadyApplied() ? "YES" : "NO");
            }
        } catch (RecordNotFoundException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Failed to build placement analytics: " + e.getMessage()));
        }
    }

    private void importExportCentre() {
        boolean back = false;
        while (!back) {
            MenuUtils.printSubHeader("CSV IMPORT & EXPORT CENTRE (MILESTONE 7)");
            System.out.println("   1. Export Student CSV Import Template");
            System.out.println("   2. Bulk Import Students from CSV File");
            System.out.println("   3. Export Student Records (All or Filtered)");
            System.out.println("   4. Export Academic Performance Report");
            System.out.println("   5. Export Department Analytics");
            System.out.println("   6. Export Attendance Report");
            System.out.println("   7. Export At-Risk Students Report");
            System.out.println("   8. Export Quiz Performance Report");
            System.out.println("   9. Export Class Performance Report");
            System.out.println("  10. Export Placement Drives Summary");
            System.out.println("  11. Export Placement Applications (All or by Drive ID)");
            System.out.println("  12. Export Eligible Candidates for a Drive");
            System.out.println("   0. Back to Administration Menu");

            int choice = validator.readInt("\nSelect [0-12]: ", 0, 12);
            switch (choice) {
                case 0:
                    back = true;
                    break;
                case 1:
                    writeTemplateFile();
                    break;
                case 2:
                    bulkImportStudents();
                    break;
                case 3:
                    exportFilteredStudents();
                    break;
                case 4:
                    writeReportByKey("academic", null);
                    break;
                case 5:
                    writeReportByKey("departments", null);
                    break;
                case 6:
                    writeReportByKey("attendance", null);
                    break;
                case 7:
                    writeReportByKey("at-risk", null);
                    break;
                case 8:
                    writeReportByKey("quiz", null);
                    break;
                case 9:
                    writeReportByKey("classes", null);
                    break;
                case 10:
                    writeReportByKey("drives", null);
                    break;
                case 11:
                    Integer appDriveId = validator.readOptionalInt("Filter by Drive ID (Enter for ALL): ", 1, Integer.MAX_VALUE);
                    writeReportByKey("applications", appDriveId);
                    break;
                case 12:
                    int eligibleDriveId = validator.readInt("Enter Drive ID for eligible candidates export: ", 1, Integer.MAX_VALUE);
                    writeReportByKey("eligible", eligibleDriveId);
                    break;
            }
        }
    }

    private void writeTemplateFile() {
        String defaultName = "student_import_template.csv";
        String path = validator.readOptionalString("Template file path", defaultName, 255);
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(path))) {
            writer.write(StudentImportService.buildTemplateCsv());
            System.out.println(MenuUtils.successBanner("Template written to " + new File(path).getAbsolutePath()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Could not write template: " + e.getMessage()));
        }
    }

    private void exportFilteredStudents() {
        try {
            String dept = validator.readOptionalString("Filter by Department (Enter for ALL)", "", 50);
            Integer sem = validator.readOptionalInt("Filter by Semester [1-8] (Enter for ALL): ", 1, 8);
            String csv = csvReportService.exportStudents(dept, sem);
            String defaultName = "edutrack_students_report.csv";
            String fileName = validator.readOptionalString("Output CSV file path", defaultName, 255);
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
                writer.write(csv);
            }
            System.out.println(MenuUtils.successBanner("CSV report written to " + new File(fileName).getAbsolutePath()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Export failed: " + e.getMessage()));
        }
    }

    private void writeReportByKey(String reportKey, Integer driveId) {
        try {
            String csv = csvReportService.exportByKey(reportKey, driveId);
            String defaultName = "edutrack_" + reportKey.replace('-', '_')
                    + (driveId != null ? "_drive_" + driveId : "") + "_report.csv";
            String fileName = validator.readOptionalString("Output CSV file path", defaultName, 255);
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
                writer.write(csv);
            }
            System.out.println(MenuUtils.successBanner("CSV report written to " + new File(fileName).getAbsolutePath()));
        } catch (RecordNotFoundException | InvalidDataException e) {
            System.out.println(MenuUtils.errorBanner(e.getMessage()));
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Export failed: " + e.getMessage()));
        }
    }

    private void bulkImportStudents() {
        MenuUtils.printSubHeader("BULK STUDENT IMPORT");
        try {
            System.out.println("Sample CSV files available in: sql/samples/students_valid.csv, students_invalid.csv, students_duplicates.csv");
            String path = validator.readNonEmptyString("Enter CSV file path: ", 255);
            File file = new File(path);
            ImportResult<Student> result = studentImportService.importStudentsFromFile(file);

            System.out.println("\nImport Summary:");
            System.out.printf("%-12s | %-10s | %-10s | %-10s%n", "Total Rows", "Imported", "Rejected", "Skipped");
            MenuUtils.printLine(50);
            System.out.printf("%-12d | %-10d | %-10d | %-10d%n",
                    result.getTotalRows(), result.getImportedCount(),
                    result.getRejectedCount(), result.getSkippedCount());

            if (!result.getImportedRecords().isEmpty()) {
                System.out.println("\nImported Students:");
                System.out.printf("%-6s | %-12s | %-22s | %-22s | %-4s | %-6s%n",
                        "ID", "Roll No", "Full Name", "Department", "Sem", "CGPA");
                MenuUtils.printLine(84);
                for (Student s : result.getImportedRecords()) {
                    System.out.printf("%-6d | %-12s | %-22s | %-22s | %-4d | %-6.2f%n",
                            s.getStudentId(),
                            MenuUtils.truncate(s.getRollNumber(), 12),
                            MenuUtils.truncate(s.getFullName(), 22),
                            MenuUtils.truncate(s.getDepartment(), 22),
                            s.getSemester(),
                            s.getCgpa());
                }
            }

            if (result.hasErrors()) {
                System.out.println("\nRow-Level Import Issues:");
                System.out.printf("%-6s | %-10s | %-60s%n", "Row #", "Status", "Reason");
                MenuUtils.printLine(82);
                for (ImportResult.ImportError error : result.getErrors()) {
                    System.out.printf("%-6d | %-10s | %-60s%n",
                            error.getRowNumber(),
                            error.getType(),
                            MenuUtils.truncate(error.getReason(), 60));
                }
            }

            if (result.getImportedCount() > 0) {
                System.out.println("\n" + MenuUtils.successBanner("Bulk import completed: " + result.getImportedCount() + " student(s) saved."));
            } else {
                System.out.println("\n" + MenuUtils.warningBanner("No new student records were imported."));
            }
        } catch (Exception e) {
            System.out.println(MenuUtils.errorBanner("Import failed: " + e.getMessage()));
        }
    }
}
