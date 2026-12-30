package ma.emsi.taskmanager.model;

import java.time.LocalDate;
import java.util.Set;

/**
 * Sous-classe concrète 2 : Tâche d'Incident ou de Blocage à résoudre
 * (panne technique, retard fournisseur, conflit de planning, anomalie budgétaire ou qualité...).
 */
public class TacheIncident extends Tache {

    private static final long serialVersionUID = 1L;

    private SeveriteIncident severite;
    private String causeProbable;
    private boolean impactBloquant;

    public TacheIncident() {
        super();
        this.severite = SeveriteIncident.MAJEURE;
        this.causeProbable = "À diagnostiquer";
        this.impactBloquant = false;
    }

    public TacheIncident(Integer id, String titre, String description, StatutTache statut,
                         Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                         double dureeEstimeeHeures, double heuresPassees, Set<String> tags,
                         Integer projetId, Integer membreId,
                         SeveriteIncident severite, String causeProbable, boolean impactBloquant) {
        super(id, titre, description, statut, priorite, dateCreation, dateEcheance,
                dureeEstimeeHeures, heuresPassees, tags, projetId, membreId);
        this.severite = severite != null ? severite : SeveriteIncident.MAJEURE;
        this.causeProbable = (causeProbable == null || causeProbable.isBlank())
                ? "À analyser"
                : causeProbable.trim();
        this.impactBloquant = impactBloquant;
    }

    @Override
    public TypeTache getTypeTache() {
        return TypeTache.INCIDENT;
    }

    @Override
    public double calculerChargeEffective() {
        // Un incident à impact bloquant demande une mobilisation renforcée (+20 %)
        double facteurImpact = impactBloquant ? 1.20 : 1.0;
        return getDureeEstimeeHeures() * severite.getCoefficientCharge() * facteurImpact;
    }

    @Override
    public int calculerScoreUrgence() {
        if (getStatut() == StatutTache.TERMINEE) {
            return 0;
        }
        return calculerBaseUrgence() + severite.getBonusUrgence() + (impactBloquant ? 12 : 0);
    }

    @Override
    public String getDetailsSpecifiques() {
        return "Sévérité: " + severite.getLibelle()
                + " | Cause: " + causeProbable
                + " | Bloquant: " + (impactBloquant ? "Oui" : "Non");
    }

    public SeveriteIncident getSeverite() {
        return severite;
    }

    public void setSeverite(SeveriteIncident severite) {
        this.severite = severite != null ? severite : SeveriteIncident.MAJEURE;
    }

    public String getCauseProbable() {
        return causeProbable;
    }

    public void setCauseProbable(String causeProbable) {
        this.causeProbable = (causeProbable == null || causeProbable.isBlank())
                ? "À analyser"
                : causeProbable.trim();
    }

    public boolean isImpactBloquant() {
        return impactBloquant;
    }

    public void setImpactBloquant(boolean impactBloquant) {
        this.impactBloquant = impactBloquant;
    }
}
