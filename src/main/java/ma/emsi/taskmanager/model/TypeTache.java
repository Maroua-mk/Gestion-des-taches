package ma.emsi.taskmanager.model;

/**
 * Types discriminants universels de la hiérarchie polymorphe des tâches (style Jira / Trello).
 */
public enum TypeTache {
    STANDARD("Tâche Standard"),
    INCIDENT("Incident / Blocage"),
    LIVRABLE("Livrable / Jalon");

    private final String libelle;

    TypeTache(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
