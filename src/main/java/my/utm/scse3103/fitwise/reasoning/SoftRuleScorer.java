package my.utm.scse3103.fitwise.reasoning;

import my.utm.scse3103.fitwise.model.ClothingItem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class SoftRuleScorer {

    private static final String FORMALITY_CONDITION = "occasion_formality_distance_match";
    private static final String WARMTH_CONDITION = "weather_warmth_range_match";
    private static final String COLOUR_CONDITION = "outfit_colour_palette_coordination";
    private static final String FABRIC_CONDITION = "weather_fabric_suitability_match";
    private static final String TAG_CONDITION = "item_tags_match_selected_occasion";

    private final RuleLoader ruleLoader;

    public SoftRuleScorer(RuleLoader ruleLoader) {
        this.ruleLoader = ruleLoader;
    }

    public double scoreOutfit(List<ClothingItem> outfit, String occasion, String weather) {
        Map<Rule, Double> ruleScores = getRuleScores(outfit, occasion, weather);

        double weightedScore = 0.0;
        double totalWeight = 0.0;

        for (Map.Entry<Rule, Double> entry : ruleScores.entrySet()) {
            Rule rule = entry.getKey();
            double weight = rule.getWeight();

            if (!Double.isFinite(weight) || weight < 0.0) {
                throw invalidRule(rule, "weight must be finite and non-negative");
            }

            weightedScore += weight * entry.getValue();
            totalWeight += weight;
        }

        if (totalWeight <= 0.0 || !Double.isFinite(totalWeight)) {
            return 0.0;
        }

        return clampScore(weightedScore / totalWeight) * 100.0;
    }

    public Map<Rule, Double> getRuleScores(
            List<ClothingItem> outfit,
            String occasion,
            String weather) {
        List<Rule> softRules = ruleLoader.getSoftRules();
        if (softRules == null) {
            throw new IllegalStateException("RuleLoader returned a null soft-rule list");
        }

        Map<Rule, Double> scores = new LinkedHashMap<>();
        for (Rule rule : softRules) {
            if (rule == null) {
                throw new IllegalStateException("RuleLoader returned a null soft rule");
            }
            if (!rule.isEnabled() || rule.getType() != Rule.RuleType.SOFT) {
                continue;
            }

            double score = scoreRule(rule, outfit, occasion, weather);
            scores.put(rule, clampScore(score));
        }

        return Collections.unmodifiableMap(scores);
    }

    private double scoreRule(
            Rule rule,
            List<ClothingItem> outfit,
            String occasion,
            String weather) {
        String condition = rule.getCondition();
        if (condition == null || condition.isBlank()) {
            throw invalidRule(rule, "condition identifier is missing");
        }

        Map<String, Object> parameters = rule.getParameters();
        if (parameters == null) {
            throw invalidRule(rule, "parameters are missing");
        }

        return switch (condition) {
            case FORMALITY_CONDITION -> scoreNumericRange(
                    outfit,
                    occasion,
                    "preferredRanges",
                    "formality",
                    parameters,
                    rule,
                    true);
            case WARMTH_CONDITION -> scoreNumericRange(
                    outfit,
                    weather,
                    "preferredRanges",
                    "warmth",
                    parameters,
                    rule,
                    false);
            case COLOUR_CONDITION -> scoreColourCoordination(outfit, parameters, rule);
            case FABRIC_CONDITION -> scoreFabricSuitability(outfit, weather, parameters, rule);
            case TAG_CONDITION -> scoreOccasionTags(outfit, occasion, parameters, rule);
            default -> throw new IllegalArgumentException(
                    "Unsupported soft-rule condition '" + condition
                            + "' for rule '" + ruleId(rule) + "'");
        };
    }

    private double scoreNumericRange(
            List<ClothingItem> outfit,
            String context,
            String rangeParameter,
            String requiredAttribute,
            Map<String, Object> parameters,
            Rule rule,
            boolean useFormality) {
        requireAttribute(parameters, requiredAttribute, rule);
        Map<String, NumericRange> ranges = readRangeMap(parameters, rangeParameter, rule);

        if (outfit == null || outfit.isEmpty() || context == null) {
            return 0.0;
        }

        NumericRange range = ranges.get(context);
        if (range == null) {
            return 0.0;
        }

        double total = 0.0;
        for (ClothingItem item : outfit) {
            double itemScore = 0.0;
            if (item != null) {
                double value = useFormality ? item.getFormality() : item.getWarmth();
                itemScore = scoreValueAgainstRange(value, range);
            }
            total += itemScore;
        }

        return total / outfit.size();
    }

    private double scoreValueAgainstRange(double value, NumericRange range) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        if (value >= range.minimum() && value <= range.maximum()) {
            return 1.0;
        }

        double distance = value < range.minimum()
                ? range.minimum() - value
                : value - range.maximum();
        return clampScore(1.0 - distance);
    }

    private double scoreColourCoordination(
            List<ClothingItem> outfit,
            Map<String, Object> parameters,
            Rule rule) {
        requireAttribute(parameters, "color", rule);
        Set<String> neutralColors = readNormalizedStringSet(parameters, "neutralColors", rule);
        Set<ColorPair> compatiblePairs = readCompatibleColorPairs(parameters, rule);

        if (outfit == null || outfit.size() < 2) {
            return 0.0;
        }

        Set<ColorPair> evaluatedPairs = new HashSet<>();
        double total = 0.0;
        int pairCount = 0;

        for (int firstIndex = 0; firstIndex < outfit.size(); firstIndex++) {
            for (int secondIndex = firstIndex + 1; secondIndex < outfit.size(); secondIndex++) {
                ClothingItem firstItem = outfit.get(firstIndex);
                ClothingItem secondItem = outfit.get(secondIndex);

                String firstColor = firstItem == null ? null : normalize(firstItem.getColor());
                String secondColor = secondItem == null ? null : normalize(secondItem.getColor());
                ColorPair pair = ColorPair.of(firstColor, secondColor);

                if (!evaluatedPairs.add(pair)) {
                    continue;
                }

                pairCount++;
                if (firstColor == null || secondColor == null) {
                    continue;
                }

                if (neutralColors.contains(firstColor)
                        || neutralColors.contains(secondColor)
                        || firstColor.equals(secondColor)
                        || compatiblePairs.contains(pair)) {
                    total += 1.0;
                } else {
                    total += 0.3;
                }
            }
        }

        return pairCount == 0 ? 0.0 : total / pairCount;
    }

    private double scoreFabricSuitability(
            List<ClothingItem> outfit,
            String weather,
            Map<String, Object> parameters,
            Rule rule) {
        requireAttribute(parameters, "fabric", rule);
        Map<String, Set<String>> preferredFabrics =
                readStringSetMap(parameters, "preferredFabrics", rule);

        if (outfit == null || outfit.isEmpty() || weather == null) {
            return 0.0;
        }

        Set<String> fabricsForWeather = preferredFabrics.get(weather);
        if (fabricsForWeather == null || fabricsForWeather.isEmpty()) {
            return 0.0;
        }

        int matchingItems = 0;
        for (ClothingItem item : outfit) {
            if (item == null) {
                continue;
            }

            String fabric = normalize(item.getFabric());
            if (fabric != null && fabricsForWeather.contains(fabric)) {
                matchingItems++;
            }
        }

        return (double) matchingItems / outfit.size();
    }

    private double scoreOccasionTags(
            List<ClothingItem> outfit,
            String occasion,
            Map<String, Object> parameters,
            Rule rule) {
        requireAttribute(parameters, "tags", rule);
        String matchMode = readRequiredString(parameters, "matchMode", rule);
        if (!"case_insensitive_exact".equals(matchMode)) {
            throw invalidRule(rule, "matchMode must be 'case_insensitive_exact'");
        }

        List<String> supportedOccasions =
                readStringList(parameters, "supportedOccasions", rule);

        if (outfit == null || outfit.isEmpty() || occasion == null) {
            return 0.0;
        }

        boolean supported = false;
        for (String supportedOccasion : supportedOccasions) {
            if (occasion.equals(supportedOccasion)) {
                supported = true;
                break;
            }
        }
        if (!supported) {
            return 0.0;
        }

        String normalizedOccasion = normalize(occasion);
        int matchingItems = 0;

        for (ClothingItem item : outfit) {
            if (item != null && hasMatchingTag(item.getTags(), normalizedOccasion)) {
                matchingItems++;
            }
        }

        return (double) matchingItems / outfit.size();
    }

    private boolean hasMatchingTag(Object tagsValue, String normalizedOccasion) {
        if (tagsValue == null || normalizedOccasion == null) {
            return false;
        }

        if (tagsValue instanceof Iterable<?> tags) {
            for (Object tag : tags) {
                if (tag instanceof String tagString
                        && normalizedOccasion.equals(normalize(tagString))) {
                    return true;
                }
            }
        } else if (tagsValue instanceof String tagString) {
            return normalizedOccasion.equals(normalize(tagString));
        }

        return false;
    }

    private Map<String, NumericRange> readRangeMap(
            Map<String, Object> parameters,
            String parameterName,
            Rule rule) {
        Object value = parameters.get(parameterName);
        if (value == null) {
            throw invalidRule(rule, "'" + parameterName + "' is missing");
        }
        if (!(value instanceof Map<?, ?> rawMap) || rawMap.isEmpty()) {
            throw invalidRule(rule, "'" + parameterName + "' must be a non-empty object");
        }

        Map<String, NumericRange> ranges = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            if (!(entry.getKey() instanceof String context) || context.isBlank()) {
                throw invalidRule(rule, "'" + parameterName + "' contains an invalid context key");
            }
            if (!(entry.getValue() instanceof List<?> values) || values.size() != 2) {
                throw invalidRule(rule, "'" + parameterName + "' ranges must contain two numbers");
            }

            double minimum = readRangeBound(values.get(0), parameterName, rule);
            double maximum = readRangeBound(values.get(1), parameterName, rule);
            if (minimum > maximum) {
                throw invalidRule(rule, "'" + parameterName + "' contains a range with minimum above maximum");
            }

            ranges.put(context, new NumericRange(minimum, maximum));
        }

        return ranges;
    }

    private double readRangeBound(Object value, String parameterName, Rule rule) {
        if (!(value instanceof Number number)) {
            throw invalidRule(rule, "'" + parameterName + "' range bounds must be numbers");
        }

        double bound = number.doubleValue();
        if (!Double.isFinite(bound) || bound < 0.0 || bound > 1.0) {
            throw invalidRule(rule, "'" + parameterName + "' range bounds must be between 0.0 and 1.0");
        }
        return bound;
    }

    private Set<String> readNormalizedStringSet(
            Map<String, Object> parameters,
            String parameterName,
            Rule rule) {
        List<String> values = readStringList(parameters, parameterName, rule);
        Set<String> normalizedValues = new HashSet<>();
        for (String value : values) {
            normalizedValues.add(normalize(value));
        }
        return normalizedValues;
    }

    private Map<String, Set<String>> readStringSetMap(
            Map<String, Object> parameters,
            String parameterName,
            Rule rule) {
        Object value = parameters.get(parameterName);
        if (value == null) {
            throw invalidRule(rule, "'" + parameterName + "' is missing");
        }
        if (!(value instanceof Map<?, ?> rawMap) || rawMap.isEmpty()) {
            throw invalidRule(rule, "'" + parameterName + "' must be a non-empty object");
        }

        Map<String, Set<String>> valuesByContext = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            if (!(entry.getKey() instanceof String context) || context.isBlank()) {
                throw invalidRule(rule, "'" + parameterName + "' contains an invalid context key");
            }
            if (!(entry.getValue() instanceof List<?> rawValues)) {
                throw invalidRule(rule, "'" + parameterName + "' values must be lists of strings");
            }

            Set<String> strings = new HashSet<>();
            for (Object rawValue : rawValues) {
                if (!(rawValue instanceof String stringValue) || stringValue.isBlank()) {
                    throw invalidRule(rule, "'" + parameterName + "' contains an invalid string value");
                }
                strings.add(normalize(stringValue));
            }
            valuesByContext.put(context, strings);
        }

        return valuesByContext;
    }

    private Set<ColorPair> readCompatibleColorPairs(
            Map<String, Object> parameters,
            Rule rule) {
        String parameterName;
        if (parameters.containsKey("compatibleColorPairs")) {
            parameterName = "compatibleColorPairs";
        } else if (parameters.containsKey("complementaryColorPairs")) {
            parameterName = "complementaryColorPairs";
        } else {
            throw invalidRule(rule, "'compatibleColorPairs' is missing");
        }

        Object value = parameters.get(parameterName);
        if (!(value instanceof List<?> rawPairs)) {
            throw invalidRule(rule, "'" + parameterName + "' must be a list of color pairs");
        }

        Set<ColorPair> pairs = new HashSet<>();
        for (Object rawPair : rawPairs) {
            if (!(rawPair instanceof List<?> pairValues) || pairValues.size() != 2) {
                throw invalidRule(rule, "'" + parameterName + "' entries must contain two colors");
            }

            Object firstValue = pairValues.get(0);
            Object secondValue = pairValues.get(1);
            if (!(firstValue instanceof String firstColor) || firstColor.isBlank()
                    || !(secondValue instanceof String secondColor) || secondColor.isBlank()) {
                throw invalidRule(rule, "'" + parameterName + "' entries must contain non-empty color strings");
            }

            pairs.add(ColorPair.of(normalize(firstColor), normalize(secondColor)));
        }

        return pairs;
    }

    private List<String> readStringList(
            Map<String, Object> parameters,
            String parameterName,
            Rule rule) {
        Object value = parameters.get(parameterName);
        if (value == null) {
            throw invalidRule(rule, "'" + parameterName + "' is missing");
        }
        if (!(value instanceof List<?> rawValues)) {
            throw invalidRule(rule, "'" + parameterName + "' must be a list of strings");
        }

        List<String> strings = new ArrayList<>();
        for (Object rawValue : rawValues) {
            if (!(rawValue instanceof String stringValue) || stringValue.isBlank()) {
                throw invalidRule(rule, "'" + parameterName + "' contains an invalid string value");
            }
            strings.add(stringValue);
        }

        return strings;
    }

    private void requireAttribute(
            Map<String, Object> parameters,
            String expectedAttribute,
            Rule rule) {
        String attribute = readRequiredString(parameters, "attribute", rule);
        if (!expectedAttribute.equals(attribute)) {
            throw invalidRule(rule, "attribute must be '" + expectedAttribute + "'");
        }
    }

    private String readRequiredString(
            Map<String, Object> parameters,
            String parameterName,
            Rule rule) {
        Object value = parameters.get(parameterName);
        if (!(value instanceof String stringValue) || stringValue.isBlank()) {
            throw invalidRule(rule, "'" + parameterName + "' must be a non-empty string");
        }
        return stringValue;
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private double clampScore(double score) {
        if (!Double.isFinite(score)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, score));
    }

    private IllegalArgumentException invalidRule(Rule rule, String message) {
        return new IllegalArgumentException(
                "Invalid parameters for soft rule '" + ruleId(rule) + "': " + message);
    }

    private String ruleId(Rule rule) {
        String id = rule.getId();
        return id == null || id.isBlank() ? "<missing ID>" : id;
    }

    private record NumericRange(double minimum, double maximum) {
    }

    private record ColorPair(String first, String second) {
        private static ColorPair of(String first, String second) {
            if (first == null || second == null) {
                return new ColorPair(first, second);
            }
            return first.compareTo(second) <= 0
                    ? new ColorPair(first, second)
                    : new ColorPair(second, first);
        }
    }
}