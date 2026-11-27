package com.shutdowner.sder.config;

import java.util.Locale;
import java.util.Optional;

/**
 * Supported effect types for custom chat commands.
 */
public enum EffectType {
    SYSTEM,
    MESSAGE,
    COMMAND;

    /**
     * Parses an effect type case-insensitively.
     */
    public static Optional<EffectType> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(EffectType.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
