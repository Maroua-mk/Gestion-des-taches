package ma.emsi.taskmanager.model;

/**
 * États possibles du cycle de vie d'une tâche.
 */
public enum StatutTache {
    A_FAIRE("À faire"),
    EN_COURS("En cours"),
    EN_REVUE("En revue"),
    TERMINEE("Terminée"),
    BLOQUEE("Bloquée");

    private final String libelle;

    StatutTache(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    public boolean estCloturee() {
        return this == TERMINEE;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
