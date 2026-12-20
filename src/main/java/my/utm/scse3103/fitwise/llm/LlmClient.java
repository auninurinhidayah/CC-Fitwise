package my.utm.scse3103.fitwise.llm;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LlmClient {

    private final String apiUrl;
    private final String apiKey;
    private final String model;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public LlmClient(
            @Value("${llm.api.url:}") String apiUrl,
            @Value("${llm.api.key:}") String apiKey,
            @Value("${llm.api.model:placeholder-model}") String model) {
        this.apiUrl = apiUrl;
        this.apiKey = apiKey;
        this.model = model == null || model.isBlank() ? "placeholder-model" : model;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public String complete(String systemPrompt, String userPrompt) {
        if (apiUrl == null || apiUrl.isBlank()) {
            throw new LlmException("Missing required configuration: llm.api.url");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new LlmException("Missing required configuration: llm.api.key");
        }
        if (systemPrompt == null || userPrompt == null) {
            throw new LlmException("System and user prompts must not be null");
        }

        URI endpoint;
        try {
            endpoint = URI.create(apiUrl.trim());
        } catch (IllegalArgumentException exception) {
            throw new LlmException("Invalid configuration: llm.api.url", exception);
        }

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));

        String jsonBody;
        try {
            jsonBody = objectMapper.writeValueAsString(requestBody);
        } catch (JsonProcessingException exception) {
            throw new LlmException("Could not serialize the LLM request", exception);
        }

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(25))
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();
        } catch (IllegalArgumentException exception) {
            throw new LlmException("Invalid configuration: llm.api.url", exception);
        }

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException exception) {
            throw new LlmException("The LLM API request timed out", exception);
        } catch (IOException exception) {
            throw new LlmException("Could not send the request to the LLM API", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new LlmException("The LLM API request was interrupted", exception);
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new LlmException("The LLM API returned HTTP status " + response.statusCode());
        }

        try {
            JsonNode responseJson = objectMapper.readTree(response.body());
            JsonNode content = responseJson == null
                    ? null
                    : responseJson.path("choices").path(0).path("message").path("content");
            if (content == null || !content.isTextual()) {
                throw new LlmException("The LLM API response is missing assistant reply text");
            }
            return content.textValue();
        } catch (JsonProcessingException exception) {
            throw new LlmException("The LLM API returned invalid JSON", exception);
        }
    }

    public static class LlmException extends RuntimeException {
        public LlmException(String message) {
            super(message);
        }

        public LlmException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
