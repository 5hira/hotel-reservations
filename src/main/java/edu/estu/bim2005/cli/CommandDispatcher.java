package edu.estu.bim2005.cli;

import edu.estu.bim2005.annotation.Command;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CommandDispatcher {

    private record RegisteredCommand(Object target, Method method, Command meta) {}

    private final Map<String, RegisteredCommand> commands = new LinkedHashMap<>();
    private final PrintStream out;
    private final PrintStream err;

    public CommandDispatcher() {
        this(System.out, System.err);
    }

    public CommandDispatcher(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
    }

    public void register(Object handler) {
        for (Method method : handler.getClass().getDeclaredMethods()) {
            Command meta = method.getAnnotation(Command.class);
            if (meta != null) {
                method.setAccessible(true);
                commands.put(meta.name().toLowerCase(Locale.ROOT), new RegisteredCommand(handler, method, meta));
            }
        }
    }

    public boolean dispatch(String rawLine) {
        if (rawLine == null) {
            return false;
        }
        String trimmed = rawLine.trim();
        if (trimmed.isEmpty()) {
            return true;
        }

        List<String> tokens;
        try {
            tokens = tokenize(trimmed);
        } catch (IllegalArgumentException e) {
            err.println("Syntax error: " + e.getMessage());
            return true;
        }

        String cmdName = tokens.get(0).toLowerCase(Locale.ROOT);
        if ("exit".equals(cmdName) || "quit".equals(cmdName)) {
            return false;
        }
        if ("help".equals(cmdName)) {
            printHelp();
            return true;
        }

        RegisteredCommand registered = commands.get(cmdName);
        if (registered == null) {
            err.println("Unknown command: '" + tokens.get(0) + "'. Type 'help' to see available commands.");
            return true;
        }

        List<String> args = tokens.subList(1, tokens.size());
        try {
            registered.method().invoke(registered.target(), args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof NumberFormatException) {
                err.println("Error: Invalid number format (" + cause.getMessage() + "). Usage: " + registered.meta().usage());
            } else if (cause instanceof DateTimeParseException) {
                err.println("Error: Invalid date format. Expected YYYY-MM-DD. Usage: " + registered.meta().usage());
            } else {
                err.println("Error: " + cause.getMessage());
            }
        } catch (ReflectiveOperationException e) {
            err.println("Internal command dispatch error: " + e.getMessage());
        }
        return true;
    }

    public void printHelp() {
        out.println("Available Commands:");
        out.printf("  %-58s %s%n", "help", "Show this command reference");
        for (RegisteredCommand rc : commands.values()) {
            String usage = rc.meta().usage().isBlank() ? rc.meta().name() : rc.meta().usage();
            out.printf("  %-58s %s%n", usage, rc.meta().description());
        }
        out.printf("  %-58s %s%n", "exit | quit", "Save pending data and exit the application");
    }

    public static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean tokenStarted = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                    tokenStarted = true;
                } else if (Character.isWhitespace(c)) {
                    if (tokenStarted) {
                        tokens.add(current.toString());
                        current.setLength(0);
                        tokenStarted = false;
                    }
                } else {
                    current.append(c);
                    tokenStarted = true;
                }
            }
        }

        if (inQuotes) {
            throw new IllegalArgumentException("Unclosed double quote in command.");
        }
        if (tokenStarted) {
            tokens.add(current.toString());
        }
        return tokens;
    }
}