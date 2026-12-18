package my.utm.scse3103.fitwise.model;

import java.util.ArrayList;
import java.util.List;

public class ClothingItem {
    private String id;
    private String name;
    private String category;
    private String color;
    private String fabric;
    private double formality;      // 0.0 to 1.0
    private double warmth;         // 0.0 to 1.0
    private String coverage;       // Modest (Full), Standard, Light / Short
    private boolean rainSafe;
    private String imageUrl;       // Picture URL or fallback placeholder
    private List<String> tags = new ArrayList<>();

    public ClothingItem() {}

    public ClothingItem(String id, String name, String category, String color, String fabric,
                        double formality, double warmth, String coverage, boolean rainSafe,
                        String imageUrl, List<String> tags) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.color = color;
        this.fabric = fabric;
        this.formality = formality;
        this.warmth = warmth;
        this.coverage = coverage;
        this.rainSafe = rainSafe;
        this.imageUrl = imageUrl;
        this.tags = tags != null ? tags : new ArrayList<>();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getFabric() { return fabric; }
    public void setFabric(String fabric) { this.fabric = fabric; }

    public double getFormality() { return formality; }
    public void setFormality(double formality) { this.formality = formality; }

    public double getWarmth() { return warmth; }
    public void setWarmth(double warmth) { this.warmth = warmth; }

    public String getCoverage() { return coverage; }
    public void setCoverage(String coverage) { this.coverage = coverage; }

    public boolean isRainSafe() { return rainSafe; }
    public void setRainSafe(boolean rainSafe) { this.rainSafe = rainSafe; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}