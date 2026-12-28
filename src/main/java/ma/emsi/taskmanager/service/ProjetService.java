package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.dao.MembreDao;
import ma.emsi.taskmanager.dao.ProjetDao;
import ma.emsi.taskmanager.exception.EntiteIntrouvableException;
import ma.emsi.taskmanager.exception.ValidationException;
import ma.emsi.taskmanager.generic.InMemoryRepository;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Projet;

import java.util.List;
import java.util.Optional;

/**
 * Service métier de gestion des Projets et des Membres de l'équipe.
 * Sépare strictement la validation métier de la persistance JDBC et des interfaces Console / JavaFX.
 */
public class ProjetService {

    private final ProjetDao projetDao;
    private final MembreDao membreDao;
    private final JournalService journalService;
    private final InMemoryRepository<Projet, Integer> cacheProjets = new InMemoryRepository<>(null);
    private final InMemoryRepository<Membre, Integer> cacheMembres = new InMemoryRepository<>(null);

    public ProjetService(ProjetDao projetDao, MembreDao membreDao, JournalService journalService) {
        this.projetDao = projetDao;
        this.membreDao = membreDao;
        this.journalService = journalService;
    }

    // =========================================================================
    // Gestion des Projets
    // =========================================================================

    public List<Projet> listerProjets() {
        List<Projet> projets = projetDao.findAll();
        cacheProjets.reinitialiser(projets);
        return projets;
    }

    public Projet obtenirProjetOuErreur(int id) {
        return projetDao.findById(id)
                .orElseThrow(() -> new EntiteIntrouvableException("Projet", id));
    }

    public Optional<Projet> chercherProjetParId(Integer id) {
        return id == null ? Optional.empty() : projetDao.findById(id);
    }

    public Projet creerOuModifierProjet(Projet projet) {
        validerProjet(projet);
        Optional<Projet> existantCode = projetDao.findByCode(projet.getCode());
        if (existantCode.isPresent() && !existantCode.get().getId().equals(projet.getId())) {
            throw new ValidationException("Un autre projet utilise déjà le code : " + projet.getCode());
        }
        boolean creation = (projet.getId() == null);
        Projet sauvegarde = projetDao.sauvegarder(projet);
        cacheProjets.sauvegarder(sauvegarde);
        journalService.actionMetier(creation ? "AJOUT_PROJET" : "MODIF_PROJET",
                sauvegarde.getCode() + " - " + sauvegarde.getNom() + " (ID=" + sauvegarde.getId() + ")");
        return sauvegarde;
    }

    public boolean supprimerProjet(int id) {
        Optional<Projet> existant = projetDao.findById(id);
        boolean supprime = projetDao.supprimer(id);
        if (supprime) {
            cacheProjets.supprimer(id);
            journalService.actionMetier("SUPPRESSION_PROJET",
                    "Projet #" + id + existant.map(p -> " (" + p.getCode() + ")").orElse("") + " supprimé.");
        }
        return supprime;
    }

    private void validerProjet(Projet projet) {
        if (projet == null) {
            throw new ValidationException("Le projet ne peut pas être nul.");
        }
        if (projet.getCode() == null || projet.getCode().isBlank()) {
            throw new ValidationException("Le code du projet est obligatoire.");
        }
        if (projet.getNom() == null || projet.getNom().isBlank()) {
            throw new ValidationException("Le nom du projet est obligatoire.");
        }
        if (projet.getDateDebut() == null || projet.getDateEcheance() == null) {
            throw new ValidationException("Les dates du projet sont obligatoires.");
        }
        if (projet.getDateEcheance().isBefore(projet.getDateDebut())) {
            throw new ValidationException("La date d'échéance du projet doit être postérieure ou égale à sa date de début.");
        }
        if (projet.getBudgetHeures() <= 0) {
            throw new ValidationException("Le budget d'heures doit être strictement supérieur à 0.");
        }
    }

    // =========================================================================
    // Gestion des Membres
    // =========================================================================

    public List<Membre> listerMembres() {
        List<Membre> membres = membreDao.findAll();
        cacheMembres.reinitialiser(membres);
        return membres;
    }

    public Membre obtenirMembreOuErreur(int id) {
        return membreDao.findById(id)
                .orElseThrow(() -> new EntiteIntrouvableException("Membre", id));
    }

    public Membre creerOuModifierMembre(Membre membre) {
        validerMembre(membre);
        boolean creation = (membre.getId() == null);
        Membre sauvegarde = membreDao.sauvegarder(membre);
        cacheMembres.sauvegarder(sauvegarde);
        journalService.actionMetier(creation ? "AJOUT_MEMBRE" : "MODIF_MEMBRE",
                sauvegarde.getNom() + " <" + sauvegarde.getEmail() + "> (ID=" + sauvegarde.getId() + ")");
        return sauvegarde;
    }

    public boolean supprimerMembre(int id) {
        Optional<Membre> existant = membreDao.findById(id);
        boolean supprime = membreDao.supprimer(id);
        if (supprime) {
            cacheMembres.supprimer(id);
            journalService.actionMetier("SUPPRESSION_MEMBRE",
                    "Membre #" + id + existant.map(m -> " (" + m.getNom() + ")").orElse("") + " supprimé.");
        }
        return supprime;
    }

    private void validerMembre(Membre membre) {
        if (membre == null) {
            throw new ValidationException("Le membre ne peut pas être nul.");
        }
        if (membre.getNom() == null || membre.getNom().isBlank()) {
            throw new ValidationException("Le nom du membre est obligatoire.");
        }
        if (membre.getEmail() == null || !membre.getEmail().contains("@")) {
            throw new ValidationException("Veuillez saisir une adresse e-mail valide.");
        }
        if (membre.getRole() == null || membre.getRole().isBlank()) {
            throw new ValidationException("Le rôle du membre est obligatoire.");
        }
        if (membre.getCapaciteHebdoHeures() <= 0 || membre.getCapaciteHebdoHeures() > 80) {
            throw new ValidationException("La capacité hebdomadaire doit être comprise entre 1 et 80 heures.");
        }
    }
}
