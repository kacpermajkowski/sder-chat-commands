package com.shutdowner.sder.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Persists custom chat commands locally in the host's config directory (never inside world save files).
 */
public final class SderConfigStore {
    private static final Logger LOGGER = LoggerFactory.getLogger(SderConfigStore.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path configFile;
    private final Map<String, CommandEntry> commands = new TreeMap<>();

    public SderConfigStore(Path configFile) {
        this.configFile = configFile;
    }

    public Path getConfigFile() {
        return configFile;
    }

    public synchronized void load() {
        commands.clear();
        if (!Files.exists(configFile)) {
            return;
        }
        try {
            String raw = Files.readString(configFile, StandardCharsets.UTF_8);
            if (raw.isBlank()) {
                return;
            }
            JsonElement rootElement = JsonParser.parseString(raw);
            if (!rootElement.isJsonObject()) {
                LOGGER.warn("Ignoring malformed sder config at {}: root is not a JSON object", configFile);
                return;
            }
            JsonObject root = rootElement.getAsJsonObject();
            JsonObject commandsObj = root.has("commands") && root.get("commands").isJsonObject()
                    ? root.getAsJsonObject("commands")
                    : root;

            for (Map.Entry<String, JsonElement> entry : commandsObj.entrySet()) {
                String name = entry.getKey();
                if (!CommandValidator.isValidCommandName(name) || !entry.getValue().isJsonObject()) {
                    LOGGER.warn("Skipping invalid command entry '{}' in {}", name, configFile);
                    continue;
                }
                JsonObject obj = entry.getValue().getAsJsonObject();
                String rawType = obj.has("effectType") && obj.get("effectType").isJsonPrimitive()
                        ? obj.get("effectType").getAsString()
                        : null;
                String params = obj.has("params") && obj.get("params").isJsonPrimitive()
                        ? obj.get("params").getAsString()
                        : null;
                Optional<EffectType> parsedType = EffectType.parse(rawType);
                if (parsedType.isEmpty() || params == null || params.isBlank()) {
                    LOGGER.warn("Skipping command '{}' with invalid effectType/params in {}", name, configFile);
                    continue;
                }
                commands.put(name, new CommandEntry(parsedType.get(), params));
            }
        } catch (IOException | JsonParseException ex) {
            LOGGER.error("Failed to load sder config from {}", configFile, ex);
        }
    }

    public synchronized void save() throws IOException {
        Path parent = configFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        JsonObject root = new JsonObject();
        JsonObject commandsObj = new JsonObject();
        for (Map.Entry<String, CommandEntry> entry : commands.entrySet()) {
            JsonObject item = new JsonObject();
            item.addProperty("effectType", entry.getValue().effectType().name());
            item.addProperty("params", entry.getValue().params());
            commandsObj.add(entry.getKey(), item);
        }
        root.add("commands", commandsObj);
        Files.writeString(configFile, GSON.toJson(root) + System.lineSeparator(), StandardCharsets.UTF_8);
    }

    /**
     * Adds or updates a command and persists the config immediately.
     *
     * @return {@code true} if an existing command was replaced, {@code false} if newly added.
     */
    public synchronized boolean set(String name, EffectType effectType, String params) throws IOException {
        if (!CommandValidator.isValidCommandName(name)) {
            throw new IllegalArgumentException("Invalid command name: " + name);
        }
        if (params == null || params.isBlank()) {
            throw new IllegalArgumentException("Effect params cannot be blank");
        }
        boolean existed = commands.containsKey(name);
        commands.put(name, new CommandEntry(effectType, params));
        save();
        return existed;
    }

    /**
     * Removes a command if present and persists the config immediately.
     *
     * @return {@code true} if the command existed and was removed.
     */
    public synchronized boolean unset(String name) throws IOException {
        if (commands.remove(name) == null) {
            return false;
        }
        save();
        return true;
    }

    public synchronized Optional<CommandEntry> get(String name) {
        return Optional.ofNullable(commands.get(name));
    }

    public synchronized Map<String, CommandEntry> list() {
        return Collections.unmodifiableMap(new TreeMap<>(commands));
    }
}
