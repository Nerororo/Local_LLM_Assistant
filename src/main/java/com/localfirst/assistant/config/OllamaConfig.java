package com.localfirst.assistant.config;

import java.util.Map;

/** Shared configuration for the future Planner and LOCAL Worker adapters. */
public record OllamaConfig(ServerSettings server, RequestSettings request) {

    public record ServerSettings(
            String host,
            int contextLength,
            String kvCacheType,
            boolean flashAttention,
            int parallel,
            int maxLoadedModels) {

        /** Apply to ProcessBuilder.environment() before starting ollama serve. */
        public Map<String, String> environment() {
            return Map.of(
                    "OLLAMA_HOST", host,
                    "OLLAMA_CONTEXT_LENGTH", Integer.toString(contextLength),
                    "OLLAMA_KV_CACHE_TYPE", kvCacheType,
                    "OLLAMA_FLASH_ATTENTION", flashAttention ? "1" : "0",
                    "OLLAMA_NUM_PARALLEL", Integer.toString(parallel),
                    "OLLAMA_MAX_LOADED_MODELS", Integer.toString(maxLoadedModels));
        }
    }

    public record RequestSettings(String model, boolean thinking, Map<String, Object> options) {
        public RequestSettings {
            options = Map.copyOf(options);
        }

        /** Add messages/prompt, schema, stream and task budgets in the calling adapter. */
        public Map<String, Object> apiParameters() {
            return Map.of("model", model, "think", thinking, "options", options);
        }
    }
}
