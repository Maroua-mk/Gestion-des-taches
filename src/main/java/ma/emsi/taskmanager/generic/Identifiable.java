package ma.emsi.taskmanager.generic;

/**
 * Interface générique pour toute entité métier possédant un identifiant typé.
 *
 * @param <ID> type de l'identifiant (ex: Integer, String)
 */
public interface Identifiable<ID> {
    ID getId();
    void setId(ID id);
}
