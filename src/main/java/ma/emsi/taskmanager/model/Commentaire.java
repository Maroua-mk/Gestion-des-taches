package ma.emsi.taskmanager.model;

import ma.emsi.taskmanager.generic.Identifiable;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Entité métier représentant un Commentaire (humain ou généré par l'Assistant IA) associé à une tâche.
 */
public class Commentaire implements Identifiable<Integer>, Serializable {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Integer id;
    private Integer tacheId;
    private String auteurNom;
    private String contenu;
    private LocalDateTime dateCreation;
    private boolean genereParIA;

    public Commentaire() {
        this.dateCreation = LocalDateTime.now();
    }

    public Commentaire(Integer id, Integer tacheId, String auteurNom,
                       String contenu, LocalDateTime dateCreation, boolean genereParIA) {
        this.id = id;
        this.tacheId = tacheId;
        this.auteurNom = auteurNom;
        this.contenu = contenu;
        this.dateCreation = dateCreation != null ? dateCreation : LocalDateTime.now();
        this.genereParIA = genereParIA;
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getTacheId() {
        return tacheId;
    }

    public void setTacheId(Integer tacheId) {
        this.tacheId = tacheId;
    }

    public String getAuteurNom() {
        return auteurNom;
    }

    public void setAuteurNom(String auteurNom) {
        this.auteurNom = auteurNom;
    }

    public String getContenu() {
        return contenu;
    }

    public void setContenu(String contenu) {
        this.contenu = contenu;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    public boolean isGenereParIA() {
        return genereParIA;
    }

    public void setGenereParIA(boolean genereParIA) {
        this.genereParIA = genereParIA;
    }

    @Override
    public String toString() {
        String badge = genereParIA ? "[IA] " : "";
        return "[" + dateCreation.format(FORMAT_DATE) + "] " + badge + auteurNom + " : " + contenu;
    }
}
