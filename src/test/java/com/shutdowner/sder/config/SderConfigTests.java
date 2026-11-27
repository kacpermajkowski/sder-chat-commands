package com.shutdowner.sder.config;

import com.shutdowner.sder.exec.PowerShellExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SderConfigTests {

    @Test
    void effectTypeParsesCaseInsensitively() {
        assertEquals(Optional.of(EffectType.SYSTEM), EffectType.parse("SYSTEM"));
        assertEquals(Optional.of(EffectType.SYSTEM), EffectType.parse("system"));
        assertEquals(Optional.of(EffectType.SYSTEM), EffectType.parse("SyStEm"));
        assertEquals(Optional.of(EffectType.MESSAGE), EffectType.parse("message"));
        assertEquals(Optional.of(EffectType.COMMAND), EffectType.parse("Command"));
        assertEquals(Optional.empty(), EffectType.parse("unknown"));
        assertEquals(Optional.empty(), EffectType.parse(" "));
        assertEquals(Optional.empty(), EffectType.parse(null));
    }

    @Test
    void commandNameValidationAcceptsLowercaseLettersAndHyphensOnly() {
        assertTrue(CommandValidator.isValidCommandName("shutdown"));
        assertTrue(CommandValidator.isValidCommandName("turn-off-pc"));
        assertTrue(CommandValidator.isValidCommandName("a"));

        assertFalse(CommandValidator.isValidCommandName(""));
        assertFalse(CommandValidator.isValidCommandName(null));
        assertFalse(CommandValidator.isValidCommandName("Shutdown"));
        assertFalse(CommandValidator.isValidCommandName("shut down"));
        assertFalse(CommandValidator.isValidCommandName("shut_down"));
        assertFalse(CommandValidator.isValidCommandName("shut1"));
        assertFalse(CommandValidator.isValidCommandName("!shutdown"));
    }

    @Test
    void triggerExtractionRequiresExactBangCommand() {
        assertEquals(Optional.of("shutdown"), CommandValidator.extractTriggerCommandName("!shutdown"));
        assertEquals(Optional.of("turn-off"), CommandValidator.extractTriggerCommandName("!turn-off"));

        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName("shutdown"));
        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName("!"));
        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName("!shutdown now"));
        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName("!shutdown "));
        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName(" !shutdown"));
        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName("!Shutdown"));
        assertEquals(Optional.empty(), CommandValidator.extractTriggerCommandName(null));
    }

    @Test
    void configStorePersistsLocallyAndSupportsSetUnsetList(@TempDir Path tempDir) throws IOException {
        Path configFile = tempDir.resolve("config").resolve("sder.json");
        SderConfigStore store = new SderConfigStore(configFile);
        store.load();
        assertTrue(store.list().isEmpty());

        assertFalse(store.set("shutdown", EffectType.SYSTEM, "Stop-Computer -Force"));
        assertFalse(store.set("hello", EffectType.MESSAGE, "Hi friends!"));
        assertFalse(store.set("day", EffectType.COMMAND, "time set day"));
        assertTrue(Files.exists(configFile));

        // Updating an existing command returns true
        assertTrue(store.set("hello", EffectType.MESSAGE, "Updated message"));

        // Reload in a fresh store instance to verify persistence
        SderConfigStore reloaded = new SderConfigStore(configFile);
        reloaded.load();

        assertEquals(List.of("day", "hello", "shutdown"), List.copyOf(reloaded.list().keySet()));
        assertEquals(new CommandEntry(EffectType.SYSTEM, "Stop-Computer -Force"), reloaded.get("shutdown").orElseThrow());
        assertEquals(new CommandEntry(EffectType.MESSAGE, "Updated message"), reloaded.get("hello").orElseThrow());
        assertEquals(new CommandEntry(EffectType.COMMAND, "time set day"), reloaded.get("day").orElseThrow());

        assertTrue(reloaded.unset("hello"));
        assertFalse(reloaded.unset("hello"));

        SderConfigStore afterUnset = new SderConfigStore(configFile);
        afterUnset.load();
        assertTrue(afterUnset.get("hello").isEmpty());
        assertEquals(2, afterUnset.list().size());
    }

    @Test
    void configStoreSkipsInvalidEntriesWhenLoadingHandEditedJson(@TempDir Path tempDir) throws IOException {
        Path configFile = tempDir.resolve("sder.json");
        Files.writeString(configFile, """
                {
                  "commands": {
                    "BadName": { "effectType": "MESSAGE", "params": "nope" },
                    "valid-cmd": { "effectType": "system", "params": "Write-Output ok" },
                    "missing-params": { "effectType": "COMMAND", "params": "   " }
                  }
                }
                """, StandardCharsets.UTF_8);

        SderConfigStore store = new SderConfigStore(configFile);
        store.load();

        assertEquals(1, store.list().size());
        assertEquals(new CommandEntry(EffectType.SYSTEM, "Write-Output ok"), store.get("valid-cmd").orElseThrow());
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void powerShellExecutorRunsCommandOnWindows() throws Exception {
        PowerShellExecutor.ExecutionResult result = PowerShellExecutor.executeAsync("Write-Output 'sder-ok'").get();
        assertEquals(0, result.exitCode());
        assertEquals("sder-ok", result.output().trim());
    }
}
