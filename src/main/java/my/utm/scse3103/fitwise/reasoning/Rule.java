package my.utm.scse3103.fitwise.reasoning;

import java.util.HashMap;
import java.util.Map;

public class Rule {

    public enum RuleType {
        HARD,
        SOFT
    }

    private String id;
    private String name;
    private String description;
    private RuleType type;
    private String condition;
    private Map<String, Object> parameters = new HashMap<>();
    private double weight;
    private String explanation;
    private boolean enabled = true;

    public Rule() {
    }

    public Rule(String id, String name, String description, RuleType type, String condition,
                Map<String, Object> parameters, double weight, String explanation, boolean enabled) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.type = type;
        this.condition = condition;
        this.parameters = parameters != null ? parameters : new HashMap<>();
        this.weight = weight;
        this.explanation = explanation;
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public RuleType getType() {
        return type;
    }

    public void setType(RuleType type) {
        this.type = type;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(String condition) {
        this.condition = condition;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters != null ? parameters : new HashMap<>();
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}