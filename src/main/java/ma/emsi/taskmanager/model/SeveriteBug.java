package ma.emsi.taskmanager.model;

/**
 * Niveaux de sévérité spécifiques aux tâches de type Bug.
 */
public enum SeveriteBug {
    MINEURE("Mineure", 1.10, 8),
    MAJEURE("Majeure", 1.30, 20),
    CRITIQUE("Critique", 1.60, 35),
    BLOQUANTE("Bloquante", 1.95, 55);

    private final String libelle;
    private final double coefficientCharge;
    private final int bonusUrgence;

    SeveriteBug(String libelle, double coefficientCharge, int bonusUrgence) {
        this.libelle = libelle;
        this.coefficientCharge = coefficientCharge;
        this.bonusUrgence = bonusUrgence;
    }

    public String getLibelle() {
        return libelle;
    }

    public double getCoefficientCharge() {
        return coefficientCharge;
    }

    public int getBonusUrgence() {
        return bonusUrgence;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
