package my.utm.scse3103.fitwise.controller;

import my.utm.scse3103.fitwise.llm.EvaluationRunner;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class EvaluationController {

    private final EvaluationRunner evaluationRunner;

    public EvaluationController(EvaluationRunner evaluationRunner) {
        this.evaluationRunner = evaluationRunner;
    }

    @GetMapping("/evaluation")
    public String showEvaluation(Model model) {
        EvaluationRunner.EvaluationResult result = evaluationRunner.run();
        model.addAttribute("comparisons", result.comparisons());
        model.addAttribute("violationRates", result.violationRates());
        model.addAttribute("feedbackLog", result.feedbackLog());
        model.addAttribute("activePage", "evaluation");
        return "evaluation";
    }

    @PostMapping("/evaluation/run")
    public String runEvaluation() {
        return "redirect:/evaluation";
    }
}
