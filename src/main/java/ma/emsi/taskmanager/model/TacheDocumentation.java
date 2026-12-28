package ma.emsi.taskmanager.model;

import java.time.LocalDate;
import java.util.Set;

/**
 * Sous-classe concrète 3 : Tâche de rédaction documentaire / conception UML.
 * Intègre le volume estimé de pages dans le calcul polymorphe de charge effective.
 */
public class TacheDocumentation extends Tache {

    private static final long serialVersionUID = 1L;

    private String typeDoc;
    private int nbPagesEstime;
    private String publicCible;

    public TacheDocumentation() {
        super();
        this.typeDoc = "Technique / UML";
        this.nbPagesEstime = 5;
        this.publicCible = "Équipe Projet";
    }

    public TacheDocumentation(Integer id, String titre, String description, StatutTache statut,
                              Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                              double dureeEstimeeHeures, double heuresPassees, Set<String> tags,
                              Integer projetId, Integer membreId,
                              String typeDoc, int nbPagesEstime, String publicCible) {
        super(id, titre, description, statut, priorite, dateCreation, dateEcheance,
                dureeEstimeeHeures, heuresPassees, tags, projetId, membreId);
        this.typeDoc = (typeDoc == null || typeDoc.isBlank()) ? "Documentation" : typeDoc.trim();
        this.nbPagesEstime = Math.max(1, nbPagesEstime);
        this.publicCible = (publicCible == null || publicCible.isBlank()) ? "Équipe" : publicCible.trim();
    }

    @Override
    public TypeTache getTypeTache() {
        return TypeTache.DOC;
    }

    @Override
    public double calculerChargeEffective() {
        // Ajoute 0.2h de relecture / mise en forme par page estimée
        return getDureeEstimeeHeures() + (nbPagesEstime * 0.20);
    }

    @Override
    public int calculerScoreUrgence() {
        if (getStatut() == StatutTache.TERMINEE) {
            return 0;
        }
        return calculerBaseUrgence() + Math.min(12, nbPagesEstime);
    }

    @Override
    public String getDetailsSpecifiques() {
        return "Type: " + typeDoc + " | ~" + nbPagesEstime + " page(s) | Cible: " + publicCible;
    }

    public String getTypeDoc() {
        return typeDoc;
    }

    public void setTypeDoc(String typeDoc) {
        this.typeDoc = typeDoc;
    }

    public int getNbPagesEstime() {
        return nbPagesEstime;
    }

    public void setNbPagesEstime(int nbPagesEstime) {
        this.nbPagesEstime = Math.max(1, nbPagesEstime);
    }

    public String getPublicCible() {
        return publicCible;
    }

    public void setPublicCible(String publicCible) {
        this.publicCible = publicCible;
    }
}
