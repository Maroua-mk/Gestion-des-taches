package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.dao.CommentaireDao;
import ma.emsi.taskmanager.dao.TacheDao;
import ma.emsi.taskmanager.exception.EntiteIntrouvableException;
import ma.emsi.taskmanager.exception.ValidationException;
import ma.emsi.taskmanager.generic.InMemoryRepository;
import ma.emsi.taskmanager.model.Commentaire;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Service métier central de gestion des Tâches et de leurs Commentaires.
 * Aucune dépendance vers la Console ni vers JavaFX ("Règle d'or" de l'énoncé).
 */
public class TacheService {

    private final TacheDao tacheDao;
    private final CommentaireDao commentaireDao;
    private final JournalService journalService;
    private final InMemoryRepository<Tache, Integer> cacheTaches = new InMemoryRepository<>(null);

    public TacheService(TacheDao tacheDao, CommentaireDao commentaireDao, JournalService journalService) {
        this.tacheDao = tacheDao;
        this.commentaireDao = commentaireDao;
        this.journalService = journalService;
    }

    public List<Tache> listerToutesLesTaches() {
        List<Tache> taches = tacheDao.findAll();
        cacheTaches.reinitialiser(taches);
        return taches;
    }

    public Tache obtenirTacheOuErreur(int id) {
        return tacheDao.findById(id)
                .orElseThrow(() -> new EntiteIntrouvableException("Tâche", id));
    }

    public Optional<Tache> chercherTacheParId(int id) {
        return tacheDao.findById(id);
    }

    public List<Tache> listerParProjet(int projetId) {
        return tacheDao.findByProjetId(projetId);
    }

    public Tache creerOuModifierTache(Tache tache) {
        validerTache(tache);
        boolean creation = (tache.getId() == null);
        if (tache.getStatut() == StatutTache.TERMINEE && tache.getHeuresPassees() <= 0) {
            tache.setHeuresPassees(tache.getDureeEstimeeHeures());
        }
        Tache sauvegardee = tacheDao.sauvegarder(tache);
        cacheTaches.sauvegarder(sauvegardee);
        journalService.actionMetier(creation ? "AJOUT_TACHE" : "MODIF_TACHE",
                "[" + sauvegardee.getTypeTache() + "] #" + sauvegardee.getId() + " « " + sauvegardee.getTitre()
                        + " » (" + sauvegardee.getStatut().getLibelle() + ", "
                        + sauvegardee.getPriorite().getLibelle() + ")");
        return sauvegardee;
    }

    public void changerStatut(int tacheId, StatutTache nouveauStatut) {
        if (nouveauStatut == null) {
            throw new ValidationException("Le nouveau statut est obligatoire.");
        }
        Tache tache = obtenirTacheOuErreur(tacheId);
        double heures = tache.getHeuresPassees();
        if (nouveauStatut == StatutTache.TERMINEE && heures < tache.getDureeEstimeeHeures()) {
            heures = tache.getDureeEstimeeHeures();
        }
        tacheDao.modifierStatutEtHeures(tacheId, nouveauStatut, heures);
        journalService.actionMetier("STATUT_TACHE",
                "Tâche #" + tacheId + " « " + tache.getTitre() + " » passée à " + nouveauStatut.getLibelle());
    }

    public void appliquerClotureSimulation(List<Integer> idsTachesTraitees) {
        for (Integer id : idsTachesTraitees) {
            tacheDao.findById(id).ifPresent(t ->
                    tacheDao.modifierStatutEtHeures(id, StatutTache.TERMINEE,
                            Math.max(t.getHeuresPassees(), t.calculerChargeEffective())));
        }
        if (!idsTachesTraitees.isEmpty()) {
            journalService.actionMetier("SIMULATION_PERSISTEE",
                    idsTachesTraitees.size() + " tâche(s) marquée(s) comme Terminées dans MySQL suite au Sprint.");
        }
    }

    public boolean supprimerTache(int id) {
        Optional<Tache> existante = tacheDao.findById(id);
        boolean supprimee = tacheDao.supprimer(id);
        if (supprimee) {
            cacheTaches.supprimer(id);
            journalService.actionMetier("SUPPRESSION_TACHE",
                    "Tâche #" + id + existante.map(t -> " « " + t.getTitre() + " »").orElse("") + " supprimée.");
        }
        return supprimee;
    }

    public List<Commentaire> listerCommentaires(int tacheId) {
        return commentaireDao.findByTacheId(tacheId);
    }

    public Commentaire ajouterCommentaire(int tacheId, String auteur, String contenu, boolean genereParIA) {
        if (contenu == null || contenu.isBlank()) {
            throw new ValidationException("Le contenu du commentaire ne peut pas être vide.");
        }
        obtenirTacheOuErreur(tacheId);
        String nomAuteur = (auteur == null || auteur.isBlank()) ? "Utilisateur" : auteur.trim();
        Commentaire c = new Commentaire(null, tacheId, nomAuteur, contenu.trim(), LocalDateTime.now(), genereParIA);
        Commentaire sauvegarde = commentaireDao.sauvegarder(c);
        journalService.actionMetier(genereParIA ? "COMMENTAIRE_IA" : "COMMENTAIRE",
                "Ajouté sur la tâche #" + tacheId + " par " + nomAuteur);
        return sauvegarde;
    }

    public InMemoryRepository<Tache, Integer> getCacheTaches() {
        return cacheTaches;
    }

    private void validerTache(Tache tache) {
        if (tache == null) {
            throw new ValidationException("La tâche ne peut pas être nulle.");
        }
        if (tache.getTitre() == null || tache.getTitre().isBlank()) {
            throw new ValidationException("Le titre de la tâche est obligatoire.");
        }
        if (tache.getProjetId() == null) {
            throw new ValidationException("Chaque tâche doit être rattachée à un projet.");
        }
        if (tache.getDateCreation() == null || tache.getDateEcheance() == null) {
            throw new ValidationException("Les dates de création et d'échéance sont obligatoires.");
        }
        if (tache.getDateEcheance().isBefore(tache.getDateCreation())) {
            throw new ValidationException("La date d'échéance ne peut pas précéder la date de création.");
        }
        if (tache.getDureeEstimeeHeures() <= 0) {
            throw new ValidationException("La durée estimée doit être strictement positive.");
        }
        if (tache.getHeuresPassees() < 0) {
            throw new ValidationException("Les heures passées ne peuvent pas être négatives.");
        }
        tache.setTitre(tache.getTitre().trim());
    }
}
