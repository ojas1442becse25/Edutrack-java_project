package util;

public class MenuUtils {

    public static final String ANSI_RESET  = "\u001B[0m";
    public static final String ANSI_GREEN  = "\u001B[32m";
    public static final String ANSI_RED    = "\u001B[31m";
    public static final String ANSI_CYAN   = "\u001B[36m";
    public static final String ANSI_YELLOW = "\u001B[33m";
    public static final String ANSI_BOLD   = "\u001B[1m";

    public static void printHeader(String title) {
        int width = 80;
        String line = "=".repeat(width);
        System.out.println("\n" + line);
        System.out.println("  " + title.toUpperCase());
        System.out.println(line);
    }

    public static void printSubHeader(String subtitle) {
        System.out.println("\n--- " + subtitle + " ---");
    }

    public static void printLine(int width) {
        System.out.println("-".repeat(width));
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (maxLength <= 3) {
            return value.length() <= maxLength ? value : value.substring(0, maxLength);
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength - 3) + "...";
    }

    public static String safe(String value, String fallback) {
        return (value == null || value.trim().isEmpty()) ? fallback : value.trim();
    }

    public static String successBanner(String message) {
        return "[OK] " + message;
    }

    public static String errorBanner(String message) {
        return "[ERROR] " + message;
    }

    public static String warningBanner(String message) {
        return "[WARNING] " + message;
    }

    public static String infoBanner(String message) {
        return "[INFO] " + message;
    }

    public static void printAppLogo() {
        System.out.println("+====================================================================+");
        System.out.println("|                 EDUTRACK - ACADEMIC & PLACEMENT SYSTEM             |");
        System.out.println("|            Core Java Console Application | MySQL + JDBC            |");
        System.out.println("+====================================================================+");
    }
}
