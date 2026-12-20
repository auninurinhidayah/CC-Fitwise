package my.utm.scse3103.fitwise.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.OutfitRecommendation;
import org.springframework.stereotype.Component;

@Component
public class ExplanationValidator {

    private static final String EMPTY_REASON = "Explanation is empty";
    private static final String LENGTH_REASON = "Explanation length out of bounds";
    private static final String ITEM_REFERENCE_REASON =
            "Explanation does not reference any recommended item";
    private static final Pattern BANNED_PHRASES = Pattern.compile(
            "(?i)\\bguaranteed\\b|\\b100\\s*(?:%|percent)(?!\\p{L})"
                    + "|\\bbest\\s+in\\s+the\\s+world\\b");

    public ValidationResult validate(String explanation, OutfitRecommendation rec) {
        List<String> reasons = new ArrayList<>();

        if (explanation == null || explanation.isBlank()) {
            reasons.add(EMPTY_REASON);
        }
        if (explanation == null || explanation.length() < 15 || explanation.length() > 400) {
            reasons.add(LENGTH_REASON);
        }
        if (explanation != null && BANNED_PHRASES.matcher(explanation).find()) {
            reasons.add("Explanation contains a banned phrase");
        }
        if (!referencesRecommendedItem(explanation, rec)) {
            reasons.add(ITEM_REFERENCE_REASON);
        }

        return new ValidationResult(reasons.isEmpty(), reasons);
    }

    private boolean referencesRecommendedItem(String explanation, OutfitRecommendation rec) {
        if (explanation == null || rec == null || rec.getItems() == null) {
            return false;
        }

        String normalizedExplanation = normalize(explanation);
        for (ClothingItem item : rec.getItems()) {
            if (item != null
                    && (containsPhrase(normalizedExplanation, item.getName())
                    || containsPhrase(normalizedExplanation, item.getCategory()))) {
                return true;
            }
        }
        return false;
    }

    private boolean containsPhrase(String normalizedText, String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        String normalizedCandidate = normalize(candidate);
        return !normalizedCandidate.isEmpty()
                && (" " + normalizedText + " ").contains(" " + normalizedCandidate + " ");
    }

    private String normalize(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    public record ValidationResult(boolean valid, List<String> reasons) {
        public ValidationResult {
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }
    }
}
