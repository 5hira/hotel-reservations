package edu.estu.bim2005.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class ReplShell {

    private final CommandDispatcher dispatcher;
    private final InputStream in;
    private final PrintStream out;

    public ReplShell(CommandDispatcher dispatcher) {
        this(dispatcher, System.in, System.out);
    }

    public ReplShell(CommandDispatcher dispatcher, InputStream in, PrintStream out) {
        this.dispatcher = dispatcher;
        this.in = in;
        this.out = out;
    }

    public void run() {
        out.println("Hotel Reservations MIS Interactive Shell. Type 'help' for commands or 'exit' to quit.");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            while (true) {
                out.print("hotel> ");
                out.flush();
                String line = reader.readLine();
                if (!dispatcher.dispatch(line)) {
                    break;
                }
            }
        } catch (IOException e) {
            System.err.println("I/O error reading command: " + e.getMessage());
        }
        out.println("Goodbye.");
    }
}