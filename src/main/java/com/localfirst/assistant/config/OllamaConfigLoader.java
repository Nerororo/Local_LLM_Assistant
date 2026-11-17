package com.localfirst.assistant.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Loads literal dotenv values without modifying the JVM or system environment. */
public final class OllamaConfigLoader {

    public OllamaConfig load(Path assistantRoot) throws IOException {
        return load(assistantRoot, System.getenv());
    }

    /** Explicit environment input also allows deterministic, offline tests. */
    public OllamaConfig load(Path assistantRoot, Map<String, String> environment) throws IOException {
        Path file = assistantRoot.resolve(".env.local");
        Map<String, String> values = new LinkedHashMap<>();
        if (Files.exists(file)) {
            values.putAll(readFile(file));
        }
        values.putAll(environment);

        var server = new OllamaConfig.ServerSettings(
                required(values, "OLLAMA_HOST"),
                integer(values, "OLLAMA_CONTEXT_LENGTH"),
                required(values, "OLLAMA_KV_CACHE_TYPE"),
                bool(values, "OLLAMA_FLASH_ATTENTION"),
                integer(values, "OLLAMA_NUM_PARALLEL"),
                integer(values, "OLLAMA_MAX_LOADED_MODELS"));

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("num_ctx", server.contextLength());
        options.put("temperature", decimal(values, "QWEN_TEMPERATURE"));
        options.put("top_p", decimal(values, "QWEN_TOP_P"));
        options.put("top_k", integer(values, "QWEN_TOP_K"));
        options.put("min_p", decimal(values, "QWEN_MIN_P"));
        options.put("presence_penalty", decimal(values, "QWEN_PRESENCE_PENALTY"));
        options.put("repeat_penalty", decimal(values, "QWEN_REPEAT_PENALTY"));

        var request = new OllamaConfig.RequestSettings(
                required(values, "OLLAMA_MODEL"), bool(values, "QWEN_THINKING"), options);
        return new OllamaConfig(server, request);
    }

    private Map<String, String> readFile(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator < 1) {
                throw new IllegalArgumentException("Expected KEY=value at .env.local line " + (i + 1));
            }
            String key = line.substring(0, separator).trim();
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*") || values.containsKey(key)) {
                throw new IllegalArgumentException("Invalid or duplicate key at .env.local line " + (i + 1));
            }
            values.put(key, literal(line.substring(separator + 1).trim(), i + 1));
        }
        return values;
    }

    private String literal(String value, int lineNumber) {
        if (value.startsWith("\"") || value.startsWith("'")) {
            char quote = value.charAt(0);
            int end = value.indexOf(quote, 1);
            if (end < 0) {
                throw new IllegalArgumentException("Unclosed quote at .env.local line " + lineNumber);
            }
            String suffix = value.substring(end + 1).trim();
            if (!suffix.isEmpty() && !suffix.startsWith("#")) {
                throw new IllegalArgumentException("Unexpected text at .env.local line " + lineNumber);
            }
            return value.substring(1, end);
        }
        // An unquoted # begins a comment only after whitespace.
        return value.replaceFirst("\\s+#.*$", "").trim();
    }

    private String required(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing configuration key " + key);
        }
        return value.trim();
    }

    private int integer(Map<String, String> values, String key) {
        try {
            return Integer.parseInt(required(values, key));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Expected an integer for " + key);
        }
    }

    private double decimal(Map<String, String> values, String key) {
        try {
            double value = Double.parseDouble(required(values, key));
            if (!Double.isFinite(value)) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Expected a finite number for " + key);
        }
    }

    private boolean bool(Map<String, String> values, String key) {
        String value = required(values, key);
        if ("true".equalsIgnoreCase(value) || "1".equals(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value) || "0".equals(value)) {
            return false;
        }
        throw new IllegalArgumentException("Expected true/false or 1/0 for " + key);
    }
}
