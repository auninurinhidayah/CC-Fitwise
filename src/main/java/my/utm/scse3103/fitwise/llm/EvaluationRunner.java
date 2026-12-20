package my.utm.scse3103.fitwise.llm;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import my.utm.scse3103.fitwise.controller.StylistController;
import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.model.Vocabulary;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.OutfitRecommendation;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.RecommendationResult;
import my.utm.scse3103.fitwise.service.WardrobeService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class EvaluationRunner {

    private static final String DEFAULT_OCCASION = "Casual";
    private static final String DEFAULT_WEATHER = "Mild";

    private final RequestParser requestParser;
    private final ExplanationGenerator explanationGenerator;
    private final ExplanationValidator explanationValidator;
    private final BaselineChatbot baselineChatbot;
    private final ReasoningEngine reasoningEngine;
    private final WardrobeService wardrobeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EvaluationRunner(
            RequestParser requestParser,
            ExplanationGenerator explanationGenerator,
            ExplanationValidator explanationValidator,
            BaselineChatbot baselineChatbot,
            ReasoningEngine reasoningEngine,
            WardrobeService wardrobeService) {
        this.requestParser = requestParser;
        this.explanationGenerator = explanationGenerator;
        this.explanationValidator = explanationValidator;
        this.baselineChatbot = baselineChatbot;
        this.reasoningEngine = reasoningEngine;
        this.wardrobeService = wardrobeService;
    }

    public EvaluationResult run() {
        List<Scenario> scenarios = loadScenarios();
        List<ClothingItem> wardrobe = wardrobeService.getAllItems();
        List<Comparison> comparisons = new ArrayList<>();
        List<ViolationRate> violationRates = new ArrayList<>();

        for (Scenario scenario : scenarios) {
            String prompt = scenario.prompt() == null ? "" : scenario.prompt();
            String scenarioName = hasText(scenario.scenario())
                    ? scenario.scenario()
                    : scenario.id();
            RequestParser.ParsedRequest request = requestParser.parse(prompt);

            String occasion = resolveOccasion(request, prompt);
            String weather = resolveWeather(prompt);
            RecommendationResult result = reasoningEngine.recommend(wardrobe, occasion, weather);
            List<OutfitRecommendation> recommendations = result.getRecommendations();
            OutfitRecommendation recommendation = recommendations.isEmpty()
                    ? null
                    : recommendations.get(0);

            String aiResponse = explanationGenerator.generate(recommendation, request);
            int aiViolations = explanationValidator
                    .validate(aiResponse, recommendation)
                    .reasons()
                    .size();

            String baselineResponse = baselineChatbot.respond(prompt);
            int baselineViolations = explanationValidator
                    .validate(baselineResponse, recommendation)
                    .reasons()
                    .size();

            comparisons.add(new Comparison(
                    scenarioName, prompt, aiResponse, baselineResponse));
            violationRates.add(new ViolationRate(
                    scenarioName,
                    aiViolations,
                    baselineViolations,
                    aiViolations - baselineViolations));
        }

        return new EvaluationResult(
                comparisons,
                violationRates,
                StylistController.getFeedbackEntries());
    }

    private List<Scenario> loadScenarios() {
        ClassPathResource resource = new ClassPathResource("scenarios.json");
        if (!resource.exists()) {
            throw new IllegalStateException("Could not find scenarios.json on the classpath");
        }

        try (InputStream inputStream = resource.getInputStream()) {
            List<Scenario> scenarios = objectMapper.readValue(
                    inputStream, new TypeReference<List<Scenario>>() {});
            if (scenarios == null) {
                throw new IllegalStateException("Invalid scenarios.json: expected a JSON array");
            }
            if (scenarios.stream().anyMatch(scenario -> scenario == null)) {
                throw new IllegalStateException("Invalid scenarios.json: scenario entries must not be null");
            }
            return List.copyOf(scenarios);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read or parse scenarios.json from the classpath", exception);
        }
    }

    private String resolveOccasion(RequestParser.ParsedRequest request, String prompt) {
        if (request != null && request.occasion() != null
                && Vocabulary.OCCASION_TAGS.contains(request.occasion())) {
            return request.occasion();
        }

        String normalizedPrompt = prompt.toLowerCase(Locale.ROOT);
        if (normalizedPrompt.contains("formal") || normalizedPrompt.contains("wedding")) {
            return "Formal";
        }
        if (normalizedPrompt.contains("business casual") || normalizedPrompt.contains("interview")
                || normalizedPrompt.contains("office")) {
            return "Business Casual";
        }
        if (normalizedPrompt.contains("smart casual")) {
            return "Smart Casual";
        }
        if (normalizedPrompt.contains("workout") || normalizedPrompt.contains("gym")
                || normalizedPrompt.contains("sportswear")) {
            return "Sportswear";
        }
        if (normalizedPrompt.contains("traditional") || normalizedPrompt.contains("festive")
                || normalizedPrompt.contains("festival")) {
            return "Traditional / Festive";
        }
        return DEFAULT_OCCASION;
    }

    private String resolveWeather(String prompt) {
        String normalizedPrompt = prompt.toLowerCase(Locale.ROOT);
        if (normalizedPrompt.contains("rain")) {
            return "Rainy";
        }
        if (normalizedPrompt.contains("winter") || normalizedPrompt.contains("cold")
                || normalizedPrompt.contains("chilly")) {
            return "Cold / AC";
        }
        if (normalizedPrompt.contains("hot") || normalizedPrompt.contains("humid")
                || normalizedPrompt.contains("summer")) {
            return "Hot & Humid";
        }
        return DEFAULT_WEATHER;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record Comparison(
            String scenario,
            String prompt,
            String aiResponse,
            String baselineResponse) {
    }

    public record ViolationRate(
            String scenario,
            int aiViolations,
            int baselineViolations,
            int delta) {
    }

    public record EvaluationResult(
            List<Comparison> comparisons,
            List<ViolationRate> violationRates,
            List<StylistController.FeedbackEntry> feedbackLog) {
        public EvaluationResult {
            comparisons = List.copyOf(comparisons);
            violationRates = List.copyOf(violationRates);
            feedbackLog = feedbackLog == null ? List.of() : List.copyOf(feedbackLog);
        }
    }

    public record Scenario(String id, String scenario, String prompt) {
    }
}
