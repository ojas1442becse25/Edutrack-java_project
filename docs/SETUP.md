# EduTrack — Installation, Setup & Execution Guide

This guide explains how to initialize the MySQL 8.0 schema, compile the Java source tree, and run the **EduTrack** console application on Windows, macOS, and Linux.

---

## 1. System Requirements

* **Java Development Kit (JDK)**: Java 8 or higher (tested on JDK 27). Verify via:
  ```powershell
  javac -version
  java -version
  ```
* **MySQL Database**: MySQL Server 8.0+ running on local port `3306`.
* **JDBC Connector**: `lib/mysql-connector-java-8.0.33.jar` (included in `lib/`).

---

## 2. MySQL Database Schema Initialization

Execute `sql/edutrack_schema.sql` against your local MySQL server to create `edutrack_db`, deploy all 12 tables, and insert 3 seed records per table:

### Windows:
```powershell
cmd /c '"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -proot < "d:\Edutrack\sql\edutrack_schema.sql"'
```

### macOS / Linux:
```bash
mysql -u root -p < sql/edutrack_schema.sql
```

---

## 3. Database Credentials Configuration

By default, [DBConnection.java](file:///d:/Edutrack/src/database/DBConnection.java) connects to:
* **Host**: `localhost`
* **Port**: `3306`
* **Database**: `edutrack_db`
* **User**: `root`
* **Password**: `root`

You can override credentials at runtime using JVM system properties or environment variables:
```powershell
java -Ddb.user=your_username -Ddb.password=your_password -cp "bin;lib/mysql-connector-java-8.0.33.jar" main.EduTrackApp
```

Test database connectivity standalone:
```powershell
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" database.DBConnection
```

---

## 4. Compilation Instructions

Compile all Java packages from the project root (`d:\Edutrack`):

### Windows (PowerShell):
```powershell
$files = Get-ChildItem -Recurse src -Filter *.java | ForEach-Object { $_.FullName }
javac -d bin -cp "lib/mysql-connector-java-8.0.33.jar" -encoding UTF-8 $files
```

### Windows (Command Prompt):
```bat
for /r src %f in (*.java) do @echo %f >> sources.txt
javac -d bin -cp "lib/mysql-connector-java-8.0.33.jar" -encoding UTF-8 @sources.txt
del sources.txt
```

### macOS / Linux:
```bash
javac -d bin -cp "lib/mysql-connector-java-8.0.33.jar" -encoding UTF-8 $(find src -name "*.java")
```

---

## 5. Running the Console Application

### Windows:
```powershell
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" main.EduTrackApp
```

### macOS / Linux:
```bash
java -cp "bin:lib/mysql-connector-java-8.0.33.jar" main.EduTrackApp
```

### Console Menu Navigation Highlights

| Portal | Option | Feature |
|---|---|---|
| **Teacher** | `1`–`7` | Assigned courses, create class, enrollments/attendance/grades, progress diary, resources, quizzes & grading |
| **Teacher** | `8`–`10` | At-risk students (`< 60%` / grade `F`), Stream API class analytics report, export class analytics CSV |
| **Student** | `1`–`3` | Academic summary & course attendance/grades, study materials, attempt active quizzes |
| **Student** | `4`–`7` | Placement drives, Stream API eligibility dashboard, thread-safe drive apply, application status tracker |
| **Admin** | `1`–`5` | Register companies, create placement drives, review applications, update status, audit trail |
| **Admin** | `6`–`9` | Register students/teachers, filter student directory (`Predicate`), enroll student in class |
| **Admin** | `10`–`12` | Academic analytics, Placement analytics, CSV Import & Export Centre (10 report types) |

---

## 6. Seed Credentials for Quick Evaluation

| Portal | Login Identifier | Seed User Name | Context |
|---|---|---|---|
| **Teacher Portal** | `alan.turing@edutrack.edu` | Dr. Alan Turing | Assigned to `CS301` (DBMS) |
| **Teacher Portal** | `grace.hopper@edutrack.edu` | Dr. Grace Hopper | Assigned to `CS302` (OOP Java) |
| **Student Portal** | `CS2023001` | Rahul Sharma | Sem 6, CGPA 8.75 |
| **Student Portal** | `CS2023002` | Priya Nair | Sem 6, CGPA 9.20 |
| **Student Portal** | `IT2023003` | Aman Verma | Sem 6, CGPA 7.40 |
| **Admin Portal** | Option `3` (Direct access) | Academic & Placement Admin | Full console access |

---

## 7. Running Automated Test Suites

Run any verification suite from `d:\Edutrack`:

```powershell
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" util.Step2DAOTest
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" util.Step3TransactionAndDAOTest
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" util.Step4ServiceAndConcurrencyTest
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" util.Step5EndToEndTest
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" util.Step6AnalyticsTest
java -cp "bin;lib/mysql-connector-java-8.0.33.jar" util.Step7GenericsAndCsvTest
```

Each runner writes its report to `evidence/stepN_verification.txt` and cleans up temporary test rows so the 3 seed records per table remain intact:

| Suite | Expected Checks |
|---|---|
| `Step2DAOTest` | 40 / 40 |
| `Step3TransactionAndDAOTest` | 37 / 37 |
| `Step4ServiceAndConcurrencyTest` | 33 / 33 |
| `Step5EndToEndTest` | 19 / 19 |
| `Step6AnalyticsTest` | 51 / 51 |
| `Step7GenericsAndCsvTest` | 54 / 54 |

---

## 8. Sample CSV Files for Import Testing

Located in `sql/samples/`:

| File | Behavior |
|---|---|
| `students_valid.csv` | 5 valid rows — all 5 imported cleanly |
| `students_invalid.csv` | 1 valid + 5 rejected rows with row-level reasons (semester, CGPA, email, status, missing columns) |
| `students_duplicates.csv` | 2 valid + 3 skipped rows (existing seed rolls `CS2023001`, `CS2023002`, and duplicate email) |

Test them in the console via **Admin Portal → Option `12` → Option `2`** (enter e.g. `sql/samples/students_valid.csv`). Exported CSV reports are written relative to the working directory (e.g., `edutrack_students_report.csv`).
