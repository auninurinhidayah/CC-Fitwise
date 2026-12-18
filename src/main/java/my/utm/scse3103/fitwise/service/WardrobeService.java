package my.utm.scse3103.fitwise.service;

import my.utm.scse3103.fitwise.model.ClothingItem;
import my.utm.scse3103.fitwise.repository.WardrobeRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class WardrobeService {

    private final WardrobeRepository repository;

    public WardrobeService(WardrobeRepository repository) {
        this.repository = repository;
    }

    public List<ClothingItem> getAllItems() {
        return repository.findAll();
    }

    public Optional<ClothingItem> getItemById(String id) {
        return repository.findById(id);
    }

    public void saveItem(ClothingItem item) {
        if (item.getId() == null || item.getId().isBlank()) {
            String shortId = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            item.setId("ITM-" + shortId);
        }
        repository.save(item);
    }

    public void deleteItem(String id) {
        repository.deleteById(id);
    }
}