package ma.emsi.taskmanager.generic;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Méthodes génériques utilitaires avec bornes (Comparable) et wildcards (? extends / ? super)
 * conformément au Chapitre 2 (Généricité) et Chapitre 1 (Streams).
 */
public final class CollectionUtils {

    private CollectionUtils() {
    }

    /**
     * Renvoie le plus grand élément d'une collection selon son ordre naturel (borne Comparable).
     */
    public static <T extends Comparable<? super T>> Optional<T> trouverMax(Collection<T> elements) {
        if (elements == null || elements.isEmpty()) {
            return Optional.empty();
        }
        return elements.stream().max(Comparable::compareTo);
    }

    /**
     * Renvoie une nouvelle liste triée selon l'ordre naturel des éléments.
     */
    public static <T extends Comparable<? super T>> List<T> trierCopie(Collection<T> elements) {
        if (elements == null) {
            return List.of();
        }
        return elements.stream()
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * Filtre génériquement une collection à partir d'un prédicat fonctionnel.
     */
    public static <T> List<T> filtrer(Collection<T> source, Predicate<? super T> critere) {
        if (source == null) {
            return List.of();
        }
        return source.stream()
                .filter(critere)
                .collect(Collectors.toList());
    }

    /**
     * Calcule la somme d'une collection de nombres quelconques (Integer, Double, Long...) via wildcard.
     */
    public static double sommeNombres(Collection<? extends Number> valeurs) {
        if (valeurs == null) {
            return 0.0;
        }
        return valeurs.stream()
                .mapToDouble(Number::doubleValue)
                .sum();
    }

    /**
     * Copie tous les éléments d'une source typée vers une destination compatible (principe PECS).
     */
    public static <T> void copierElements(Collection<? super T> destination, Collection<? extends T> source) {
        if (destination != null && source != null) {
            destination.addAll(source);
        }
    }
}
