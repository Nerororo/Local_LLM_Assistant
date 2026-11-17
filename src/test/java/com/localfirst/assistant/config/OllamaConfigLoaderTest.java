package com.localfirst.assistant.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Offline tests runnable with javac/java until the application build is introduced. */
public final class OllamaConfigLoaderTest {
    private final OllamaConfigLoader loader = new OllamaConfigLoader();
    private final String template;
    private final Path root;

    private OllamaConfigLoaderTest() throws IOException {
        template = Files.readString(Path.of(".env.local.example"), StandardCharsets.UTF_8);
        Files.createDirectories(Path.of("build"));
        root = Files.createTempDirectory(Path.of("build"), "ollama-config-test-");
    }

    public static void main(String[] args) throws IOException {
        var test = new OllamaConfigLoaderTest();
        test.confirmedSettings();
        test.environmentOverridesFile();
        test.literalSyntax();
        test.environmentWithoutFile();
        test.requiredKeyHasNoDefault();
        test.invalidTypes();
        test.duplicateKey();
        test.immutableOptions();
        System.out.println("PASS: 8 Ollama configuration tests");
    }

    private void confirmedSettings() throws IOException {
        write(template);
        OllamaConfig config = loader.load(root, Map.of());
        equal(config.server().environment(), Map.of(
                "OLLAMA_HOST", "http://127.0.0.1:11434",
                "OLLAMA_CONTEXT_LENGTH", "27648",
                "OLLAMA_KV_CACHE_TYPE", "q8_0",
                "OLLAMA_FLASH_ATTENTION", "1",
                "OLLAMA_NUM_PARALLEL", "1",
                "OLLAMA_MAX_LOADED_MODELS", "1"));
        equal(config.request().model(),
                "hf.co/unsloth/Qwen3.8-27B-GGUF:Qwen3.8-27B-UD-Q3_K_XL.gguf");
        equal(config.request().apiParameters(), Map.of(
                "model", config.request().model(), "think", true,
                "options", Map.of("num_ctx", 27648, "temperature", 1.0,
                        "top_p", 0.95, "top_k", 20, "min_p", 0.0,
                        "presence_penalty", 0.0, "repeat_penalty", 1.0)));
    }

    private void environmentOverridesFile() throws IOException {
        OllamaConfig config = loader.load(root, Map.of(
                "OLLAMA_CONTEXT_LENGTH", "8192", "QWEN_TEMPERATURE", "0.5",
                "OLLAMA_FLASH_ATTENTION", "false", "QWEN_THINKING", "0"));
        equal(config.server().contextLength(), 8192);
        equal(config.request().options().get("num_ctx"), 8192);
        equal(config.request().options().get("temperature"), 0.5);
        equal(config.server().environment().get("OLLAMA_FLASH_ATTENTION"), "0");
        equal(config.request().thinking(), false);
    }

    private void literalSyntax() throws IOException {
        write("\uFEFF# UTF-8 BOM\n\n" + template
                .replace("QWEN_TOP_K=20", "QWEN_TOP_K = '20' # comment")
                .replace("QWEN_MIN_P=0.0", "QWEN_MIN_P=0.0 # comment")
                .replace("OLLAMA_MODEL=hf.co/unsloth/Qwen3.8-27B-GGUF:Qwen3.8-27B-UD-Q3_K_XL.gguf",
                        "OLLAMA_MODEL=\"literal\\path=${UNCHANGED}=#tag\""));
        OllamaConfig config = loader.load(root, Map.of());
        equal(config.request().options().get("top_k"), 20);
        equal(config.request().model(), "literal\\path=${UNCHANGED}=#tag");
    }

    private void environmentWithoutFile() throws IOException {
        write(template);
        OllamaConfig original = loader.load(root, Map.of());
        Map<String, String> environment = new java.util.HashMap<>(original.server().environment());
        environment.putAll(Map.of("OLLAMA_MODEL", original.request().model(),
                "QWEN_THINKING", "true", "QWEN_TEMPERATURE", "1.0",
                "QWEN_TOP_P", "0.95", "QWEN_TOP_K", "20", "QWEN_MIN_P", "0.0",
                "QWEN_PRESENCE_PENALTY", "0.0", "QWEN_REPEAT_PENALTY", "1.0"));
        Files.delete(root.resolve(".env.local"));
        equal(loader.load(root, environment), original);
    }

    private void requiredKeyHasNoDefault() throws IOException {
        write(template.replace("OLLAMA_KV_CACHE_TYPE=q8_0", ""));
        expectInvalid(Map.of(), "OLLAMA_KV_CACHE_TYPE");
    }

    private void invalidTypes() throws IOException {
        write(template);
        expectInvalid(Map.of("QWEN_THINKING", "maybe"), "QWEN_THINKING");
        expectInvalid(Map.of("QWEN_TOP_K", "twenty"), "QWEN_TOP_K");
        expectInvalid(Map.of("QWEN_TEMPERATURE", "NaN"), "QWEN_TEMPERATURE");
    }

    private void duplicateKey() throws IOException {
        write(template + "\nQWEN_TOP_K=10\n");
        expectInvalid(Map.of(), "duplicate key");
    }

    private void immutableOptions() throws IOException {
        write(template);
        try {
            loader.load(root, Map.of()).request().options().put("num_ctx", 1);
            throw new AssertionError("Request settings must be immutable");
        } catch (UnsupportedOperationException expected) {
            // A component cannot change the configuration shared by another component.
        }
    }

    private void expectInvalid(Map<String, String> environment, String messagePart) throws IOException {
        try {
            loader.load(root, environment);
            throw new AssertionError("Expected invalid configuration");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains(messagePart)) {
                throw new AssertionError("Unexpected configuration error", expected);
            }
        }
    }

    private void write(String contents) throws IOException {
        Files.writeString(root.resolve(".env.local"), contents, StandardCharsets.UTF_8);
    }

    private static void equal(Object actual, Object expected) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
