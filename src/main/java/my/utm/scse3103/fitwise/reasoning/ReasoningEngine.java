package my.utm.scse3103.fitwise.reasoning;

import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.model.Vocabulary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReasoningEngine {

    private static final int MAX_RECOMMENDATIONS = 3;

    private final CandidateGenerator candidateGenerator;
    private final HardRuleFilter hardRuleFilter;
    private final SoftRuleScorer softRuleScorer;

    public ReasoningEngine(
            CandidateGenerator candidateGenerator,
            HardRuleFilter hardRuleFilter,
            SoftRuleScorer softRuleScorer) {
        this.candidateGenerator = candidateGenerator;
        this.hardRuleFilter = hardRuleFilter;
        this.softRuleScorer = softRuleScorer;
    }

    public RecommendationResult recommend(
            List<ClothingItem> wardrobe,
            String occasion,
            String weather) {
        if (!isValidContext(occasion, weather)) {
            return fallbackResult(0, 0,
                    "No Suitable Outfit Found: occasion or weather is missing or unsupported.");
        }
        if (wardrobe == null || wardrobe.isEmpty()) {
            return fallbackResult(0, 0, "No Suitable Outfit Found: the wardrobe is empty.");
        }

        List<List<ClothingItem>> candidates = candidateGenerator.generateCandidates(wardrobe);
        if (candidates == null || candidates.isEmpty()) {
            return fallbackResult(0, 0,
                    "No Suitable Outfit Found: no complete outfit combinations could be generated.");
        }

        int generatedCount = candidates.size();
        List<List<ClothingItem>> acceptedCandidates = hardRuleFilter.filterCandidates(candidates, occasion, weather);

        if (acceptedCandidates == null || acceptedCandidates.isEmpty()) {
            return fallbackResult(generatedCount, 0,
                    "No Suitable Outfit Found: all generated outfits failed the mandatory hard rules.");
        }

        List<ScoredRecommendation> scoredRecommendations = new ArrayList<>();
        int originalOrder = 0;

        for (List<ClothingItem> outfit : acceptedCandidates) {
            if (outfit != null) {
                double score = clampScore(
                        softRuleScorer.scoreOutfit(outfit, occasion, weather));
                List<RuleTrace> traces = createRuleTraces(outfit, occasion, weather);
                scoredRecommendations.add(new ScoredRecommendation(
                        new OutfitRecommendation(
                                outfit,
                                score,
                                traces,
                                createRecommendationExplanation(score, traces)),
                        originalOrder));
            }
            originalOrder++;
        }

        if (scoredRecommendations.isEmpty()) {
            return fallbackResult(generatedCount, 0,
                    "No Suitable Outfit Found: no valid outfits remained after filtering.");
        }

        scoredRecommendations.sort(
                Comparator.comparingDouble(
                        (ScoredRecommendation item) -> item.recommendation().getScore())
                        .reversed());

        List<OutfitRecommendation> recommendations = new ArrayList<>();

        int recommendationCount = Math.min(
                MAX_RECOMMENDATIONS, scoredRecommendations.size());

        for (int i = 0; i < recommendationCount; i++) {
            recommendations.add(
                    scoredRecommendations.get(i).recommendation());
        }

        return new RecommendationResult(
                recommendations,
                generatedCount,
                acceptedCandidates.size(),
                false,
                null);
    }

    private boolean isValidContext(String occasion, String weather) {
        if (occasion == null || occasion.isBlank()
                || weather == null || weather.isBlank()) {
            return false;
        }

        return Vocabulary.OCCASION_TAGS.contains(occasion)
                && Vocabulary.WEATHER_SUITABILITY.contains(weather);
    }

    private List<RuleTrace> createRuleTraces(
            List<ClothingItem> outfit,
            String occasion,
            String weather) {
        List<RuleTrace> traces = new ArrayList<>();

        List<Rule> passedHardRules = hardRuleFilter.getPassedRules(outfit, occasion, weather);
        if (passedHardRules != null) {
            for (Rule rule : passedHardRules) {
                if (rule != null) {
                    traces.add(new RuleTrace(
                            rule.getId(),
                            rule.getName(),
                            Rule.RuleType.HARD.name(),
                            1.0,
                            hardRuleExplanation(rule)));
                }
            }
        }

        Map<Rule, Double> softRuleScores = softRuleScorer.getRuleScores(outfit, occasion, weather);
        if (softRuleScores != null) {
            for (Map.Entry<Rule, Double> entry : softRuleScores.entrySet()) {
                Rule rule = entry.getKey();
                Double rawScore = entry.getValue();
                if (rule == null || rawScore == null) {
                    continue;
                }

                double matchScore = clampScore(rawScore);
                traces.add(new RuleTrace(
                        rule.getId(),
                        rule.getName(),
                        Rule.RuleType.SOFT.name(),
                        matchScore,
                        softRuleExplanation(rule, matchScore)));
            }
        }

        return traces;
    }

    private String hardRuleExplanation(Rule rule) {
        String explanation = rule.getExplanation();
        if (explanation == null || explanation.isBlank()) {
            return "Passed the mandatory hard rule.";
        }
        return "Passed: " + explanation;
    }

    private String softRuleExplanation(Rule rule, double matchScore) {
        String explanation = rule.getExplanation();
        if (explanation == null || explanation.isBlank()) {
            explanation = "Soft-rule match score: " + formatScore(matchScore) + ".";
        }

        if (matchScore >= 1.0) {
            return "Matched: " + explanation;
        }
        if (matchScore <= 0.0) {
            return "Did not match: " + explanation;
        }
        return "Partially matched (" + formatScore(matchScore) + "): " + explanation;
    }

    private String createRecommendationExplanation(
            double score,
            List<RuleTrace> traces) {
        int fullyMatched = 0;
        int partialOrUnmatched = 0;

        for (RuleTrace trace : traces) {
            if (Rule.RuleType.SOFT.name().equals(trace.getRuleType())) {
                if (trace.getMatchScore() >= 1.0) {
                    fullyMatched++;
                } else {
                    partialOrUnmatched++;
                }
            }
        }

        return String.format(
                Locale.ROOT,
                "Suitability score: %.1f/100. %d soft rules matched fully; %d had partial or no match.",
                score,
                fullyMatched,
                partialOrUnmatched);
    }

    private String formatScore(double score) {
        return String.format(Locale.ROOT, "%.2f", score);
    }

    private double clampScore(double score) {
        if (!Double.isFinite(score)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(100.0, score));
    }

    private RecommendationResult fallbackResult(
            int generatedCount,
            int acceptedCount,
            String message) {
        return new RecommendationResult(
                List.of(),
                generatedCount,
                acceptedCount,
                true,
                message);
    }

    private record ScoredRecommendation(
            OutfitRecommendation recommendation,
            int originalOrder) {
    }

    public static class RecommendationResult {
        private final List<OutfitRecommendation> recommendations;
        private final int generatedCount;
        private final int acceptedCount;
        private final boolean fallback;
        private final String fallbackMessage;

        public RecommendationResult(
                List<OutfitRecommendation> recommendations,
                int generatedCount,
                int acceptedCount,
                boolean fallback,
                String fallbackMessage) {
            List<OutfitRecommendation> safeRecommendations = recommendations == null ? List.of() : recommendations;
            this.recommendations = Collections.unmodifiableList(
                    new ArrayList<>(safeRecommendations));
            this.generatedCount = generatedCount;
            this.acceptedCount = acceptedCount;
            this.fallback = fallback;
            this.fallbackMessage = fallbackMessage;
        }

        public List<OutfitRecommendation> getRecommendations() {
            return recommendations;
        }

        public int getGeneratedCount() {
            return generatedCount;
        }

        public int getAcceptedCount() {
            return acceptedCount;
        }

        public boolean isFallback() {
            return fallback;
        }

        public String getFallbackMessage() {
            return fallbackMessage;
        }
    }

    public static class OutfitRecommendation {
        private final List<ClothingItem> items;
        private final double score;
        private final List<RuleTrace> ruleTraces;
        private final String explanation;

        public OutfitRecommendation(
                List<ClothingItem> items,
                double score,
                List<RuleTrace> ruleTraces,
                String explanation) {
            List<ClothingItem> safeItems = items == null ? List.of() : items;
            List<RuleTrace> safeTraces = ruleTraces == null ? List.of() : ruleTraces;
            this.items = Collections.unmodifiableList(new ArrayList<>(safeItems));
            this.score = Math.max(0.0, Math.min(100.0, score));
            this.ruleTraces = Collections.unmodifiableList(new ArrayList<>(safeTraces));
            this.explanation = explanation;
        }

        public List<ClothingItem> getItems() {
            return items;
        }

        public double getScore() {
            return score;
        }

        public List<RuleTrace> getRuleTraces() {
            return ruleTraces;
        }

        public String getExplanation() {
            return explanation;
        }
    }

    public static class RuleTrace {
        private final String ruleId;
        private final String ruleName;
        private final String ruleType;
        private final double matchScore;
        private final String explanation;

        public RuleTrace(
                String ruleId,
                String ruleName,
                String ruleType,
                double matchScore,
                String explanation) {
            this.ruleId = ruleId;
            this.ruleName = ruleName;
            this.ruleType = ruleType;
            this.matchScore = Math.max(0.0, Math.min(1.0, matchScore));
            this.explanation = explanation;
        }

        public String getRuleId() {
            return ruleId;
        }

        public String getRuleName() {
            return ruleName;
        }

        public String getRuleType() {
            return ruleType;
        }

        public double getMatchScore() {
            return matchScore;
        }

        public String getExplanation() {
            return explanation;
        }
    }
}