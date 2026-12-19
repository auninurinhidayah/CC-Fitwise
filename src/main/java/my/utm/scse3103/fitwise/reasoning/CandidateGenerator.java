package my.utm.scse3103.fitwise.reasoning;

import my.utm.scse3103.fitwise.model.ClothingItem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class CandidateGenerator {

    public List<List<ClothingItem>> generateCandidates(List<ClothingItem> wardrobe) {
        List<List<ClothingItem>> candidates = new ArrayList<>();
        if (wardrobe == null || wardrobe.isEmpty()) {
            return candidates;
        }

        Map<String, LinkedHashMap<String, ClothingItem>> itemsByCategory = new HashMap<>();
        Map<ClothingItem, String> identityKeys = new IdentityHashMap<>();
        Set<List<String>> candidateKeys = new HashSet<>();

        for (ClothingItem item : wardrobe) {
            if (item == null) {
                continue;
            }

            String category = item.getCategory();
            if (!isSupportedCategory(category)) {
                continue;
            }

            String itemKey = getItemKey(item, identityKeys);
            itemsByCategory
                    .computeIfAbsent(category, ignored -> new LinkedHashMap<>())
                    .putIfAbsent(itemKey, item);
        }

        List<ClothingItem> tops = getItems(itemsByCategory, "Top");
        List<ClothingItem> bottoms = getItems(itemsByCategory, "Bottom");
        List<ClothingItem> footwear = getItems(itemsByCategory, "Footwear");
        List<ClothingItem> outerwear = getItems(itemsByCategory, "Outerwear");
        List<ClothingItem> fullOutfits = getItems(itemsByCategory, "Full Outfit");

        for (ClothingItem top : tops) {
            for (ClothingItem bottom : bottoms) {
                for (ClothingItem shoes : footwear) {
                    addCandidate(candidates, candidateKeys, identityKeys, top, bottom, shoes);
                    for (ClothingItem outer : outerwear) {
                        addCandidate(candidates, candidateKeys, identityKeys, top, bottom, shoes, outer);
                    }
                }
            }
        }

        for (ClothingItem fullOutfit : fullOutfits) {
            for (ClothingItem shoes : footwear) {
                addCandidate(candidates, candidateKeys, identityKeys, fullOutfit, shoes);
                for (ClothingItem outer : outerwear) {
                    addCandidate(candidates, candidateKeys, identityKeys, fullOutfit, shoes, outer);
                }
            }
        }

        return candidates;
    }

    private boolean isSupportedCategory(String category) {
        return "Top".equals(category)
                || "Bottom".equals(category)
                || "Outerwear".equals(category)
                || "Footwear".equals(category)
                || "Full Outfit".equals(category);
    }

    private List<ClothingItem> getItems(
            Map<String, LinkedHashMap<String, ClothingItem>> itemsByCategory,
            String category) {
        Map<String, ClothingItem> items = itemsByCategory.get(category);
        return items == null ? List.of() : new ArrayList<>(items.values());
    }

    private void addCandidate(
            List<List<ClothingItem>> candidates,
            Set<List<String>> candidateKeys,
            Map<ClothingItem, String> identityKeys,
            ClothingItem... items) {
        Set<String> outfitItemKeys = new HashSet<>();
        List<String> candidateKey = new ArrayList<>(items.length);

        for (ClothingItem item : items) {
            String itemKey = getItemKey(item, identityKeys);
            if (!outfitItemKeys.add(itemKey)) {
                return;
            }
            candidateKey.add(itemKey);
        }

       candidateKey.sort(java.util.Comparator.nullsLast(
        java.util.Comparator.naturalOrder()));
        if (candidateKeys.add(candidateKey)) {
            candidates.add(List.of(items));
        }
    }

    private String getItemKey(ClothingItem item, Map<ClothingItem, String> identityKeys) {
        String id = item.getId();
        if (id != null && !id.isBlank()) {
            return "id:" + id;
        }

        return identityKeys.computeIfAbsent(item, ignored -> "object:" + identityKeys.size());
    }
}