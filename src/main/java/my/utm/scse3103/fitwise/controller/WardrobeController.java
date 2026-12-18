package my.utm.scse3103.fitwise.controller;

import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.model.Vocabulary;
import my.utm.scse3103.fitwise.service.WardrobeService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/wardrobe")
public class WardrobeController {

    private final WardrobeService wardrobeService;

    public WardrobeController(WardrobeService wardrobeService) {
        this.wardrobeService = wardrobeService;
    }

    @GetMapping
    public String viewWardrobe(Model model) {
        model.addAttribute("items", wardrobeService.getAllItems());
        model.addAttribute("activePage", "wardrobe");
        return "wardrobe";
    }

    @GetMapping("/new")
    public String showAddForm(Model model) {
        model.addAttribute("item", new ClothingItem());
        model.addAttribute("isEdit", false);
        addVocabulary(model);
        return "item-form";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable String id, Model model, RedirectAttributes ra) {
        return wardrobeService.getItemById(id)
                .map(item -> {
                    model.addAttribute("item", item);
                    model.addAttribute("isEdit", true);
                    addVocabulary(model);
                    return "item-form";
                })
                .orElseGet(() -> {
                    ra.addFlashAttribute("error", "Item not found.");
                    return "redirect:/wardrobe";
                });
    }

    @PostMapping("/save")
    public String saveItem(@ModelAttribute ClothingItem item, RedirectAttributes ra) {
        wardrobeService.saveItem(item);
        ra.addFlashAttribute("success", "Item saved to your wardrobe.");
        return "redirect:/wardrobe";
    }

    @PostMapping("/delete/{id}")
    public String deleteItem(@PathVariable String id, RedirectAttributes ra) {
        wardrobeService.deleteItem(id);
        ra.addFlashAttribute("success", "Item removed from your wardrobe.");
        return "redirect:/wardrobe";
    }

    private void addVocabulary(Model model) {
        model.addAttribute("categories", Vocabulary.CATEGORIES);
        model.addAttribute("fabrics", Vocabulary.FABRICS);
        model.addAttribute("colors", Vocabulary.COLORS);
        model.addAttribute("coverageLevels", Vocabulary.COVERAGE_LEVELS);
        model.addAttribute("occasionTags", Vocabulary.OCCASION_TAGS);
        model.addAttribute("activePage", "wardrobe");
    }
}