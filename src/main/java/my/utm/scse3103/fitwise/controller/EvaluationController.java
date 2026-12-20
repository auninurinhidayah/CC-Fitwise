package my.utm.scse3103.fitwise.controller;

import java.util.Collections;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class EvaluationController {

    @GetMapping("/evaluation")
    public String showEvaluation(Model model) {
        model.addAttribute("comparisons", Collections.emptyList());
        model.addAttribute("violationRates", Collections.emptyList());
        model.addAttribute("feedbackLog", StylistController.getFeedbackEntries());
        model.addAttribute("activePage", "evaluation");
        return "evaluation";
    }

    @PostMapping("/evaluation/run")
    public String runEvaluation() {
        // TODO: Invoke EvaluationRunner when it is implemented.
        return "redirect:/evaluation";
    }
}
