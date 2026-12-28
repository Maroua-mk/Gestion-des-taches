package ma.emsi.taskmanager.model;

import ma.emsi.taskmanager.generic.Identifiable;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Classe abstraite racine de la hiérarchie polymorphe des tâches.
 * Implémente :
 *  - Identifiable<Integer> (généricité)
 *  - Planifiable (interface métier)
 *  - Comparable<Tache> (tri naturel par score d'urgence décroissant puis échéance)
 *  - Serializable (sauvegarde binaire .ser avec attribut transient)
 */
public abstract class Tache implements Identifiable<Integer>, Planifiable, Comparable<Tache>, Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private String titre;
    private String description;
    private StatutTache statut;
    private Priorite priorite;
    private LocalDate dateCreation;
    private LocalDate dateEcheance;
    private double dureeEstimeeHeures;
    private double heuresPassees;
    private final Set<String> tags = new LinkedHashSet<>();
    private Integer projetId;
    private Integer membreId;

    /**
     * Attribut transient : utilisé en session mémoire mais volontairement exclu de la sérialisation (.ser).
     */
    private transient String noteSessionTemporaire;

    protected Tache() {
        this.statut = StatutTache.A_FAIRE;
        this.priorite = Priorite.MOYENNE;
        this.dateCreation = LocalDate.now();
        this.dateEcheance = LocalDate.now().plusDays(7);
        this.dureeEstimeeHeures = 2.0;
        this.heuresPassees = 0.0;
    }

    protected Tache(Integer id, String titre, String description, StatutTache statut,
                    Priorite priorite, LocalDate dateCreation, LocalDate dateEcheance,
                    double dureeEstimeeHeures, double heuresPassees,
                    Set<String> tags, Integer projetId, Integer membreId) {
        this.id = id;
        this.titre = titre;
        this.description = description != null ? description : "";
        this.statut = statut != null ? statut : StatutTache.A_FAIRE;
        this.priorite = priorite != null ? priorite : Priorite.MOYENNE;
        this.dateCreation = dateCreation != null ? dateCreation : LocalDate.now();
        this.dateEcheance = dateEcheance != null ? dateEcheance : this.dateCreation.plusDays(7);
        this.dureeEstimeeHeures = Math.max(0.25, dureeEstimeeHeures);
        this.heuresPassees = Math.max(0.0, heuresPassees);
        definirTags(tags);
        this.projetId = projetId;
        this.membreId = membreId;
    }

    /**
     * Classe imbriquée statique exposant des comparateurs sous les trois formes du Chapitre 1 :
     * classe anonyme, expression lambda et référence de méthode.
     */
    public static final class Comparateurs {
        private Comparateurs() {
        }

        /** Forme 1 : Classe anonyme (tri par charge effective décroissante). */
        public static final Comparator<Tache> PAR_CHARGE_DECROISSANTE = new Comparator<Tache>() {
            @Override
            public int compare(Tache t1, Tache t2) {
                return Double.compare(t2.calculerChargeEffective(), t1.calculerChargeEffective());
            }
        };

        /** Forme 2 : Expression lambda (tri par poids de priorité décroissant). */
        public static final Comparator<Tache> PAR_PRIORITE =
                (t1, t2) -> Integer.compare(t2.getPriorite().getPoids(), t1.getPriorite().getPoids());

        /** Forme 3 : Référence de méthode (tri chronologique par date d'échéance). */
        public static final Comparator<Tache> PAR_ECHEANCE =
                Comparator.comparing(Tache::getDateEcheance)
                        .thenComparing(Tache::getTitre, String.CASE_INSENSITIVE_ORDER);
    }

    public abstract TypeTache getTypeTache();

    public abstract String getDetailsSpecifiques();

    public static Set<String> parserTags(String texteCsv) {
        if (texteCsv == null || texteCsv.isBlank()) {
            return new LinkedHashSet<>();
        }
        return Arrays.stream(texteCsv.split(","))
                .map(String::trim)
                .map(String::toLowerCase)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    protected int calculerBaseUrgence() {
        if (statut == StatutTache.TERMINEE) {
            return 0;
        }
        int score = priorite.getPoids() * 18;
        long joursRestants = ChronoUnit.DAYS.between(LocalDate.now(), dateEcheance);
        if (joursRestants < 0) {
            score += 35 + (int) Math.min(25, Math.abs(joursRestants) * 2);
        } else if (joursRestants <= 2) {
            score += 24;
        } else if (joursRestants <= 7) {
            score += 12;
        }
        if (statut == StatutTache.BLOQUEE) {
            score += 15;
        }
        return score;
    }

    @Override
    public boolean estEnRetard() {
        return statut != StatutTache.TERMINEE
                && dateEcheance != null
                && dateEcheance.isBefore(LocalDate.now());
    }

    @Override
    public String diagnostiquerRisque() {
        if (statut == StatutTache.TERMINEE) {
            return "Terminée";
        }
        int score = calculerScoreUrgence();
        if (estEnRetard() || score >= 85) {
            return "CRITIQUE (Intervention immédiate)";
        }
        if (score >= 60 || statut == StatutTache.BLOQUEE) {
            return "ÉLEVÉ (À surveiller)";
        }
        if (score >= 35) {
            return "MODÉRÉ";
        }
        return "FAIBLE";
    }

    public double calculerProgressionPourcent() {
        if (statut == StatutTache.TERMINEE) {
            return 100.0;
        }
        if (dureeEstimeeHeures <= 0) {
            return 0.0;
        }
        return Math.min(95.0, (heuresPassees / dureeEstimeeHeures) * 100.0);
    }

    public double calculerResteAFaireHeures() {
        if (statut == StatutTache.TERMINEE) {
            return 0.0;
        }
        return Math.max(0.5, calculerChargeEffective() - heuresPassees);
    }

    @Override
    public int compareTo(Tache autre) {
        int cmpScore = Integer.compare(autre.calculerScoreUrgence(), this.calculerScoreUrgence());
        if (cmpScore != 0) {
            return cmpScore;
        }
        int cmpDate = this.dateEcheance.compareTo(autre.dateEcheance);
        if (cmpDate != 0) {
            return cmpDate;
        }
        return Integer.compare(
                this.id != null ? this.id : Integer.MAX_VALUE,
                autre.id != null ? autre.id : Integer.MAX_VALUE
        );
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public StatutTache getStatut() {
        return statut;
    }

    public void setStatut(StatutTache statut) {
        this.statut = statut;
    }

    public Priorite getPriorite() {
        return priorite;
    }

    public void setPriorite(Priorite priorite) {
        this.priorite = priorite;
    }

    public LocalDate getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDate dateCreation) {
        this.dateCreation = dateCreation;
    }

    public LocalDate getDateEcheance() {
        return dateEcheance;
    }

    public void setDateEcheance(LocalDate dateEcheance) {
        this.dateEcheance = dateEcheance;
    }

    public double getDureeEstimeeHeures() {
        return dureeEstimeeHeures;
    }

    public void setDureeEstimeeHeures(double dureeEstimeeHeures) {
        this.dureeEstimeeHeures = dureeEstimeeHeures;
    }

    public double getHeuresPassees() {
        return heuresPassees;
    }

    public void setHeuresPassees(double heuresPassees) {
        this.heuresPassees = heuresPassees;
    }

    public Set<String> getTags() {
        return Collections.unmodifiableSet(tags);
    }

    public void definirTags(Set<String> nouveauxTags) {
        this.tags.clear();
        if (nouveauxTags != null) {
            nouveauxTags.stream()
                    .filter(t -> t != null && !t.isBlank())
                    .map(t -> t.trim().toLowerCase())
                    .forEach(this.tags::add);
        }
    }

    public String getTagsCsv() {
        return String.join(",", tags);
    }

    public Integer getProjetId() {
        return projetId;
    }

    public void setProjetId(Integer projetId) {
        this.projetId = projetId;
    }

    public Integer getMembreId() {
        return membreId;
    }

    public void setMembreId(Integer membreId) {
        this.membreId = membreId;
    }

    public String getNoteSessionTemporaire() {
        return noteSessionTemporaire;
    }

    public void setNoteSessionTemporaire(String noteSessionTemporaire) {
        this.noteSessionTemporaire = noteSessionTemporaire;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "#%s [%s | %s | %s] %s (Échéance: %s, Charge eff.: %.1fh, Urgence: %d)",
                id != null ? id : "?",
                getTypeTache().name(),
                priorite.getLibelle(),
                statut.getLibelle(),
                titre,
                dateEcheance,
                calculerChargeEffective(),
                calculerScoreUrgence());
    }
}
