package ma.emsi.taskmanager.model;

/**
 * Statuts d'avancement d'un projet.
 */
public enum StatutProjet {
    PLANIFIE("Planifié"),
    ACTIF("Actif"),
    EN_PAUSE("En pause"),
    TERMINE("Terminé");

    private final String libelle;

    StatutProjet(String libelle) {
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
