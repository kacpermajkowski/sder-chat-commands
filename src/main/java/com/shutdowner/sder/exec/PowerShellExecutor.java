package com.shutdowner.sder.exec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Executes PowerShell commands asynchronously on the host machine.
 */
public final class PowerShellExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger(PowerShellExecutor.class);
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "sder-powershell-exec");
        thread.setDaemon(true);
        return thread;
    });

    private PowerShellExecutor() {
    }

    public record ExecutionResult(int exitCode, String output) {
    }

    public static CompletableFuture<ExecutionResult> executeAsync(String command) {
        return CompletableFuture.supplyAsync(() -> executeBlocking(command), EXECUTOR);
    }

    static ExecutionResult executeBlocking(String command) {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String executable = osName.contains("win") ? "powershell.exe" : "pwsh";

        ProcessBuilder builder = new ProcessBuilder(
                executable,
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy", "Bypass",
                "-Command", command
        );
        builder.redirectErrorStream(true);

        try {
            Process process = builder.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!output.isEmpty()) {
                        output.append(System.lineSeparator());
                    }
                    output.append(line);
                }
            }
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                LOGGER.warn("PowerShell command '{}' exited with code {}: {}", command, exitCode, output);
            } else {
                LOGGER.info("PowerShell command '{}' completed with exit code 0", command);
            }
            return new ExecutionResult(exitCode, output.toString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            LOGGER.error("Interrupted while running PowerShell command '{}'", command, ex);
            return new ExecutionResult(-1, ex.getMessage());
        } catch (IOException ex) {
            LOGGER.error("Failed to execute PowerShell command '{}'", command, ex);
            return new ExecutionResult(-1, ex.getMessage());
        }
    }
}
