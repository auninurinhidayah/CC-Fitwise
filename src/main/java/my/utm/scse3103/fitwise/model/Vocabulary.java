package my.utm.scse3103.fitwise.model;

import java.util.List;

public final class Vocabulary {

    private Vocabulary() {}

    public static final List<String> CATEGORIES = List.of(
        "Top", "Bottom", "Outerwear", "Footwear", "Full Outfit"
    );

    public static final List<String> FABRICS = List.of(
        "Cotton", "Linen", "Polyester", "Wool", "Silk", "Denim", "Suede", "Leather", "Synthetic", "Chiffon"
    );

    public static final List<String> COLORS = List.of(
        "Black", "White", "Navy", "Grey", "Beige", "Brown", "Olive", "Maroon", "Pastel Blue", "Red", "Yellow", "Multi"
    );

    public static final List<String> COVERAGE_LEVELS = List.of(
        "Modest (Full)", "Standard", "Light / Short"
    );

    public static final List<String> WEATHER_SUITABILITY = List.of(
        "Hot & Humid", "Mild", "Cold / AC", "Rainy"
    );

    public static final List<String> OCCASION_TAGS = List.of(
        "Formal", "Business Casual", "Smart Casual", "Casual", "Sportswear", "Traditional / Festive"
    );
}