package my.utm.scse3103.fitwise.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class BaselineChatbot {

    private static final Logger LOGGER = LoggerFactory.getLogger(BaselineChatbot.class);
    private static final String SYSTEM_PROMPT =
            "You are a helpful assistant. Suggest an outfit.";
    private static final String FALLBACK_RESPONSE =
        "Try a simple casual outfit with comfortable basics that suits the weather.";

    private final LlmClient llmClient;

    public BaselineChatbot(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public String respond(String scenario) {
        if (scenario == null || scenario.isBlank()) {
            return "";
        }

        String userPrompt = "Suggest an outfit for: " + scenario;
        try {
            String response = llmClient.complete(SYSTEM_PROMPT, userPrompt);
            return response == null ? "" : response.trim();
        } catch (LlmClient.LlmException exception) {
            LOGGER.warn("LLM baseline response failed; using the fallback response.", exception);
            return FALLBACK_RESPONSE;
        }
    }
}
