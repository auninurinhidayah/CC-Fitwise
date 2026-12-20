package my.utm.scse3103.fitwise.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@Controller
public class ResultsController {

    @GetMapping("/results")
    public String showResults(Model model) {
        model.addAttribute("activePage", "results");
        model.addAttribute("outfits", getMockOutfits());
        model.addAttribute("comfortWeight", 1.0);
        model.addAttribute("formalityWeight", 1.0);
        model.addAttribute("harmonyWeight", 1.0);
        return "results";
    }

    @PostMapping("/recommend/what-if")
    public String recalculateWhatIf(
            @RequestParam(defaultValue = "1.0") double comfortWeight,
            @RequestParam(defaultValue = "1.0") double formalityWeight,
            @RequestParam(defaultValue = "1.0") double harmonyWeight,
            Model model) {
        model.addAttribute("activePage", "results");
        model.addAttribute("outfits", getMockOutfits());
        model.addAttribute("comfortWeight", comfortWeight);
        model.addAttribute("formalityWeight", formalityWeight);
        model.addAttribute("harmonyWeight", harmonyWeight);
        return "results";
    }

    private List<Map<String, Object>> getMockOutfits() {
        return List.of(
                Map.of(
                        "rank", 1,
                        "rankLabel", "#1 Top Pick",
                        "title", "Smart Casual Linen",
                        "items", List.of("White Linen Shirt", "Navy Chinos", "Brown Loafers"),
                        "totalScore", 0.87,
                        "comfortScore", 0.88,
                        "formalityScore", 0.78,
                        "harmonyScore", 0.90,
                        "explanation", "Breathable fabric with classic navy-white contrast."
                ),
                Map.of(
                        "rank", 2,
                        "rankLabel", "#2 Runner-Up",
                        "title", "Minimalist Everyday",
                        "items", List.of("Beige Knit Top", "Black Trousers", "White Sneakers"),
                        "totalScore", 0.80,
                        "comfortScore", 0.92,
                        "formalityScore", 0.65,
                        "harmonyScore", 0.84,
                        "explanation", "High comfort with neutral tones suited for all-day wear."
                ),
                Map.of(
                        "rank", 3,
                        "rankLabel", "#3 Alternative",
                        "title", "Crisp Formal Edge",
                        "items", List.of("Light Blue Oxford", "Charcoal Slacks", "Black Derbies"),
                        "totalScore", 0.76,
                        "comfortScore", 0.70,
                        "formalityScore", 0.95,
                        "harmonyScore", 0.82,
                        "explanation", "Strong formality score ideal for presentations or meetings."
                )
        );
    }
}