package edu.estu.bim2005.cli;

import edu.estu.bim2005.annotation.Command;
import edu.estu.bim2005.exceptions.BusinessRuleException;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandDispatcherTest {

    static class SampleHandler {
        List<String> lastArgs;

        @Command(name = "greet", usage = "greet <name>", description = "Greets a guest")
        public void greet(List<String> args) {
            if (args.isEmpty()) {
                throw new BusinessRuleException("Name is required");
            }
            this.lastArgs = args;
        }
    }

    @Test
    void tokenizePreservesQuotedStrings() {
        List<String> tokens = CommandDispatcher.tokenize("guest add \"Hiranur Ersoy\" hira@estu.edu.tr \"Eskisehir Merkez\"");
        assertEquals(List.of("guest", "add", "Hiranur Ersoy", "hira@estu.edu.tr", "Eskisehir Merkez"), tokens);
    }

    @Test
    void tokenizeRejectsUnclosedQuote() {
        assertThrows(IllegalArgumentException.class, () -> CommandDispatcher.tokenize("guest add \"Unclosed"));
    }

    @Test
    void dispatchesAnnotatedCommandAndHandlesBusinessErrorsGracefully() {
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
        CommandDispatcher dispatcher = new CommandDispatcher(new PrintStream(outBuf), new PrintStream(errBuf));
        SampleHandler handler = new SampleHandler();
        dispatcher.register(handler);

        assertTrue(dispatcher.dispatch("greet \"Hiranur Ersoy\""));
        assertEquals(List.of("Hiranur Ersoy"), handler.lastArgs);

        assertTrue(dispatcher.dispatch("greet"));
        assertTrue(errBuf.toString(StandardCharsets.UTF_8).contains("Error: Name is required"));

        assertFalse(dispatcher.dispatch("exit"));
    }
}