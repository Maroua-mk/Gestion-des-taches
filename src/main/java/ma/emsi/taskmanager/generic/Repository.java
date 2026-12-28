package ma.emsi.taskmanager.generic;

import java.util.List;
import java.util.Optional;

/**
 * Interface générique de persistance (Chapitre 2 — Généricité).
 *
 * @param <T>  type de l'entité métier (borné par Identifiable)
 * @param <ID> type de la clé primaire
 */
public interface Repository<T extends Identifiable<ID>, ID> {
    List<T> findAll();
    Optional<T> findById(ID id);
    T sauvegarder(T entite);
    boolean supprimer(ID id);

    default long compter() {
        return findAll().size();
    }
}
