package my.utm.scse3103.fitwise.controller;

import java.util.Collections;
import java.util.List;

import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.model.Vocabulary;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.RecommendationResult;
import my.utm.scse3103.fitwise.reasoning.RuleLoader;
import my.utm.scse3103.fitwise.service.WardrobeService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PlanController {

    private static final String DEFAULT_OCCASION = "Casual";
    private static final String DEFAULT_WEATHER = "Hot & Humid";
    private static final String GENERIC_FALLBACK_MESSAGE =
            "No suitable outfit matched your selected occasion and weather.";

    private final RuleLoader ruleLoader;
    private final WardrobeService wardrobeService;
    private final ReasoningEngine reasoningEngine;

    public PlanController(
            RuleLoader ruleLoader,
            WardrobeService wardrobeService,
            ReasoningEngine reasoningEngine) {
        this.ruleLoader = ruleLoader;
        this.wardrobeService = wardrobeService;
        this.reasoningEngine = reasoningEngine;
    }

    @GetMapping("/plan")
    public String showPlanPage(Model model) {
        addPlanningPageAttributes(model, DEFAULT_OCCASION, DEFAULT_WEATHER);
        return "plan";
    }

    @PostMapping("/recommend")
    public String recommend(
            @RequestParam(name = "occasion", required = false) String occasion,
            @RequestParam(name = "weather", required = false) String weather,
            Model model) {

        boolean validOccasion = isValidOccasion(occasion);
        boolean validWeather = isValidWeather(weather);

        String selectedOccasion = validOccasion ? occasion : DEFAULT_OCCASION;
        String selectedWeather = validWeather ? weather : DEFAULT_WEATHER;

        addPlanningPageAttributes(model, selectedOccasion, selectedWeather);
        model.addAttribute("recommendationSubmitted", true);

        if (!validOccasion || !validWeather) {
            addEmptyRecommendationAttributes(model);
            model.addAttribute(
                    "fallbackMessage",
                    "Please select a valid occasion and weather option, then try again.");
            return "plan";
        }

        List<ClothingItem> wardrobe = wardrobeService.getAllItems();
        RecommendationResult result =
                reasoningEngine.recommend(wardrobe, occasion, weather);

        List<?> recommendations = result.getRecommendations() == null
                ? Collections.emptyList()
                : result.getRecommendations();

        model.addAttribute("recommendationResult", result);
        model.addAttribute("recommendations", recommendations);
        model.addAttribute("generatedCount", result.getGeneratedCount());
        model.addAttribute("acceptedCount", result.getAcceptedCount());

        if (result.isFallback() || recommendations.isEmpty()) {
            model.addAttribute(
                    "fallbackMessage",
                    normalizeFallbackMessage(result.getFallbackMessage()));
        }

        return "plan";
    }

    private void addPlanningPageAttributes(
            Model model, String selectedOccasion, String selectedWeather) {
        model.addAttribute("activePage", "plan");
        model.addAttribute("occasions", Vocabulary.OCCASION_TAGS);
        model.addAttribute("weatherOptions", Vocabulary.WEATHER_SUITABILITY);
        model.addAttribute("selectedOccasion", selectedOccasion);
        model.addAttribute("selectedWeather", selectedWeather);
        model.addAttribute("hardRules", ruleLoader.getHardRules());
        model.addAttribute("softRules", ruleLoader.getSoftRules());
    }

    private void addEmptyRecommendationAttributes(Model model) {
        model.addAttribute("recommendationResult", null);
        model.addAttribute("recommendations", Collections.emptyList());
        model.addAttribute("generatedCount", 0);
        model.addAttribute("acceptedCount", 0);
    }

    private boolean isValidOccasion(String occasion) {
        return occasion != null && Vocabulary.OCCASION_TAGS.contains(occasion);
    }

    private boolean isValidWeather(String weather) {
        return weather != null && Vocabulary.WEATHER_SUITABILITY.contains(weather);
    }

    private String normalizeFallbackMessage(String message) {
        if (message == null || message.isBlank()) {
            return GENERIC_FALLBACK_MESSAGE;
        }

        String normalized = message
                .replaceFirst("(?i)^\\s*No Suitable Outfit Found\\s*:\\s*", "")
                .trim();

        return normalized.isEmpty() ? GENERIC_FALLBACK_MESSAGE : normalized;
    }
}