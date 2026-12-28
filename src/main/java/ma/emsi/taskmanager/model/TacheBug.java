package ma.emsi.taskmanager.model;

import java.time.LocalDate;
import java.util.Set;

/**
 * Sous-classe concrète 2 : Tâche de correction d'anomalie (Bug).
 * Applique un multiplicateur de charge selon la sévérité et la reproductibilité,
 * ainsi qu'une forte prime d'urgence pour les anomalies critiques ou bloquantes.
 */
public class TacheBug extends Tache {

    private static final long serialVersionUID = 1L;

    private SeveriteBug severite;
    private String environnement;
    private boolean reproductible;

    public TacheBug() {
        super();
        this.severite = SeveriteBug.MAJEURE;
        this.environnement = "Production";
        this.reproductible = true;
    }

    public TacheBug(Integer id, String titre, String description, StatutTache statut,
                    Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                    double dureeEstimeeHeures, double heuresPassees, Set<String> tags,
                    Integer projetId, Integer membreId,
                    SeveriteBug severite, String environnement, boolean reproductible) {
        super(id, titre, description, statut, priorite, dateCreation, dateEcheance,
                dureeEstimeeHeures, heuresPassees, tags, projetId, membreId);
        this.severite = severite != null ? severite : SeveriteBug.MAJEURE;
        this.environnement = (environnement == null || environnement.isBlank()) ? "Production" : environnement.trim();
        this.reproductible = reproductible;
    }

    @Override
    public TypeTache getTypeTache() {
        return TypeTache.BUG;
    }

    @Override
    public double calculerChargeEffective() {
        // Un bug non reproductible demande davantage d'investigation (+25 %)
        double facteurInvestigation = reproductible ? 1.0 : 1.25;
        return getDureeEstimeeHeures() * severite.getCoefficientCharge() * facteurInvestigation;
    }

    @Override
    public int calculerScoreUrgence() {
        if (getStatut() == StatutTache.TERMINEE) {
            return 0;
        }
        return calculerBaseUrgence() + severite.getBonusUrgence() + (reproductible ? 0 : 8);
    }

    @Override
    public String getDetailsSpecifiques() {
        return "Sévérité: " + severite.getLibelle()
                + " | Env: " + environnement
                + " | Reproductible: " + (reproductible ? "Oui" : "Non");
    }

    public SeveriteBug getSeverite() {
        return severite;
    }

    public void setSeverite(SeveriteBug severite) {
        this.severite = severite != null ? severite : SeveriteBug.MAJEURE;
    }

    public String getEnvironnement() {
        return environnement;
    }

    public void setEnvironnement(String environnement) {
        this.environnement = environnement;
    }

    public boolean isReproductible() {
        return reproductible;
    }

    public void setReproductible(boolean reproductible) {
        this.reproductible = reproductible;
    }
}
