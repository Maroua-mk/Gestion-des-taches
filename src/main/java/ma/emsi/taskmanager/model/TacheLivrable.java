package ma.emsi.taskmanager.model;

import java.time.LocalDate;
import java.util.Set;

/**
 * Sous-classe concrète 3 : Tâche de type Livrable (rapport, présentation, réunion clé,
 * maquette, dossier, contrat ou jalon documentaire).
 */
public class TacheLivrable extends Tache {

    private static final long serialVersionUID = 1L;

    private String typeLivrable;
    private String lienRessource;
    private boolean validationRequise;

    public TacheLivrable() {
        super();
        this.typeLivrable = "Rapport / Présentation";
        this.lienRessource = "Dossier partagé";
        this.validationRequise = true;
    }

    public TacheLivrable(Integer id, String titre, String description, StatutTache statut,
                         Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                         double dureeEstimeeHeures, double heuresPassees, Set<String> tags,
                         Integer projetId, Integer membreId,
                         String typeLivrable, String lienRessource, boolean validationRequise) {
        super(id, titre, description, statut, priorite, dateCreation, dateEcheance,
                dureeEstimeeHeures, heuresPassees, tags, projetId, membreId);
        this.typeLivrable = (typeLivrable == null || typeLivrable.isBlank())
                ? "Livrable"
                : typeLivrable.trim();
        this.lienRessource = (lienRessource == null || lienRessource.isBlank())
                ? "Non renseigné"
                : lienRessource.trim();
        this.validationRequise = validationRequise;
    }

    @Override
    public TypeTache getTypeTache() {
        return TypeTache.LIVRABLE;
    }

    @Override
    public double calculerChargeEffective() {
        // Ajoute 15 % de temps de relecture / validation lorsque le livrable doit être approuvé
        return validationRequise ? getDureeEstimeeHeures() * 1.15 : getDureeEstimeeHeures();
    }

    @Override
    public int calculerScoreUrgence() {
        if (getStatut() == StatutTache.TERMINEE) {
            return 0;
        }
        return calculerBaseUrgence() + (validationRequise ? 10 : 4);
    }

    @Override
    public String getDetailsSpecifiques() {
        return "Livrable: " + typeLivrable
                + " | Ressource: " + lienRessource
                + " | Validation: " + (validationRequise ? "Requise" : "Libre");
    }

    public String getTypeLivrable() {
        return typeLivrable;
    }

    public void setTypeLivrable(String typeLivrable) {
        this.typeLivrable = (typeLivrable == null || typeLivrable.isBlank())
                ? "Livrable"
                : typeLivrable.trim();
    }

    public String getLienRessource() {
        return lienRessource;
    }

    public void setLienRessource(String lienRessource) {
        this.lienRessource = (lienRessource == null || lienRessource.isBlank())
                ? "Non renseigné"
                : lienRessource.trim();
    }

    public boolean isValidationRequise() {
        return validationRequise;
    }

    public void setValidationRequise(boolean validationRequise) {
        this.validationRequise = validationRequise;
    }
}
