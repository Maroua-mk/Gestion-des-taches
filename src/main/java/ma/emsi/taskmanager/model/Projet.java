package ma.emsi.taskmanager.model;

import ma.emsi.taskmanager.exception.ValidationException;
import ma.emsi.taskmanager.generic.Identifiable;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Entité métier représentant un Projet collaboratif.
 * Contient deux classes imbriquées statiques justifiées :
 *  - Projet.Jalon : étape clé interne d'un projet
 *  - Projet.Builder : patron Builder fluide de construction validée
 */
public class Projet implements Identifiable<Integer>, Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private String code;
    private String nom;
    private String description;
    private LocalDate dateDebut;
    private LocalDate dateEcheance;
    private double budgetHeures;
    private StatutProjet statut;
    private final List<Jalon> jalons = new ArrayList<>();

    public Projet() {
        this.dateDebut = LocalDate.now();
        this.dateEcheance = LocalDate.now().plusMonths(1);
        this.budgetHeures = 40.0;
        this.statut = StatutProjet.ACTIF;
    }

    private Projet(Builder builder) {
        this.id = builder.id;
        this.code = builder.code.trim().toUpperCase();
        this.nom = builder.nom.trim();
        this.description = builder.description;
        this.dateDebut = builder.dateDebut;
        this.dateEcheance = builder.dateEcheance;
        this.budgetHeures = builder.budgetHeures;
        this.statut = builder.statut;
        this.jalons.addAll(builder.jalons);
    }

    /**
     * Classe imbriquée statique n°1 : Jalon (étape clé d'un projet).
     */
    public static class Jalon implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String titre;
        private final LocalDate dateCible;
        private boolean atteint;

        public Jalon(String titre, LocalDate dateCible, boolean atteint) {
            if (titre == null || titre.isBlank()) {
                throw new ValidationException("Le titre d'un jalon est obligatoire.");
            }
            this.titre = titre.trim();
            this.dateCible = Objects.requireNonNullElseGet(dateCible, LocalDate::now);
            this.atteint = atteint;
        }

        public String getTitre() {
            return titre;
        }

        public LocalDate getDateCible() {
            return dateCible;
        }

        public boolean isAtteint() {
            return atteint;
        }

        public void setAtteint(boolean atteint) {
            this.atteint = atteint;
        }

        public String encoder() {
            return titre.replace("|", "-").replace(";", ",")
                    + "|" + dateCible
                    + "|" + atteint;
        }

        public static Jalon decoder(String segment) {
            String[] parties = segment.split("\\|");
            String t = parties.length > 0 ? parties[0].trim() : "Jalon";
            LocalDate d = parties.length > 1 ? LocalDate.parse(parties[1].trim()) : LocalDate.now();
            boolean ok = parties.length > 2 && Boolean.parseBoolean(parties[2].trim());
            return new Jalon(t, d, ok);
        }

        @Override
        public String toString() {
            return (atteint ? "[✓] " : "[ ] ") + titre + " (" + dateCible + ")";
        }
    }

    /**
     * Classe imbriquée statique n°2 : Builder fluide avec validation métier.
     */
    public static class Builder {
        private Integer id;
        private final String code;
        private final String nom;
        private String description = "";
        private LocalDate dateDebut = LocalDate.now();
        private LocalDate dateEcheance = LocalDate.now().plusMonths(1);
        private double budgetHeures = 40.0;
        private StatutProjet statut = StatutProjet.ACTIF;
        private final List<Jalon> jalons = new ArrayList<>();

        public Builder(String code, String nom) {
            this.code = code;
            this.nom = nom;
        }

        public Builder id(Integer id) {
            this.id = id;
            return this;
        }

        public Builder description(String description) {
            this.description = description != null ? description.trim() : "";
            return this;
        }

        public Builder dates(LocalDate debut, LocalDate echeance) {
            this.dateDebut = debut;
            this.dateEcheance = echeance;
            return this;
        }

        public Builder budgetHeures(double budgetHeures) {
            this.budgetHeures = budgetHeures;
            return this;
        }

        public Builder statut(StatutProjet statut) {
            this.statut = statut != null ? statut : StatutProjet.ACTIF;
            return this;
        }

        public Builder ajouterJalon(String titre, LocalDate dateCible, boolean atteint) {
            this.jalons.add(new Jalon(titre, dateCible, atteint));
            return this;
        }

        public Builder jalonsDepuisTexte(String texteEncode) {
            if (texteEncode != null && !texteEncode.isBlank()) {
                Arrays.stream(texteEncode.split(";"))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(Jalon::decoder)
                        .forEach(this.jalons::add);
            }
            return this;
        }

        public Projet build() {
            if (code == null || code.isBlank()) {
                throw new ValidationException("Le code du projet est obligatoire.");
            }
            if (nom == null || nom.isBlank()) {
                throw new ValidationException("Le nom du projet est obligatoire.");
            }
            if (dateDebut == null || dateEcheance == null) {
                throw new ValidationException("Les dates de début et d'échéance du projet sont obligatoires.");
            }
            if (dateEcheance.isBefore(dateDebut)) {
                throw new ValidationException("La date d'échéance du projet ne peut pas précéder la date de début.");
            }
            if (budgetHeures <= 0) {
                throw new ValidationException("Le budget d'heures du projet doit être strictement positif.");
            }
            this.code.trim();
            return new Projet(this);
        }
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
    public void setId(Integer id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDate getDateEcheance() {
        return dateEcheance;
    }

    public void setDateEcheance(LocalDate dateEcheance) {
        this.dateEcheance = dateEcheance;
    }

    public double getBudgetHeures() {
        return budgetHeures;
    }

    public void setBudgetHeures(double budgetHeures) {
        this.budgetHeures = budgetHeures;
    }

    public StatutProjet getStatut() {
        return statut;
    }

    public void setStatut(StatutProjet statut) {
        this.statut = statut;
    }

    public List<Jalon> getJalons() {
        return Collections.unmodifiableList(jalons);
    }

    public void ajouterJalon(Jalon jalon) {
        if (jalon != null) {
            this.jalons.add(jalon);
        }
    }

    public String encoderJalons() {
        return jalons.stream()
                .map(Jalon::encoder)
                .collect(Collectors.joining(";"));
    }

    @Override
    public String toString() {
        return "[" + code + "] " + nom;
    }
}
