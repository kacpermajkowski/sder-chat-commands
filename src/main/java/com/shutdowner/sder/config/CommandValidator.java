package com.shutdowner.sder.config;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Validates command names, parameters, and chat trigger matching.
 */
public final class CommandValidator {
    private static final Pattern COMMAND_NAME_PATTERN = Pattern.compile("^[a-z-]+$");

    private CommandValidator() {
    }

    /**
     * Returns true if {@code name} consists strictly of lowercase letters (a-z) and hyphens (-) with no whitespace.
     */
    public static boolean isValidCommandName(String name) {
        return name != null && !name.isEmpty() && COMMAND_NAME_PATTERN.matcher(name).matches();
    }

    /**
     * Extracts the command name from an exact {@code !<command>} chat message, or empty if the message is not a valid trigger.
     */
    public static Optional<String> extractTriggerCommandName(String rawChatMessage) {
        if (rawChatMessage == null || rawChatMessage.length() < 2 || rawChatMessage.charAt(0) != '!') {
            return Optional.empty();
        }
        String candidate = rawChatMessage.substring(1);
        if (!isValidCommandName(candidate)) {
            return Optional.empty();
        }
        return Optional.of(candidate);
    }
}
