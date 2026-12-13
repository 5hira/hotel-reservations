package edu.estu.bim2005;

import edu.estu.bim2005.cli.CliOptions;
import edu.estu.bim2005.exceptions.CliUsageException;

public class Main {
    public static void main(String[] args) {
        CliOptions options;
        try {
            options = CliOptions.parse(args);
        } catch (CliUsageException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(2);
            return;
        }

        if (options.help()) {
            System.out.print(CliOptions.helpText());
            System.exit(0);
            return;
        }

        if (options.version()) {
            System.out.println(CliOptions.versionText());
            System.exit(0);
            return;
        }

        System.out.printf("Hotel Reservations MIS initialized (storage=%s, dataDir=%s).%n",
                options.storage(), options.dataDir());
    }
}