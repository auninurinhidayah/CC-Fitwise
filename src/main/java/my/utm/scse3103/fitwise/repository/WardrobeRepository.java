package my.utm.scse3103.fitwise.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.annotation.PostConstruct;
import my.utm.scse3103.fitwise.model.ClothingItem;
import org.springframework.stereotype.Repository;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class WardrobeRepository {

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private final File storageFile = new File("data/wardrobe.json");
    private List<ClothingItem> items = new ArrayList<>();

    @PostConstruct
    public void init() {
        try {
            if (storageFile.exists()) {
                items = mapper.readValue(storageFile, new TypeReference<List<ClothingItem>>() {});
            } else {
                // Load initial seed data from classpath resources
                InputStream is = getClass().getResourceAsStream("/data/wardrobe.json");
                if (is != null) {
                    items = mapper.readValue(is, new TypeReference<List<ClothingItem>>() {});
                    saveToFile();
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load wardrobe.json", e);
        }
    }

    public List<ClothingItem> findAll() {
        return new ArrayList<>(items);
    }

    public Optional<ClothingItem> findById(String id) {
        return items.stream().filter(i -> i.getId().equals(id)).findFirst();
    }

    public void save(ClothingItem item) {
        findById(item.getId()).ifPresent(existing -> items.remove(existing));
        items.add(item);
        saveToFile();
    }

    public void deleteById(String id) {
        items.removeIf(i -> i.getId().equals(id));
        saveToFile();
    }

    private void saveToFile() {
        try {
            if (storageFile.getParentFile() != null) {
                storageFile.getParentFile().mkdirs();
            }
            mapper.writeValue(storageFile, items);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save wardrobe.json", e);
        }
    }
}