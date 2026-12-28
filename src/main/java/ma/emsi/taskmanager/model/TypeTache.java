package ma.emsi.taskmanager.model;

/**
 * Types discriminants de la hiérarchie polymorphe des tâches.
 */
public enum TypeTache {
    DEV("Développement"),
    BUG("Correction Bug"),
    DOC("Documentation");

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
