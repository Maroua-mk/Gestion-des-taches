package ma.emsi.taskmanager.model;

/**
 * Niveaux de priorité d'une tâche avec poids numérique pour le tri et le calcul d'urgence.
 */
public enum Priorite {
    BASSE("Basse", 1),
    MOYENNE("Moyenne", 2),
    HAUTE("Haute", 3),
    CRITIQUE("Critique", 4);

    private final String libelle;
    private final int poids;

    Priorite(String libelle, int poids) {
        this.libelle = libelle;
        this.poids = poids;
    }

    public String getLibelle() {
        return libelle;
    }

    public int getPoids() {
        return poids;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
