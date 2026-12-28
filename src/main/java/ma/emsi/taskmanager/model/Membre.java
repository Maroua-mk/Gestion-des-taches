package ma.emsi.taskmanager.model;

import ma.emsi.taskmanager.generic.Identifiable;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Entité métier représentant un Membre de l'équipe projet.
 * Utilise un Set<String> pour garantir l'unicité des compétences techniques.
 */
public class Membre implements Identifiable<Integer>, Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private String nom;
    private String email;
    private String role;
    private double capaciteHebdoHeures;
    private final Set<String> competences = new LinkedHashSet<>();

    public Membre() {
        this.capaciteHebdoHeures = 35.0;
    }

    public Membre(Integer id, String nom, String email, String role,
                  double capaciteHebdoHeures, Set<String> competences) {
        this.id = id;
        this.nom = nom;
        this.email = email;
        this.role = role;
        this.capaciteHebdoHeures = capaciteHebdoHeures;
        definirCompetences(competences);
    }

    public static Set<String> parserCompetences(String texteCsv) {
        if (texteCsv == null || texteCsv.isBlank()) {
            return new LinkedHashSet<>();
        }
        return Arrays.stream(texteCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
    public void setId(Integer id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public double getCapaciteHebdoHeures() {
        return capaciteHebdoHeures;
    }

    public void setCapaciteHebdoHeures(double capaciteHebdoHeures) {
        this.capaciteHebdoHeures = capaciteHebdoHeures;
    }

    public Set<String> getCompetences() {
        return Collections.unmodifiableSet(competences);
    }

    public void definirCompetences(Set<String> nouvellesCompetences) {
        this.competences.clear();
        if (nouvellesCompetences != null) {
            nouvellesCompetences.stream()
                    .filter(c -> c != null && !c.isBlank())
                    .map(String::trim)
                    .forEach(this.competences::add);
        }
    }

    public void ajouterCompetence(String competence) {
        if (competence != null && !competence.isBlank()) {
            this.competences.add(competence.trim());
        }
    }

    public boolean possedeCompetence(String recherche) {
        if (recherche == null || recherche.isBlank()) {
            return false;
        }
        String cible = recherche.trim().toLowerCase();
        return competences.stream()
                .anyMatch(c -> c.toLowerCase().contains(cible) || cible.contains(c.toLowerCase()));
    }

    public String getCompetencesCsv() {
        return String.join(",", competences);
    }

    @Override
    public String toString() {
        return nom + " (" + role + ")";
    }
}
