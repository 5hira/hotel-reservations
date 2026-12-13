package edu.estu.bim2005.cli;

import edu.estu.bim2005.exceptions.CliUsageException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

public record CliOptions(
    boolean help,
    boolean version,
    Path dataDir,
    String storage
) {
    public static final String APP_NAME = "Hotel Reservations MIS";
    public static final String APP_VERSION = "1.0.0";
    public static final String ENV_DATA_DIR = "HOTEL_DATA_DIR";
    public static final String DEFAULT_DATA_DIR = "data";
    public static final String DEFAULT_STORAGE = "file";

    public static CliOptions parse(String[] args) {
        return parse(args, System.getenv());
    }

    public static CliOptions parse(String[] args, Map<String, String> env) {
        boolean help = false;
        boolean version = false;
        String envDir = env != null ? env.get(ENV_DATA_DIR) : null;
        Path dataDir = (envDir != null && !envDir.isBlank())
                ? Path.of(envDir.trim())
                : Path.of(DEFAULT_DATA_DIR);
        String storage = DEFAULT_STORAGE;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("-h".equals(arg) || "--help".equals(arg)) {
                help = true;
            } else if ("-v".equals(arg) || "--version".equals(arg)) {
                version = true;
            } else if ("--data-dir".equals(arg)) {
                if (i + 1 >= args.length || args[i + 1].isBlank()) {
                    throw new CliUsageException("--data-dir requires a directory path. Try --help.");
                }
                dataDir = Path.of(args[++i].trim());
            } else if (arg.startsWith("--data-dir=")) {
                String value = arg.substring("--data-dir=".length()).trim();
                if (value.isEmpty()) {
                    throw new CliUsageException("--data-dir requires a non-empty path. Try --help.");
                }
                dataDir = Path.of(value);
            } else if ("--storage".equals(arg)) {
                if (i + 1 >= args.length) {
                    throw new CliUsageException("--storage requires 'file' or 'db'. Try --help.");
                }
                storage = validateStorage(args[++i]);
            } else if (arg.startsWith("--storage=")) {
                storage = validateStorage(arg.substring("--storage=".length()));
            } else {
                throw new CliUsageException("Unknown option: " + arg + ". Try --help.");
            }
        }
        return new CliOptions(help, version, dataDir, storage);
    }

    private static String validateStorage(String raw) {
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!"file".equals(normalized) && !"db".equals(normalized)) {
            throw new CliUsageException("--storage expects 'file' or 'db', got: " + raw + ". Try --help.");
        }
        return normalized;
    }

    public static String versionText() {
        return APP_NAME + " v" + APP_VERSION;
    }

    public static String helpText() {
        return """
               Hotel Reservations MIS (v1.0.0)
               Usage: java -jar target/hotel.jar [options]

               Options:
                 -h, --help              Show this help message and exit
                 -v, --version           Show version information and exit
                 --data-dir <path>       Directory for data files/DB (default: $HOTEL_DATA_DIR or ./data)
                 --storage <file|db>     Storage backend: 'file' (JSON) or 'db' (SQLite) (default: file)
               """;
    }
}