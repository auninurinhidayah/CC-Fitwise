package my.utm.scse3103.fitwise.llm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import my.utm.scse3103.fitwise.model.Vocabulary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RequestParser {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestParser.class);
    private static final String SYSTEM_PROMPT = """
            Extract outfit request details from the user's text.
            Respond with STRICT JSON only, without markdown or extra text.
            Include exactly these fields: occasion, budget, style, constraints.
            Use a string or null for occasion and style, a number or null for budget,
            and an array of strings for constraints (use [] if there are none).
            Choose occasion from: %s. Use null when no occasion is clear.
            """.formatted(String.join(", ", Vocabulary.OCCASION_TAGS));
    private static final List<String> STYLE_KEYWORDS = List.of(
            "business casual", "smart casual", "minimalist", "streetwear",
            "bohemian", "preppy", "elegant", "classic", "sporty",
            "modest", "casual", "formal", "traditional");
    private static final List<String> CONSTRAINT_KEYWORDS = List.of(
            "rain-safe", "waterproof", "breathable", "lightweight",
            "comfortable", "long sleeves", "full coverage", "no heels",
            "no denim", "avoid black", "no black", "modest", "warm");
    private static final Pattern CURRENCY_BUDGET =
            Pattern.compile("(?i)(?:RM\\s*|\\$\\s*)(\\d+(?:,\\d{3})*(?:\\.\\d+)?)");
    private static final Pattern LIMIT_BUDGET = Pattern.compile(
            "(?i)\\b(?:under|below|less\\s+than|up\\s+to|maximum|max|budget(?:\\s+(?:of|is))?)"
                    + "\\s+(?:RM\\s*|\\$\\s*)?(\\d+(?:,\\d{3})*(?:\\.\\d+)?)\\b");

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RequestParser(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public ParsedRequest parse(String rawPrompt) {
        String prompt = rawPrompt == null ? "" : rawPrompt;
        try {
            String response = llmClient.complete(SYSTEM_PROMPT, prompt);
            return parseResponse(response, prompt);
        } catch (LlmClient.LlmException | JsonProcessingException | IllegalArgumentException exception) {
            LOGGER.warn("LLM request parsing failed; using keyword fallback.", exception);
            return parseFallback(prompt);
        }
    }

    private ParsedRequest parseResponse(String response, String rawPrompt)
            throws JsonProcessingException {
        JsonNode root = objectMapper.readTree(response);
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("Expected a JSON object from the LLM");
        }

        String occasion = readText(root, "occasion");
        Double budget = readBudget(root.get("budget"));
        String style = readText(root, "style");
        List<String> constraints = readConstraints(root.get("constraints"));
        return new ParsedRequest(occasion, budget, style, constraints, rawPrompt);
    }

    private String readText(JsonNode root, String fieldName) {
        JsonNode value = root.get(fieldName);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw new IllegalArgumentException("Expected '" + fieldName + "' to be a string or null");
        }
        String text = value.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private Double readBudget(JsonNode value) {
        if (value == null || value.isNull()) {
            return null;
        }

        double budget;
        if (value.isNumber()) {
            budget = value.doubleValue();
        } else if (value.isTextual()) {
            String text = value.asText().trim().replaceFirst("(?i)^RM\\s*", "")
                    .replace("$", "").replace(",", "");
            if (text.isEmpty()) {
                return null;
            }
            budget = Double.parseDouble(text);
        } else {
            throw new IllegalArgumentException("Expected 'budget' to be a number or null");
        }
        if (!Double.isFinite(budget)) {
            throw new IllegalArgumentException("Expected 'budget' to be finite");
        }
        return budget;
    }

    private List<String> readConstraints(JsonNode value) {
        if (value == null || value.isNull()) {
            return List.of();
        }
        if (!value.isArray()) {
            throw new IllegalArgumentException("Expected 'constraints' to be an array");
        }

        List<String> constraints = new ArrayList<>();
        for (JsonNode constraint : value) {
            if (!constraint.isTextual()) {
                throw new IllegalArgumentException("Expected every constraint to be a string");
            }
            constraints.add(constraint.asText());
        }
        return List.copyOf(constraints);
    }

    private ParsedRequest parseFallback(String rawPrompt) {
        String normalizedPrompt = normalize(rawPrompt);
        return new ParsedRequest(
                findOccasion(normalizedPrompt),
                findBudget(rawPrompt),
                findKeyword(normalizedPrompt, STYLE_KEYWORDS),
                findKeywords(normalizedPrompt, CONSTRAINT_KEYWORDS),
                rawPrompt);
    }

    private String findOccasion(String normalizedPrompt) {
        List<String> occasions = Vocabulary.OCCASION_TAGS.stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
        String match = findKeyword(normalizedPrompt, occasions);
        if (match != null) {
            return match;
        }
        if (containsAny(normalizedPrompt, "job interview", "office outfit", "work meeting")) {
            return "Business Casual";
        }
        if (containsAny(normalizedPrompt, "wedding", "gala", "formal event")) {
            return "Formal";
        }
        if (containsAny(normalizedPrompt, "gym", "workout", "running", "exercise")) {
            return "Sportswear";
        }
        if (containsAny(normalizedPrompt, "festival", "festive", "traditional")) {
            return "Traditional / Festive";
        }
        if (containsAny(normalizedPrompt, "weekend", "everyday", "brunch")) {
            return "Casual";
        }
        return null;
    }

    private Double findBudget(String rawPrompt) {
        Matcher currencyMatcher = CURRENCY_BUDGET.matcher(rawPrompt);
        if (currencyMatcher.find()) {
            return Double.parseDouble(currencyMatcher.group(1).replace(",", ""));
        }

        Matcher limitMatcher = LIMIT_BUDGET.matcher(rawPrompt);
        if (limitMatcher.find()) {
            return Double.parseDouble(limitMatcher.group(1).replace(",", ""));
        }
        return null;
    }

    private String findKeyword(String normalizedPrompt, List<String> keywords) {
        for (String keyword : keywords) {
            if (containsPhrase(normalizedPrompt, keyword)) {
                return keyword;
            }
        }
        return null;
    }

    private List<String> findKeywords(String normalizedPrompt, List<String> keywords) {
        List<String> matches = new ArrayList<>();
        for (String keyword : keywords) {
            if (containsPhrase(normalizedPrompt, keyword)) {
                matches.add(keyword);
            }
        }
        return List.copyOf(matches);
    }

    private boolean containsAny(String normalizedPrompt, String... keywords) {
        for (String keyword : keywords) {
            if (containsPhrase(normalizedPrompt, keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsPhrase(String normalizedPrompt, String phrase) {
        return (" " + normalizedPrompt + " ").contains(" " + normalize(phrase) + " ");
    }

    private String normalize(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    public record ParsedRequest(
            String occasion,
            Double budget,
            String style,
            List<String> constraints,
            String rawPrompt) {
        public ParsedRequest {
            constraints = constraints == null ? List.of() : List.copyOf(constraints);
            rawPrompt = rawPrompt == null ? "" : rawPrompt;
        }
    }
}
