package com.shutdowner.sder.config;

import java.util.Objects;

/**
 * Immutable definition of a configured chat command.
 */
public record CommandEntry(EffectType effectType, String params) {
    public CommandEntry {
        Objects.requireNonNull(effectType, "effectType");
        Objects.requireNonNull(params, "params");
    }
}
