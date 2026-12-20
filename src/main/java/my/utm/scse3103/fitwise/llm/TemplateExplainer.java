package my.utm.scse3103.fitwise.llm;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import my.utm.scse3103.fitwise.reasoning.ReasoningEngine.OutfitRecommendation;
import org.springframework.stereotype.Component;

@Component
public class TemplateExplainer {

    private static final String FALLBACK_EXPLANATION =
            "This outfit matches your request based on the selected filters.";

    public String explain(OutfitRecommendation recommendation, RequestParser.ParsedRequest req) {
        if (req == null) {
            return FALLBACK_EXPLANATION;
        }

        List<String> details = new ArrayList<>();
        if (hasText(req.occasion())) {
            details.add("suits the " + req.occasion().trim().toLowerCase(Locale.ROOT) + " occasion");
        }
        if (req.budget() != null && Double.isFinite(req.budget())) {
            details.add("fits your budget of " + formatBudget(req.budget()));
        }
        if (hasText(req.style())) {
            details.add("matches your " + req.style().trim().toLowerCase(Locale.ROOT) + " style");
        }

        List<String> constraints = req.constraints() == null
                ? List.of()
                : req.constraints().stream()
                        .filter(this::hasText)
                        .map(value -> value.trim().toLowerCase(Locale.ROOT))
                        .distinct()
                        .toList();
        if (!constraints.isEmpty()) {
            String preference = constraints.size() == 1 ? "preference" : "preferences";
            details.add("matches your " + preference + " for " + joinWithAnd(constraints));
        }

        if (details.isEmpty()) {
            return FALLBACK_EXPLANATION;
        }
        return "This outfit " + joinWithAnd(details) + ".";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String formatBudget(Double budget) {
        DecimalFormat formatter = new DecimalFormat(
                "'RM'#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));
        return formatter.format(budget);
    }

    private String joinWithAnd(List<String> values) {
        if (values.size() == 1) {
            return values.get(0);
        }
        if (values.size() == 2) {
            return values.get(0) + " and " + values.get(1);
        }
        return String.join(", ", values.subList(0, values.size() - 1))
                + ", and " + values.get(values.size() - 1);
    }
}
