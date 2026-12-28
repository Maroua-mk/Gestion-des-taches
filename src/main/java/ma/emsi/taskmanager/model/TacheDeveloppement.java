package ma.emsi.taskmanager.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

/**
 * Sous-classe concrète 1 : Tâche de développement logiciel.
 * Pondère la charge effective et le score d'urgence par les points de complexité (agile).
 */
public class TacheDeveloppement extends Tache {

    private static final long serialVersionUID = 1L;

    private String langage;
    private String brancheGit;
    private int pointsComplexite;

    public TacheDeveloppement() {
        super();
        this.langage = "Java 21";
        this.brancheGit = "feature/dev";
        this.pointsComplexite = 3;
    }

    public TacheDeveloppement(Integer id, String titre, String description, StatutTache statut,
                              Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                              double dureeEstimeeHeures, double heuresPassees, Set<String> tags,
                              Integer projetId, Integer membreId,
                              String langage, String brancheGit, int pointsComplexite) {
        super(id, titre, description, statut, priorite, dateCreation, dateEcheance,
                dureeEstimeeHeures, heuresPassees, tags, projetId, membreId);
        this.langage = (langage == null || langage.isBlank()) ? "Java 21" : langage.trim();
        this.brancheGit = (brancheGit == null || brancheGit.isBlank()) ? "feature/task" : brancheGit.trim();
        this.pointsComplexite = Math.max(1, Math.min(21, pointsComplexite));
    }

    @Override
    public TypeTache getTypeTache() {
        return TypeTache.DEV;
    }

    @Override
    public double calculerChargeEffective() {
        // Prend en compte la marge de revue de code et d'intégration selon la complexité
        return getDureeEstimeeHeures() * (1.0 + pointsComplexite * 0.04);
    }

    @Override
    public int calculerScoreUrgence() {
        if (getStatut() == StatutTache.TERMINEE) {
            return 0;
        }
        return calculerBaseUrgence() + (pointsComplexite * 2);
    }

    @Override
    public String getDetailsSpecifiques() {
        return String.format(Locale.ROOT, "Langage: %s | Branche: %s | Complexité: %d pts",
                langage, brancheGit, pointsComplexite);
    }

    public String getLangage() {
        return langage;
    }

    public void setLangage(String langage) {
        this.langage = langage;
    }

    public String getBrancheGit() {
        return brancheGit;
    }

    public void setBrancheGit(String brancheGit) {
        this.brancheGit = brancheGit;
    }

    public int getPointsComplexite() {
        return pointsComplexite;
    }

    public void setPointsComplexite(int pointsComplexite) {
        this.pointsComplexite = Math.max(1, Math.min(21, pointsComplexite));
    }
}
