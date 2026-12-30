package ma.emsi.taskmanager.console;

import ma.emsi.taskmanager.dao.DatabaseConnection;
import ma.emsi.taskmanager.generic.ResultatIA;
import ma.emsi.taskmanager.model.Commentaire;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.SeveriteIncident;
import ma.emsi.taskmanager.model.StatutProjet;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheIncident;
import ma.emsi.taskmanager.model.TacheLivrable;
import ma.emsi.taskmanager.model.TacheStandard;
import ma.emsi.taskmanager.model.TypeTache;
import ma.emsi.taskmanager.service.AssistantIAService;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.service.SimulateurEquipeService;
import ma.emsi.taskmanager.service.StatistiquesService;
import ma.emsi.taskmanager.util.AppConfig;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

/**
 * Phase 1 — Application Console interactive complète (Jalons 2 & 3 de l'énoncé).
 * Gestionnaire universel multi-domaines (Standard, Incident, Livrable) reposant
 * exclusivement sur ServiceContext (aucune logique métier dupliquée, aucun SQL ici).
 */
public class ConsoleApp {

    private final ServiceContext ctx;
    private final Scanner scanner;

    public ConsoleApp(ServiceContext ctx) {
        this.ctx = ctx;
        this.scanner = new Scanner(System.in, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.out.println("============================================================================");
        System.out.println("   SMARTTASK MANAGER — GESTIONNAIRE UNIVERSEL CONSOLE (JAVA AVANCÉ · IA)   ");
        System.out.println("============================================================================");
        try {
            ServiceContext contexte = ServiceContext.getInstance();
            contexte.getJournalService().info("Démarrage de l'application en mode Console.");
            new ConsoleApp(contexte).bouclePrincipale();
        } catch (Exception e) {
            System.err.println("\n[ERREUR CRITIQUE] " + e.getMessage());
            System.err.println("Vérifiez qu'Apache et MySQL sont bien démarrés dans XAMPP (port "
                    + AppConfig.getDbPort() + ").");
        }
    }

    public void bouclePrincipale() {
        boolean continuer = true;
        while (continuer) {
            afficherMenu();
            String choix = lireTexte("Votre choix : ");
            System.out.println();
            try {
                switch (choix) {
                    case "1" -> afficherToutesLesTaches();
                    case "2" -> ajouterNouvelleTache();
                    case "3" -> modifierStatutOuCommenter();
                    case "4" -> supprimerUneTache();
                    case "5" -> menuProjetsEtMembres();
                    case "6" -> rechercherEnStreams();
                    case "7" -> afficherStatistiquesStreams();
                    case "8" -> menuAssistantIA();
                    case "9" -> lancerSimulationMultiThreads();
                    case "10" -> menuExportsEtFichiers();
                    case "0" -> {
                        ctx.getJournalService().info("Fermeture normale de l'application Console.");
                        System.out.println("À bientôt !");
                        continuer = false;
                    }
                    default -> System.out.println("Choix non reconnu. Entrez un numéro entre 0 et 10.");
                }
            } catch (Exception e) {
                System.out.println("[!] Opération refusée : " + e.getMessage());
            }
        }
    }

    private void afficherMenu() {
        boolean iaCloud = ctx.getAssistantIAService().cleGeminiEstConfiguree();
        System.out.println("\n----------------------------------------------------------------------------");
        System.out.println(" Base MySQL : " + AppConfig.getDbName() + " (XAMPP) | Moteur IA : "
                + (iaCloud ? "Gemini Cloud (" + AppConfig.getGeminiModel() + ")" : "Heuristique Local Universel"));
        System.out.println("----------------------------------------------------------------------------");
        System.out.println("  1. Lister toutes les tâches (Standard / Incident / Livrable & score d'urgence)");
        System.out.println("  2. Ajouter une tâche (Standard / Incident / Livrable + aide IA multi-domaines)");
        System.out.println("  3. Changer le statut d'une tâche (déplacement Kanban) ou ajouter un commentaire");
        System.out.println("  4. Supprimer une tâche");
        System.out.println("  5. Gérer les Projets (Builder & Jalons) et les Membres (Set compétences)");
        System.out.println("  6. Recherches multicritères (100 % API Stream)");
        System.out.println("  7. Tableau de bord des statistiques (100 % API Stream)");
        System.out.println("  8. Assistant Intelligence Artificielle (Découpage tous domaines & Audit)");
        System.out.println("  9. Simulation Multi-Threads d'un Sprint (ExecutorService + synchronized)");
        System.out.println(" 10. Entrées/Sorties : Export CSV, Rapport .txt, Sérialisation .ser & Journal");
        System.out.println("  0. Quitter");
        System.out.println("----------------------------------------------------------------------------");
    }

    private void afficherToutesLesTaches() {
        List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
        Map<Integer, Projet> projets = ctx.getStatistiquesService().indexerProjetsParId(ctx.getProjetService().listerProjets());
        Map<Integer, Membre> membres = ctx.getStatistiquesService().indexerMembresParId(ctx.getProjetService().listerMembres());

        System.out.println("=== LISTE DES TÂCHES (" + taches.size() + ") ===");
        taches.stream().sorted().forEach(t -> {
            Projet p = projets.get(t.getProjetId());
            Membre m = t.getMembreId() != null ? membres.get(t.getMembreId()) : null;
            System.out.println(" " + t);
            System.out.println("    Projet: " + (p != null ? p : "#" + t.getProjetId())
                    + " | Assigné: " + (m != null ? m.getNom() : "Non assigné")
                    + " | " + t.getDetailsSpecifiques());
        });
    }

    private void ajouterNouvelleTache() {
        List<Projet> projets = ctx.getProjetService().listerProjets();
        List<Membre> membres = ctx.getProjetService().listerMembres();
        List<Tache> existantes = ctx.getTacheService().listerToutesLesTaches();

        System.out.println("=== AJOUT D'UNE NOUVELLE TÂCHE ===");
        projets.forEach(p -> System.out.println("  Projet #" + p.getId() + " : " + p));
        int projetId = lireEntier("ID du projet : ", projets.isEmpty() ? 1 : projets.get(0).getId());
        ctx.getProjetService().obtenirProjetOuErreur(projetId);

        String titre = lireTexte("Titre de la tâche : ");
        String description = lireTexte("Description : ");

        ResultatIA<AssistantIAService.RecommandationTacheIA> recIA =
                ctx.getAssistantIAService().recommanderAssignationEtPriorite(titre, description, membres, existantes);
        var suggestion = recIA.getContenu();
        System.out.println("\n[Suggestion IA — " + recIA.getMoteurUtilise() + "]");
        System.out.println(suggestion.explicationDetaillee());

        String typeTxt = lireTexte("Type [STANDARD / INCIDENT / LIVRABLE] (Entrée = "
                + suggestion.typeSuggere().name() + ") : ");
        TypeTache type = typeTxt.isBlank()
                ? suggestion.typeSuggere()
                : TypeTache.valueOf(typeTxt.trim().toUpperCase());

        String prioTxt = lireTexte("Priorité [BASSE / MOYENNE / HAUTE / CRITIQUE] (Entrée = "
                + suggestion.prioriteSuggeree().name() + ") : ");
        Priorite priorite = prioTxt.isBlank()
                ? suggestion.prioriteSuggeree()
                : Priorite.valueOf(prioTxt.trim().toUpperCase());

        double duree = lireDouble("Durée estimée en heures (Entrée = " + suggestion.dureeSuggereeHeures() + ") : ",
                suggestion.dureeSuggereeHeures());
        int joursEcheance = lireEntier("Échéance dans combien de jours (Entrée = 7) : ", 7);

        membres.forEach(m -> System.out.println("  Membre #" + m.getId() + " : " + m + " [" + m.getCompetencesCsv() + "]"));
        int defautMembre = suggestion.meilleurMembre() != null ? suggestion.meilleurMembre().getId() : 0;
        int membreChoisi = lireEntier("ID du membre assigné (0 = aucun, Entrée = " + defautMembre + ") : ", defautMembre);
        Integer membreId = membreChoisi > 0 ? membreChoisi : null;

        String tagsDefaut = String.join(",", suggestion.tagsSuggeres());
        String tagsSaisis = lireTexte("Tags séparés par virgule (Entrée = " + tagsDefaut + ") : ");
        Set<String> tags = Tache.parserTags(tagsSaisis.isBlank() ? tagsDefaut : tagsSaisis);

        LocalDate aujourdhui = LocalDate.now();
        LocalDate echeance = aujourdhui.plusDays(Math.max(1, joursEcheance));

        Tache nouvelle = switch (type) {
            case STANDARD -> {
                String domaine = lireTexte("Domaine [IT, Marketing, Études, Événementiel, RH, Perso...] (Entrée = "
                        + suggestion.domaineOuDetailSuggere() + ") : ");
                String contexte = lireTexte("Contexte / Lieu (Entrée = Hybride) : ");
                int effort = lireEntier("Points d'effort 1..13 (Entrée = 5) : ", 5);
                yield new TacheStandard(null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, duree, 0.0, tags, projetId, membreId,
                        domaine.isBlank() ? suggestion.domaineOuDetailSuggere() : domaine,
                        contexte.isBlank() ? "Hybride" : contexte,
                        effort);
            }
            case INCIDENT -> {
                String sevTxt = lireTexte("Sévérité [MINEURE / MAJEURE / CRITIQUE / BLOQUANTE] (Entrée = MAJEURE) : ");
                SeveriteIncident sev = sevTxt.isBlank()
                        ? SeveriteIncident.MAJEURE
                        : SeveriteIncident.valueOf(sevTxt.trim().toUpperCase());
                String cause = lireTexte("Cause probable (Entrée = À diagnostiquer) : ");
                String bloqTxt = lireTexte("Impact bloquant pour le projet ? [o/N] : ");
                boolean bloquant = bloqTxt.trim().equalsIgnoreCase("o");
                yield new TacheIncident(null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, duree, 0.0, tags, projetId, membreId,
                        sev, cause.isBlank() ? "À diagnostiquer" : cause, bloquant);
            }
            case LIVRABLE -> {
                String typeLiv = lireTexte("Type de livrable (Entrée = " + suggestion.domaineOuDetailSuggere() + ") : ");
                String lien = lireTexte("Lien ou emplacement de ressource (Entrée = Dossier partagé) : ");
                String valTxt = lireTexte("Validation officielle requise ? [O/n] : ");
                boolean validation = !valTxt.trim().equalsIgnoreCase("n");
                yield new TacheLivrable(null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, duree, 0.0, tags, projetId, membreId,
                        typeLiv.isBlank() ? suggestion.domaineOuDetailSuggere() : typeLiv,
                        lien.isBlank() ? "Dossier partagé" : lien,
                        validation);
            }
        };

        Tache creee = ctx.getTacheService().creerOuModifierTache(nouvelle);
        System.out.println("✓ Tâche enregistrée dans MySQL avec l'ID #" + creee.getId() + " : " + creee);
    }

    private void modifierStatutOuCommenter() {
        int id = lireEntier("ID de la tâche : ", -1);
        Tache t = ctx.getTacheService().obtenirTacheOuErreur(id);
        System.out.println("Tâche sélectionnée : " + t);
        System.out.println("  1. Changer le statut (A_FAIRE / EN_COURS / EN_REVUE / TERMINEE / BLOQUEE)");
        System.out.println("  2. Consulter et ajouter un commentaire");
        String sousChoix = lireTexte("Action : ");
        if ("1".equals(sousChoix)) {
            String st = lireTexte("Nouveau statut [A_FAIRE / EN_COURS / EN_REVUE / TERMINEE / BLOQUEE] : ");
            StatutTache nouveau = StatutTache.valueOf(st.trim().toUpperCase());
            ctx.getTacheService().changerStatut(id, nouveau);
            System.out.println("✓ Statut mis à jour à : " + nouveau.getLibelle());
        } else if ("2".equals(sousChoix)) {
            List<Commentaire> commentaires = ctx.getTacheService().listerCommentaires(id);
            System.out.println("--- Commentaires (" + commentaires.size() + ") ---");
            commentaires.forEach(c -> System.out.println("  " + c));
            String auteur = lireTexte("Votre nom (Entrée = Chef de projet) : ");
            String texte = lireTexte("Nouveau commentaire (vide pour annuler) : ");
            if (!texte.isBlank()) {
                ctx.getTacheService().ajouterCommentaire(id, auteur.isBlank() ? "Chef de projet" : auteur, texte, false);
                System.out.println("✓ Commentaire enregistré.");
            }
        }
    }

    private void supprimerUneTache() {
        int id = lireEntier("ID de la tâche à supprimer : ", -1);
        boolean ok = ctx.getTacheService().supprimerTache(id);
        System.out.println(ok ? "✓ Tâche #" + id + " supprimée de MySQL." : "Aucune tâche trouvée avec l'ID #" + id);
    }

    private void menuProjetsEtMembres() {
        System.out.println("  1. Lister les projets et leurs jalons");
        System.out.println("  2. Créer un projet (via Projet.Builder)");
        System.out.println("  3. Lister les membres et leurs compétences (Set<String>)");
        System.out.println("  4. Ajouter un membre");
        String c = lireTexte("Choix : ");
        switch (c) {
            case "1" -> ctx.getProjetService().listerProjets().forEach(p -> {
                System.out.printf(Locale.ROOT, "  #%d %s | Statut: %s | Budget: %.1fh | Échéance: %s%n",
                        p.getId(), p, p.getStatut().getLibelle(), p.getBudgetHeures(), p.getDateEcheance());
                p.getJalons().forEach(j -> System.out.println("      " + j));
            });
            case "2" -> {
                String code = lireTexte("Code projet (ex: PRJ-GALA) : ");
                String nom = lireTexte("Nom du projet : ");
                String desc = lireTexte("Description : ");
                double budget = lireDouble("Budget en heures (Entrée = 80) : ", 80.0);
                int mois = lireEntier("Durée en mois (Entrée = 2) : ", 2);
                String titreJalon = lireTexte("Premier jalon (Entrée = Jalon 1 - Cadrage) : ");

                Projet p = new Projet.Builder(code, nom)
                        .description(desc)
                        .dates(LocalDate.now(), LocalDate.now().plusMonths(Math.max(1, mois)))
                        .budgetHeures(budget)
                        .statut(StatutProjet.ACTIF)
                        .ajouterJalon(titreJalon.isBlank() ? "Jalon 1 - Cadrage" : titreJalon,
                                LocalDate.now().plusDays(14), false)
                        .build();
                Projet cree = ctx.getProjetService().creerOuModifierProjet(p);
                System.out.println("✓ Projet créé avec l'ID #" + cree.getId());
            }
            case "3" -> ctx.getProjetService().listerMembres().forEach(m ->
                    System.out.printf(Locale.ROOT, "  #%d %-20s | %-28s | %.0fh/sem | Compétences: %s%n",
                            m.getId(), m.getNom(), m.getRole(), m.getCapaciteHebdoHeures(), m.getCompetences()));
            case "4" -> {
                String nom = lireTexte("Nom complet : ");
                String email = lireTexte("Email : ");
                String role = lireTexte("Rôle : ");
                double cap = lireDouble("Capacité hebdo en heures (Entrée = 35) : ", 35.0);
                String comps = lireTexte("Compétences séparées par virgule : ");
                Membre m = new Membre(null, nom, email, role, cap, Membre.parserCompetences(comps));
                Membre cree = ctx.getProjetService().creerOuModifierMembre(m);
                System.out.println("✓ Membre ajouté avec l'ID #" + cree.getId());
            }
            default -> System.out.println("Retour au menu principal.");
        }
    }

    private void rechercherEnStreams() {
        List<Tache> toutes = ctx.getTacheService().listerToutesLesTaches();
        String motCle = lireTexte("Mot-clé ou domaine (Entrée = tous) : ");
        String typeTxt = lireTexte("Type [STANDARD / INCIDENT / LIVRABLE] (Entrée = tous) : ");
        TypeTache type = typeTxt.isBlank() ? null : TypeTache.valueOf(typeTxt.trim().toUpperCase());
        String retardTxt = lireTexte("Uniquement les tâches en retard ? [o/N] : ");
        boolean retard = retardTxt.trim().equalsIgnoreCase("o");

        List<Tache> resultats = ctx.getStatistiquesService().rechercherMultiCriteres(
                toutes, motCle, null, null, null, null, type, retard);
        System.out.println("=== " + resultats.size() + " RÉSULTAT(S) TROUVÉ(S) (API STREAM) ===");
        resultats.forEach(t -> System.out.println("  " + t));
    }

    private void afficherStatistiquesStreams() {
        List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
        List<Projet> projets = ctx.getProjetService().listerProjets();
        List<Membre> membres = ctx.getProjetService().listerMembres();
        StatistiquesService stats = ctx.getStatistiquesService();

        System.out.println("=== TABLEAU DE BORD ANALYTIQUE (100 % API STREAM) ===");
        System.out.printf(Locale.ROOT, "• Taux d'achèvement global            : %.1f %%%n",
                stats.calculerTauxCompletionPourcent(taches));
        System.out.printf(Locale.ROOT, "• Charge effective totale             : %.2f h (réalisé : %.2f h)%n",
                stats.calculerTotalChargeEffective(taches), stats.calculerTotalHeuresPassees(taches));
        System.out.printf(Locale.ROOT, "• Tâches en retard                    : %d%n",
                stats.listerTachesEnRetard(taches).size());
        System.out.printf(Locale.ROOT, "• Incidents critiques/bloquants actifs: %d%n",
                stats.compterIncidentsCritiquesOuBloquantsActifs(taches));
        System.out.println("• Répartition par statut              : " + stats.compterParStatut(taches));
        System.out.println("• Répartition par priorité            : " + stats.compterParPriorite(taches));
        System.out.println("• Tâches Standard par domaine         : " + stats.compterTachesStandardParDomaine(taches));
        System.out.println("• Charge par projet (h)               : " + stats.chargeEffectiveParProjet(taches, projets));
        System.out.println("• Classement charge par membre        : " + stats.classerMembresParChargeActive(taches, membres));
        System.out.println("• Tags uniques du système (Set)       : " + stats.extraireTousLesTagsUniques(taches));
        System.out.println("• Top 3 urgences immédiates           :");
        stats.obtenirTopNTachesUrgentes(taches, 3).forEach(t -> System.out.println("    -> " + t));
    }

    private void menuAssistantIA() {
        System.out.println("=== ASSISTANT D'INTELLIGENCE ARTIFICIELLE (MULTI-DOMAINES) ===");
        System.out.println("  1. Découper automatiquement un objectif en sous-tâches et les enregistrer");
        System.out.println("  2. Obtenir un audit stratégique des risques & poser une question à l'IA");
        System.out.println("  3. Configurer / modifier la clé API Google Gemini (" + AppConfig.getGeminiModel() + ")");
        String choix = lireTexte("Choix : ");
        switch (choix) {
            case "1" -> {
                List<Projet> projets = ctx.getProjetService().listerProjets();
                projets.forEach(p -> System.out.println("  #" + p.getId() + " " + p));
                int pid = lireEntier("ID du projet cible : ", projets.isEmpty() ? 1 : projets.get(0).getId());
                Projet cible = ctx.getProjetService().obtenirProjetOuErreur(pid);
                String objectif = lireTexte("Décrivez l'objectif à découper (ex: Organiser un gala, Mémoire, Campagne...) : ");

                var resultat = ctx.getAssistantIAService().decomposerObjectifEnTaches(
                        objectif, cible,
                        ctx.getProjetService().listerMembres(),
                        ctx.getTacheService().listerToutesLesTaches());

                System.out.println("\n--- Propositions générées (" + resultat.getMoteurUtilise()
                        + " en " + resultat.getDureeMs() + " ms) ---");
                resultat.getContenu().forEach(p -> System.out.println("  • " + p));

                String conf = lireTexte("\nEnregistrer ces " + resultat.getContenu().size()
                        + " tâches dans MySQL ? [O/n] : ");
                if (!conf.trim().equalsIgnoreCase("n")) {
                    for (var prop : resultat.getContenu()) {
                        ctx.getTacheService().creerOuModifierTache(prop.convertirEnEntite(pid));
                    }
                    System.out.println("✓ " + resultat.getContenu().size() + " tâches enregistrées dans MySQL !");
                }
            }
            case "2" -> {
                String question = lireTexte("Votre question à l'IA (Entrée = audit complet automatique) : ");
                var diagnostic = ctx.getAssistantIAService().analyserPortefeuilleEtRisques(
                        ctx.getProjetService().listerProjets(),
                        ctx.getProjetService().listerMembres(),
                        ctx.getTacheService().listerToutesLesTaches(),
                        question);
                System.out.println("\n[" + diagnostic.getMoteurUtilise() + " — " + diagnostic.getDureeMs() + " ms]");
                System.out.println(diagnostic.getContenu());
            }
            case "3" -> {
                String cle = lireTexte("Entrez votre clé API Gemini (vide pour revenir au moteur local) : ");
                AppConfig.setGeminiApiKey(cle);
                System.out.println(cle.isBlank()
                        ? "Clé effacée : le moteur IA heuristique local est actif."
                        : "✓ Clé API Gemini sauvegardée dans data/config.properties !");
            }
            default -> System.out.println("Retour.");
        }
    }

    private void lancerSimulationMultiThreads() {
        int threads = lireEntier("Nombre de threads dans le pool (2..8, Entrée = 4) : ", 4);
        double budget = lireDouble("Budget d'heures partagé du Sprint (Entrée = 45.0) : ", 45.0);

        SimulateurEquipeService.RapportSimulation rapport =
                ctx.getSimulateurEquipeService().executerSimulationSprint(
                        ctx.getTacheService().listerToutesLesTaches(),
                        ctx.getProjetService().listerMembres(),
                        threads, budget, 30L,
                        System.out::println
                );

        System.out.println("\n--- Récapitulatif Future<BilanTravailleur> ---");
        rapport.bilansParThread().forEach(b ->
                System.out.printf(Locale.ROOT, "  Pos #%d | %-20s (%s) -> %d tâche(s), %.2f h%n",
                        b.ordreArrivee(), b.nomThread(), b.nomMembre(), b.tachesTraitees(), b.heuresConsommees()));

        if (!rapport.idsTachesTraitees().isEmpty()) {
            String appliquer = lireTexte("Appliquer la clôture des tâches simulées dans MySQL ? [o/N] : ");
            if (appliquer.trim().equalsIgnoreCase("o")) {
                ctx.getTacheService().appliquerClotureSimulation(rapport.idsTachesTraitees());
                System.out.println("✓ Base MySQL mise à jour.");
            }
        }
    }

    private void menuExportsEtFichiers() {
        List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
        List<Projet> projets = ctx.getProjetService().listerProjets();
        List<Membre> membres = ctx.getProjetService().listerMembres();
        StatistiquesService stats = ctx.getStatistiquesService();

        System.out.println("  1. Exporter toutes les tâches en CSV (data/export_taches.csv)");
        System.out.println("  2. Générer le rapport exécutif formaté (data/rapport_projet.txt)");
        System.out.println("  3. Sauvegarder un snapshot binaire par sérialisation (data/sauvegarde_taches.ser)");
        System.out.println("  4. Relire la sauvegarde binaire (.ser)");
        System.out.println("  5. Afficher les 20 dernières entrées du journal (data/journal_operations.log)");
        System.out.println("  6. Réinitialiser la base MySQL avec les données de démonstration");
        String choix = lireTexte("Choix : ");
        switch (choix) {
            case "1" -> {
                Path p = ctx.getExportImportService().exporterTachesCsv(
                        taches, stats.indexerProjetsParId(projets), stats.indexerMembresParId(membres));
                System.out.println("✓ Export CSV généré : " + p.toAbsolutePath());
            }
            case "2" -> {
                Path p = ctx.getExportImportService().genererRapportSyntheseTxt(projets, membres, taches, stats);
                System.out.println("✓ Rapport texte généré : " + p.toAbsolutePath());
            }
            case "3" -> {
                Path p = ctx.getExportImportService().sauvegarderSnapshotBinaire(taches);
                System.out.println("✓ Sauvegarde binaire créée : " + p.toAbsolutePath());
            }
            case "4" -> {
                List<Tache> relues = ctx.getExportImportService().chargerSnapshotBinaire();
                System.out.println("✓ " + relues.size() + " tâche(s) désérialisée(s) avec succès.");
                if (!relues.isEmpty()) {
                    System.out.println("  Première tâche : " + relues.get(0)
                            + " | Champ transient noteSessionTemporaire = " + relues.get(0).getNoteSessionTemporaire());
                }
            }
            case "5" -> {
                System.out.println("--- Journal des opérations ("
                        + ctx.getJournalService().getFichierJournal().toAbsolutePath() + ") ---");
                ctx.getJournalService().lireDernieresLignes(20).forEach(System.out::println);
            }
            case "6" -> {
                DatabaseConnection.reinitialiserDepuisScriptSql();
                ctx.getJournalService().actionMetier("RESET_SQL", "Base MySQL réinitialisée depuis sql/schema_mysql.sql");
                System.out.println("✓ Base MySQL réinitialisée avec les données multi-domaines.");
            }
            default -> System.out.println("Retour.");
        }
    }

    private String lireTexte(String invite) {
        System.out.print(invite);
        return scanner.hasNextLine() ? scanner.nextLine().trim() : "";
    }

    private int lireEntier(String invite, int valeurParDefaut) {
        String s = lireTexte(invite);
        if (s.isBlank()) {
            return valeurParDefaut;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return valeurParDefaut;
        }
    }

    private double lireDouble(String invite, double valeurParDefaut) {
        String s = lireTexte(invite);
        if (s.isBlank()) {
            return valeurParDefaut;
        }
        try {
            return Double.parseDouble(s.replace(",", "."));
        } catch (NumberFormatException e) {
            return valeurParDefaut;
        }
    }
}
