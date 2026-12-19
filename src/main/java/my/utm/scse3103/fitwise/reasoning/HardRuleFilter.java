package my.utm.scse3103.fitwise.reasoning;

import my.utm.scse3103.fitwise.model.ClothingItem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class HardRuleFilter {

    private static final String VALID_COMBINATION_CONDITION =
            "outfit_has_valid_category_combination";
    private static final String RAIN_SAFE_FOOTWEAR_CONDITION =
            "rainy_weather_requires_rain_safe_footwear";
    private static final String FORMALITY_MINIMUM_CONDITION =
            "formal_occasion_minimum_item_formality";

    private final RuleLoader ruleLoader;

    public HardRuleFilter(RuleLoader ruleLoader) {
        this.ruleLoader = ruleLoader;
    }

    public List<List<ClothingItem>> filterCandidates(
            List<List<ClothingItem>> candidates,
            String occasion,
            String weather) {
        List<List<ClothingItem>> acceptedCandidates = new ArrayList<>();
        if (candidates == null || candidates.isEmpty()) {
            return acceptedCandidates;
        }

        List<Rule> hardRules = getEnabledHardRules();
        for (List<ClothingItem> candidate : candidates) {
            if (candidate == null) {
                continue;
            }

            boolean accepted = true;
            for (Rule rule : hardRules) {
                RuleEvaluation evaluation = evaluateRule(rule, candidate, occasion, weather);
                if (evaluation.applicable() && !evaluation.passed()) {
                    accepted = false;
                    break;
                }
            }

            if (accepted) {
                acceptedCandidates.add(candidate);
            }
        }

        return acceptedCandidates;
    }

    public List<Rule> getPassedRules(
            List<ClothingItem> outfit,
            String occasion,
            String weather) {
        if (outfit == null || outfit.isEmpty()) {
            return List.of();
        }

        List<Rule> passedRules = new ArrayList<>();
        for (Rule rule : getEnabledHardRules()) {
            RuleEvaluation evaluation = evaluateRule(rule, outfit, occasion, weather);
            if (evaluation.applicable() && evaluation.passed()) {
                passedRules.add(rule);
            }
        }

        return List.copyOf(passedRules);
    }

    private List<Rule> getEnabledHardRules() {
        List<Rule> hardRules = ruleLoader.getHardRules();
        if (hardRules == null) {
            throw new IllegalStateException("RuleLoader returned a null hard-rule list");
        }

        List<Rule> enabledHardRules = new ArrayList<>();
        for (Rule rule : hardRules) {
            if (rule == null) {
                throw new IllegalStateException("RuleLoader returned a null hard rule");
            }
            if (rule.isEnabled() && rule.getType() == Rule.RuleType.HARD) {
                enabledHardRules.add(rule);
            }
        }

        return enabledHardRules;
    }

    private RuleEvaluation evaluateRule(
            Rule rule,
            List<ClothingItem> outfit,
            String occasion,
            String weather) {
        if (rule == null) {
            throw new IllegalArgumentException("Cannot evaluate a null rule");
        }

        String ruleId = rule.getId();
        if (ruleId == null || ruleId.isBlank()) {
            ruleId = "<missing ID>";
        }

        String condition = rule.getCondition();
        if (condition == null || condition.isBlank()) {
            throw invalidParameters(ruleId, "condition identifier is missing");
        }

        Map<String, Object> parameters = rule.getParameters();
        if (parameters == null) {
            throw invalidParameters(ruleId, "parameters are missing");
        }

        return switch (condition) {
            case VALID_COMBINATION_CONDITION ->
                    new RuleEvaluation(true, hasValidCategoryCombination(
                            outfit,
                            ruleId,
                            parameters));
            case RAIN_SAFE_FOOTWEAR_CONDITION ->
                    evaluateRainSafeFootwear(outfit, weather, ruleId, parameters);
            case FORMALITY_MINIMUM_CONDITION ->
                    evaluateFormalityMinimum(outfit, occasion, ruleId, parameters);
            default -> throw new IllegalArgumentException(
                    "Unsupported hard-rule condition '" + condition + "' for rule '" + ruleId + "'");
        };
    }

    private boolean hasValidCategoryCombination(
            List<ClothingItem> outfit,
            String ruleId,
            Map<String, Object> parameters) {
        List<List<String>> requiredCategoryGroups =
                readCategoryGroups(parameters, "requiredCategoryGroups", ruleId);
        List<String> requiredCategories =
                readStringList(parameters, "requiredCategories", ruleId, false);
        List<String> optionalCategories =
                readStringList(parameters, "optionalCategories", ruleId, true);

        Set<String> allConfiguredCategories = new HashSet<>();
        for (List<String> group : requiredCategoryGroups) {
            allConfiguredCategories.addAll(group);
        }
        allConfiguredCategories.addAll(requiredCategories);
        allConfiguredCategories.addAll(optionalCategories);

        Set<String> selectedCategories = new HashSet<>();

        for (ClothingItem item : outfit) {
            if (item == null) {
                return false;
            }

            String category = item.getCategory();
            if (category == null || !allConfiguredCategories.contains(category)) {
                return false;
            }

            if (!selectedCategories.add(category)) {
                return false;
            }               
        }

        if (!selectedCategories.containsAll(requiredCategories)) {
            return false;
        }

        for (List<String> categoryGroup : requiredCategoryGroups) {
            if (!selectedCategories.containsAll(categoryGroup)) {
                continue;
            }

            Set<String> allowedCategories = new HashSet<>(requiredCategories);
            allowedCategories.addAll(optionalCategories);
            allowedCategories.addAll(categoryGroup);

            if (allowedCategories.containsAll(selectedCategories)) {
                return true;
            }
        }

        return false;
    }

    private RuleEvaluation evaluateRainSafeFootwear(
            List<ClothingItem> outfit,
            String weather,
            String ruleId,
            Map<String, Object> parameters) {
        String configuredWeather = readRequiredString(parameters, "weather", ruleId);
        String category = readRequiredString(parameters, "category", ruleId);
        String requiredAttribute = readRequiredString(parameters, "requiredAttribute", ruleId);
        boolean requiredValue = readRequiredBoolean(parameters, "requiredValue", ruleId);

        if (!"Footwear".equals(category) || !"rainSafe".equals(requiredAttribute)) {
            throw invalidParameters(
                    ruleId,
                    "category must be 'Footwear' and requiredAttribute must be 'rainSafe'");
        }

        if (!configuredWeather.equals(weather)) {
            return new RuleEvaluation(false, true);
        }

        boolean foundFootwear = false;
        for (ClothingItem item : outfit) {
            if (item == null) {
                return new RuleEvaluation(true, false);
            }
            if (category.equals(item.getCategory())) {
                foundFootwear = true;
                if (item.isRainSafe() != requiredValue) {
                    return new RuleEvaluation(true, false);
                }
            }
        }

        return new RuleEvaluation(true, foundFootwear);
    }

    private RuleEvaluation evaluateFormalityMinimum(
            List<ClothingItem> outfit,
            String occasion,
            String ruleId,
            Map<String, Object> parameters) {
        String configuredOccasion = readRequiredString(parameters, "occasion", ruleId);
        double minimumValue = readRequiredNumber(parameters, "minimumValue", ruleId);
        if (minimumValue < 0.0 || minimumValue > 1.0) {
            throw invalidParameters(ruleId, "minimumValue must be between 0.0 and 1.0");
        }
        List<String> appliesToCategories =
                readStringList(parameters, "appliesToCategories", ruleId, false);

        if (!"formality".equals(readRequiredString(parameters, "attribute", ruleId))) {
            throw invalidParameters(ruleId, "attribute must be 'formality'");
        }

        if (!configuredOccasion.equals(occasion)) {
            return new RuleEvaluation(false, true);
        }

        Set<String> applicableCategories = new HashSet<>(appliesToCategories);
        for (ClothingItem item : outfit) {
            if (item == null) {
                return new RuleEvaluation(true, false);
            }
            if (applicableCategories.contains(item.getCategory())) {
                double formality = item.getFormality();
                if (!Double.isFinite(formality) || formality < minimumValue) {
                    return new RuleEvaluation(true, false);
                }
            }
        }

        return new RuleEvaluation(true, true);
    }

    private List<List<String>> readCategoryGroups(
            Map<String, Object> parameters,
            String parameterName,
            String ruleId) {
        Object value = parameters.get(parameterName);
        if (value == null) {
            throw invalidParameters(ruleId, "'" + parameterName + "' is missing");
        }
        if (!(value instanceof List<?> rawGroups) || rawGroups.isEmpty()) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must be a non-empty list");
        }

        List<List<String>> groups = new ArrayList<>();
        for (Object rawGroup : rawGroups) {
            if (rawGroup == null || !(rawGroup instanceof List<?> rawCategories)
                    || rawCategories.isEmpty()) {
                throw invalidParameters(
                        ruleId,
                        "'" + parameterName + "' must contain non-empty category lists");
            }

            List<String> group = new ArrayList<>();
            for (Object rawCategory : rawCategories) {
                if (!(rawCategory instanceof String category) || category.isBlank()) {
                    throw invalidParameters(
                            ruleId,
                            "'" + parameterName + "' contains a missing or invalid category");
                }
                group.add(category);
            }
            groups.add(List.copyOf(group));
        }

        return List.copyOf(groups);
    }

    private List<String> readStringList(
            Map<String, Object> parameters,
            String parameterName,
            String ruleId,
            boolean allowEmpty) {
        Object value = parameters.get(parameterName);
        if (value == null) {
            throw invalidParameters(ruleId, "'" + parameterName + "' is missing");
        }
        if (!(value instanceof List<?> rawValues)) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must be a list");
        }
        if (!allowEmpty && rawValues.isEmpty()) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must not be empty");
        }

        List<String> values = new ArrayList<>();
        for (Object rawValue : rawValues) {
            if (!(rawValue instanceof String stringValue) || stringValue.isBlank()) {
                throw invalidParameters(
                        ruleId,
                        "'" + parameterName + "' contains a missing or invalid value");
            }
            values.add(stringValue);
        }

        return List.copyOf(values);
    }

    private String readRequiredString(
            Map<String, Object> parameters,
            String parameterName,
            String ruleId) {
        Object value = parameters.get(parameterName);
        if (!(value instanceof String stringValue) || stringValue.isBlank()) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must be a non-empty string");
        }
        return stringValue;
    }

    private boolean readRequiredBoolean(
            Map<String, Object> parameters,
            String parameterName,
            String ruleId) {
        Object value = parameters.get(parameterName);
        if (!(value instanceof Boolean booleanValue)) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must be a boolean");
        }
        return booleanValue;
    }

    private double readRequiredNumber(
            Map<String, Object> parameters,
            String parameterName,
            String ruleId) {
        Object value = parameters.get(parameterName);
        if (!(value instanceof Number number)) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must be a number");
        }

        double numberValue = number.doubleValue();
        if (!Double.isFinite(numberValue)) {
            throw invalidParameters(ruleId, "'" + parameterName + "' must be finite");
        }
        return numberValue;
    }

    private IllegalArgumentException invalidParameters(String ruleId, String message) {
        return new IllegalArgumentException(
                "Invalid parameters for hard rule '" + ruleId + "': " + message);
    }

    private record RuleEvaluation(boolean applicable, boolean passed) {
    }
}