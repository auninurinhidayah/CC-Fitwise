package my.utm.scse3103.fitwise.reasoning;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class RuleLoader {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private List<Rule> rules = List.of();

    @PostConstruct
    public void loadRules() {
        List<Rule> loadedRules;
        InputStream resource = RuleLoader.class.getResourceAsStream("/rules.json");
        if (resource == null) {
            throw new IllegalStateException("Could not find rules.json on the classpath");
        }

        try (InputStream inputStream = resource) {
            loadedRules = objectMapper.readValue(inputStream, new TypeReference<List<Rule>>() {});
        } catch (IOException e) {
            throw new IllegalStateException("Could not read or parse rules.json from the classpath", e);
        }

        validateRules(loadedRules);
        rules = List.copyOf(loadedRules);
    }

    public List<Rule> getAllRules() {
        return List.copyOf(rules);
    }

    public List<Rule> getActiveRules() {
        return rules.stream()
                .filter(rule -> rule != null && rule.isEnabled())
                .toList();
    }

    public List<Rule> getHardRules() {
        return rules.stream()
            .filter(rule -> rule != null
                    && rule.isEnabled()
                    && rule.getType() == Rule.RuleType.HARD)
                .toList();
    }

    public List<Rule> getSoftRules() {
        return rules.stream()
                .filter(rule -> rule != null
                    && rule.isEnabled()
                    && rule.getType() == Rule.RuleType.SOFT)
                .toList();
    }

    private void validateRules(List<Rule> loadedRules) {
        if (loadedRules == null) {
            throw new IllegalStateException("Invalid rules.json: expected a JSON array of rules");
        }

        Set<String> ruleIds = new HashSet<>();
        for (int i = 0; i < loadedRules.size(); i++) {
            Rule rule = loadedRules.get(i);
            String location = "rule at index " + i;

            if (rule == null) {
                throw new IllegalStateException("Invalid rules.json: " + location + " must not be null");
            }
            if (rule.getId() == null || rule.getId().isBlank()) {
                throw new IllegalStateException("Invalid rules.json: " + location + " is missing an ID");
            }
            if (!ruleIds.add(rule.getId())) {
                throw new IllegalStateException("Invalid rules.json: duplicate rule ID '" + rule.getId() + "'");
            }
            if (rule.getType() == null) {
                throw new IllegalStateException("Invalid rules.json: rule '" + rule.getId() + "' is missing its type");
            }
            if (rule.getCondition() == null || rule.getCondition().isBlank()) {
                throw new IllegalStateException("Invalid rules.json: rule '" + rule.getId()
                        + "' is missing its condition identifier");
            }
            if (!Double.isFinite(rule.getWeight()) || rule.getWeight() < 0) {
                throw new IllegalStateException("Invalid rules.json: rule '" + rule.getId()
                        + "' has an invalid weight; weights must be finite and non-negative");
            }
            if (rule.getType() == Rule.RuleType.HARD && rule.getWeight() != 0) {
                throw new IllegalStateException("Invalid rules.json: hard rule '" + rule.getId()
                        + "' must have a weight of 0");
            }
            if (rule.getType() == Rule.RuleType.SOFT && rule.isEnabled() && rule.getWeight() <= 0) {
                throw new IllegalStateException("Invalid rules.json: enabled soft rule '" + rule.getId()
                        + "' must have a positive weight");
            }
        }
    }
}