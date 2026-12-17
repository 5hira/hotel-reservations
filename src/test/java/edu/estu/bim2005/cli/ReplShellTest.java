package edu.estu.bim2005.cli;

import edu.estu.bim2005.annotation.Command;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReplShellTest {

    static class PingCommand {
        final List<String> calls = new ArrayList<>();

        @Command(name = "ping", usage = "ping [msg]", description = "Records ping invocations")
        public void ping(List<String> args) {
            calls.add(String.join(" ", args));
        }
    }

    @Test
    void executesCommandsInOrderAndExitsOnExitCommand() {
        String scriptedInput = String.join("\n",
                "ping first",
                "ping \"second call\"",
                "exit",
                "ping ignored-after-exit"
        ) + "\n";

        ByteArrayInputStream in = new ByteArrayInputStream(scriptedInput.getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBuf, true, StandardCharsets.UTF_8);

        CommandDispatcher dispatcher = new CommandDispatcher(out, out);
        PingCommand ping = new PingCommand();
        dispatcher.register(ping);

        new ReplShell(dispatcher, in, out).run();

        assertEquals(List.of("first", "second call"), ping.calls);
        String transcript = outBuf.toString(StandardCharsets.UTF_8);
        assertTrue(transcript.contains("hotel> "));
        assertTrue(transcript.contains("Goodbye."));
    }

    @Test
    void exitsCleanlyOnEofWithoutExplicitExitCommand() {
        ByteArrayInputStream in = new ByteArrayInputStream("ping eof-test\n".getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBuf, true, StandardCharsets.UTF_8);

        CommandDispatcher dispatcher = new CommandDispatcher(out, out);
        PingCommand ping = new PingCommand();
        dispatcher.register(ping);

        new ReplShell(dispatcher, in, out).run();

        assertEquals(List.of("eof-test"), ping.calls);
        assertTrue(outBuf.toString(StandardCharsets.UTF_8).endsWith("Goodbye." + System.lineSeparator()));
    }
}