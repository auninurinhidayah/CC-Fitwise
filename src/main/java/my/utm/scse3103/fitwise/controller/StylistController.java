package my.utm.scse3103.fitwise.controller;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class StylistController {

    private static volatile String lastPrompt;

    private static final List<FeedbackEntry> FEEDBACK_ENTRIES =
            new CopyOnWriteArrayList<>();

    @GetMapping("/stylist")
    public String showStylist(Model model) {
        model.addAttribute("activePage", "stylist");
        return "stylist";
    }

    @PostMapping("/stylist")
    public String submitPrompt(
            @RequestParam String prompt,
            RedirectAttributes redirectAttributes) {
        lastPrompt = prompt;
        redirectAttributes.addFlashAttribute("prompt", lastPrompt);
        // TODO: Parse the prompt and generate recommendations when RequestParser and ExplanationGenerator are available.
        return "redirect:/results";
    }

    @PostMapping("/recommend/feedback")
    public String submitFeedback(
            @RequestParam String recId,
            @RequestParam String verdict,
            @RequestParam(required = false) String comment) {
        FEEDBACK_ENTRIES.add(new FeedbackEntry(recId, verdict, Instant.now(), comment));
        return "redirect:/stylist";
    }

    public static List<FeedbackEntry> getFeedbackEntries() {
        return List.copyOf(FEEDBACK_ENTRIES);
    }

    public record FeedbackEntry(
            String recId,
            String verdict,
            Instant timestamp,
            String comment) {
    }
}
