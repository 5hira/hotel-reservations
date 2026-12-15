package edu.estu.bim2005.cli;

import edu.estu.bim2005.exceptions.CliUsageException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CliOptionsTest {

    @Test
    void defaultsApplyWhenNoArgsOrEnvProvided() {
        CliOptions opts = CliOptions.parse(new String[]{}, Map.of());
        assertFalse(opts.help());
        assertFalse(opts.version());
        assertEquals(Path.of("data"), opts.dataDir());
        assertEquals("file", opts.storage());
    }

    @Test
    void environmentVariableSetsDataDirUnlessOverriddenByFlag() {
        Map<String, String> env = Map.of("HOTEL_DATA_DIR", "env_dir");

        CliOptions fromEnv = CliOptions.parse(new String[]{}, env);
        assertEquals(Path.of("env_dir"), fromEnv.dataDir());

        CliOptions overridden = CliOptions.parse(new String[]{"--data-dir", "cli_dir"}, env);
        assertEquals(Path.of("cli_dir"), overridden.dataDir());
    }

    @Test
    void supportsEqualsSyntaxAndStorageNormalization() {
        CliOptions opts = CliOptions.parse(new String[]{"--storage=DB", "--data-dir=custom"}, Map.of());
        assertEquals("db", opts.storage());
        assertEquals(Path.of("custom"), opts.dataDir());
    }

    @Test
    void rejectsUnknownFlagsAndInvalidStorage() {
        assertThrows(CliUsageException.class, () -> CliOptions.parse(new String[]{"--bad-flag"}, Map.of()));
        assertThrows(CliUsageException.class, () -> CliOptions.parse(new String[]{"--storage", "xml"}, Map.of()));
        assertThrows(CliUsageException.class, () -> CliOptions.parse(new String[]{"--data-dir"}, Map.of()));
    }
}