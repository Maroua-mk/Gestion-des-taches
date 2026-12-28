package ma.emsi.taskmanager.generic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Implémentation générique en mémoire utilisant une Map<ID, T>.
 * Sert de cache rapide, de bac à sable de simulation ou de stockage temporaire sans aucun cast.
 *
 * @param <T>  type d'entité
 * @param <ID> type d'identifiant
 */
public class InMemoryRepository<T extends Identifiable<ID>, ID> implements Repository<T, ID> {

    private final Map<ID, T> stockage = new LinkedHashMap<>();
    private final Supplier<ID> generateurId;

    public InMemoryRepository(Supplier<ID> generateurId) {
        this.generateurId = generateurId;
    }

    @Override
    public List<T> findAll() {
        return new ArrayList<>(stockage.values());
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(stockage.get(id));
    }

    @Override
    public T sauvegarder(T entite) {
        if (entite.getId() == null && generateurId != null) {
            entite.setId(generateurId.get());
        }
        stockage.put(entite.getId(), entite);
        return entite;
    }

    @Override
    public boolean supprimer(ID id) {
        return stockage.remove(id) != null;
    }

    public List<T> rechercher(Predicate<? super T> critere) {
        return stockage.values().stream()
                .filter(critere)
                .collect(Collectors.toList());
    }

    public void reinitialiser(List<T> elements) {
        stockage.clear();
        elements.forEach(e -> stockage.put(e.getId(), e));
    }
}
