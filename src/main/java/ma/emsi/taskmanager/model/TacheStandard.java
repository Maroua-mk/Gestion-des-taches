package ma.emsi.taskmanager.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

/**
 * Sous-classe concrète 1 : Tâche opérationnelle standard, utilisable dans n'importe quel domaine
 * (IT, Marketing, Études, Événementiel, RH, Admin, Design, Personnel...).
 */
public class TacheStandard extends Tache {

    private static final long serialVersionUID = 1L;

    private String domaine;
    private String contexteLieu;
    private int pointsEffort;

    public TacheStandard() {
        super();
        this.domaine = "Général";
        this.contexteLieu = "Équipe / Hybride";
        this.pointsEffort = 3;
    }

    public TacheStandard(Integer id, String titre, String description, StatutTache statut,
                         Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                         double dureeEstimeeHeures, double heuresPassees, Set<String> tags,
                         Integer projetId, Integer membreId,
                         String domaine, String contexteLieu, int pointsEffort) {
        super(id, titre, description, statut, priorite, dateCreation, dateEcheance,
                dureeEstimeeHeures, heuresPassees, tags, projetId, membreId);
        this.domaine = (domaine == null || domaine.isBlank()) ? "Général" : domaine.trim();
        this.contexteLieu = (contexteLieu == null || contexteLieu.isBlank()) ? "Hybride" : contexteLieu.trim();
        this.pointsEffort = Math.max(1, Math.min(13, pointsEffort));
    }

    @Override
    public TypeTache getTypeTache() {
        return TypeTache.STANDARD;
    }

    @Override
    public double calculerChargeEffective() {
        // Intègre une marge de coordination proportionnelle à l'effort estimé
        return getDureeEstimeeHeures() * (1.0 + pointsEffort * 0.04);
    }

    @Override
    public int calculerScoreUrgence() {
        if (getStatut() == StatutTache.TERMINEE) {
            return 0;
        }
        return calculerBaseUrgence() + (pointsEffort * 2);
    }

    @Override
    public String getDetailsSpecifiques() {
        return String.format(Locale.ROOT, "Domaine: %s | Contexte: %s | Effort: %d pts",
                domaine, contexteLieu, pointsEffort);
    }

    public String getDomaine() {
        return domaine;
    }

    public void setDomaine(String domaine) {
        this.domaine = (domaine == null || domaine.isBlank()) ? "Général" : domaine.trim();
    }

    public String getContexteLieu() {
        return contexteLieu;
    }

    public void setContexteLieu(String contexteLieu) {
        this.contexteLieu = (contexteLieu == null || contexteLieu.isBlank()) ? "Hybride" : contexteLieu.trim();
    }

    public int getPointsEffort() {
        return pointsEffort;
    }

    public void setPointsEffort(int pointsEffort) {
        this.pointsEffort = Math.max(1, Math.min(13, pointsEffort));
    }
}
