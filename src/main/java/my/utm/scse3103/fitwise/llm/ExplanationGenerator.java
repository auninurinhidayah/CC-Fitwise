package my.utm.scse3103.fitwise.llm;

import java.util.List;

import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.OutfitRecommendation;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.RuleTrace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ExplanationGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExplanationGenerator.class);
    private static final String SYSTEM_PROMPT = """
            You are a helpful fashion stylist. Write 1-2 short sentences explaining why this outfit fits the user's request.
            Be concise and do not invent details. Use only facts included in the request and recommendation.
            Do not claim a budget is met unless the recommendation includes price information.
            """;

    private final LlmClient llmClient;
    private final TemplateExplainer templateExplainer;

    public ExplanationGenerator(LlmClient llmClient, TemplateExplainer templateExplainer) {
        this.llmClient = llmClient;
        this.templateExplainer = templateExplainer;
    }

    public String generate(OutfitRecommendation recommendation, RequestParser.ParsedRequest req) {
        if (recommendation == null) {
            if (req == null) {
                return "No suitable outfit recommendation available.";
            }
            String occasion = req.occasion() != null ? req.occasion() : "general";
            return "No exact outfit match was found in the wardrobe for this request, but the AI parsed your occasion as "
            + occasion + ".";
        }

        String userPrompt = buildUserPrompt(recommendation, req);
        try {
            String explanation = llmClient.complete(SYSTEM_PROMPT, userPrompt);
            if (explanation == null || explanation.isBlank()) {
                LOGGER.warn("LLM returned a blank explanation; using the template explanation.");
                return templateExplainer.explain(recommendation, req);
            }
            return explanation.trim();
        } catch (LlmClient.LlmException exception) {
            LOGGER.warn("LLM explanation failed; using the template explanation.", exception);
            return templateExplainer.explain(recommendation, req);
        }
    }

    private String buildUserPrompt(OutfitRecommendation recommendation, RequestParser.ParsedRequest req) {
        StringBuilder prompt = new StringBuilder("Request details:\n");
        if (req == null) {
            prompt.append("Parsed request: not available\n");
        } else {
            appendValue(prompt, "Occasion", req.occasion());
            appendValue(prompt, "Budget", req.budget() == null ? null : "RM" + req.budget());
            appendValue(prompt, "Style", req.style());
            String constraints = req.constraints() == null || req.constraints().isEmpty()
                    ? null
                    : String.join(", ", req.constraints());
            appendValue(prompt, "Constraints", constraints);
            appendValue(prompt, "Original request", req.rawPrompt());
        }

        prompt.append("\nRecommendation details:\n");
        prompt.append("Suitability score: ").append(recommendation.getScore()).append("/100\n");
        appendValue(prompt, "Reasoning summary", recommendation.getExplanation());

        List<ClothingItem> items = recommendation.getItems();
        if (items == null || items.isEmpty()) {
            prompt.append("Items: not available\n");
        } else {
            prompt.append("Items:\n");
            for (ClothingItem item : items) {
                if (item != null) {
                    appendItem(prompt, item);
                }
            }
        }

        List<RuleTrace> ruleTraces = recommendation.getRuleTraces();
        if (ruleTraces != null && !ruleTraces.isEmpty()) {
            prompt.append("Rule matches:\n");
            for (RuleTrace trace : ruleTraces) {
                if (trace != null) {
                    prompt.append("- ")
                            .append(trace.getRuleType()).append(" rule ")
                            .append(trace.getRuleName())
                            .append(" (match score ").append(trace.getMatchScore()).append("): ")
                            .append(trace.getExplanation()).append('\n');
                }
            }
        }
        return prompt.toString();
    }

    private void appendItem(StringBuilder prompt, ClothingItem item) {
        prompt.append("- ")
                .append(hasText(item.getName()) ? item.getName().trim() : "Unnamed item");
        appendField(prompt, "category", item.getCategory());
        appendField(prompt, "color", item.getColor());
        appendField(prompt, "fabric", item.getFabric());
        appendField(prompt, "coverage", item.getCoverage());
        prompt.append(", formality: ").append(item.getFormality())
                .append(", warmth: ").append(item.getWarmth())
                .append(", rain-safe: ").append(item.isRainSafe());
        if (item.getTags() != null && !item.getTags().isEmpty()) {
            prompt.append(", tags: ").append(String.join(", ", item.getTags()));
        }
        prompt.append('\n');
    }

    private void appendField(StringBuilder prompt, String label, String value) {
        if (hasText(value)) {
            prompt.append(", ").append(label).append(": ").append(value.trim());
        }
    }

    private void appendValue(StringBuilder prompt, String label, String value) {
        prompt.append(label).append(": ")
                .append(hasText(value) ? value.trim() : "not specified")
                .append('\n');
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
