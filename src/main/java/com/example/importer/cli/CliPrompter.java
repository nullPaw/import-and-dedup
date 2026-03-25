package com.example.importer.cli;

import java.io.Console;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class CliPrompter {
    private final Scanner scanner;
    private final Console console;
    private final PrintWriter out;
    private final Runnable exitHook;

    public CliPrompter(Scanner scanner, Console console, Runnable exitHook) {
        this.scanner = scanner;
        this.console = console;
        this.out = (console != null) ? console.writer() : new PrintWriter(System.out, true);
        this.exitHook = exitHook;
    }

    public String[] promptCredentials() {
        String username;
        String password;
        if (console != null) {
            String userLine = console.readLine("Enter MyCoRe username: ");
            if (userLine.equalsIgnoreCase("stop")) exitHook.run();
            username = userLine;
            char[] pwd = console.readPassword("Enter MyCoRe password: ");
            password = new String(pwd);
        } else {
            out.print("Enter MyCoRe username: ");
            out.flush();
            String userLine = scanner.nextLine().trim();
            if (userLine.equalsIgnoreCase("stop")) exitHook.run();
            username = userLine;
            out.print("Enter MyCoRe password: ");
            out.flush();
            password = scanner.nextLine();
        }
        return new String[] { username, password };
    }

    public String promptPublicationType(List<String> types, Map<String, String> typeLabels) {
        out.println("Available publication types:");
        for (int i = 0; i < types.size(); i++) {
            String typeKey = types.get(i);
            String displayName = typeLabels.getOrDefault(typeKey, typeKey);
            out.printf("  %d) %s%n", i + 1, displayName);
        }
        int typeChoice;
        while (true) {
            out.print("Select the number of the publication type to assign to all records: ");
            out.flush();
            String line = scanner.nextLine().trim();
            if (line.equalsIgnoreCase("stop")) exitHook.run();
            try {
                typeChoice = Integer.parseInt(line);
                if (typeChoice >= 1 && typeChoice <= types.size()) {
                    break;
                }
            } catch (NumberFormatException ignored) { }
            out.printf("Invalid choice, enter a number between 1 and %d or 'stop' to exit%n", types.size());
        }
        return types.get(typeChoice - 1);
    }

    public String promptExcelFilePath() {
        while (true) {
            out.print("Enter path to Excel file: ");
            out.flush();
            String filePath = scanner.nextLine().trim();
            if (filePath.equalsIgnoreCase("stop")) exitHook.run();
            if (!Files.exists(Path.of(filePath))) {
                out.println("File not found: " + filePath);
                continue;
            }
            return filePath;
        }
    }

    public boolean promptYesNo(String message) {
        while (true) {
            out.print(message + " ");
            out.flush();
            String line = scanner.nextLine().trim();
            if (line.equalsIgnoreCase("stop")) exitHook.run();
            if (line.equalsIgnoreCase("y") || line.equalsIgnoreCase("yes")) return true;
            if (line.equalsIgnoreCase("n") || line.equalsIgnoreCase("no")) return false;
            out.println("Please answer 'y' or 'n' (or 'stop' to exit). ");
        }
    }

    public String promptLine(String message) {
        out.print(message);
        out.flush();
        String line = scanner.nextLine().trim();
        if (line.equalsIgnoreCase("stop")) exitHook.run();
        return line;
    }
}
