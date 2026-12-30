package ma.emsi.taskmanager.console;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import ma.emsi.taskmanager.dao.DatabaseConnection;
import ma.emsi.taskmanager.generic.CollectionUtils;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheStandard;
import ma.emsi.taskmanager.model.TypeTache;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.service.SimulateurEquipeService;
import ma.emsi.taskmanager.ui.controller.MainLayoutController;
import ma.emsi.taskmanager.ui.controller.TachesController;
import ma.emsi.taskmanager.util.JsonMiniParser;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Banc de vérification automatisé de bout en bout (0 dépendance externe hors JDK, JavaFX et JDBC) :
 * valide la base MySQL XAMPP universelle, les DAO PreparedStatement, le polymorphisme
 * (Standard / Incident / Livrable), la généricité, les Streams, les fichiers I/O,
 * le multi-threading, l'Assistant IA multi-domaines et le Tableau Kanban JavaFX.
 */
public class VerificationCompleteApp {

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.out.println("=== DÉMARRAGE DE LA VÉRIFICATION COMPLÈTE SMARTTASK MANAGER (UNIVERSEL) ===");

        // 1. Initialisation propre de MySQL XAMPP depuis sql/schema_mysql.sql
        DatabaseConnection.reinitialiserDepuisScriptSql();
        exiger(DatabaseConnection.testerConnexion(), "Connexion MySQL XAMPP valide");
        System.out.println("[OK] 1. Base MySQL gestion_taches (schéma universel) initialisée et connectée.");

        ServiceContext ctx = ServiceContext.getInstance();
        List<Projet> projets = ctx.getProjetService().listerProjets();
        List<Membre> membres = ctx.getProjetService().listerMembres();
        List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
        exiger(projets.size() == 3, "3 projets multi-domaines attendus");
        exiger(membres.size() == 5, "5 membres multidisciplinaires attendus");
        exiger(taches.size() == 10, "10 tâches polymorphes attendues");

        // 2. Test CRUD JDBC + Clés auto-générées + Sécurité anti-injection SQL
        Tache temp = new TacheStandard(
                null, "Préparer l'accueil des invités d'honneur", "Test PreparedStatement avec apostrophes",
                StatutTache.A_FAIRE, Priorite.HAUTE, LocalDate.now(), LocalDate.now().plusDays(5),
                4.0, 0.0, Set.of("evenementiel", "logistique"), projets.get(0).getId(), membres.get(0).getId(),
                "Événementiel", "Hall Principal", 5
        );
        Tache inseree = ctx.getTacheService().creerOuModifierTache(temp);
        exiger(inseree.getId() != null && inseree.getId() > 10, "ID auto-généré récupéré");
        exiger(ctx.getTacheService().supprimerTache(inseree.getId()), "Suppression JDBC fonctionnelle");
        System.out.println("[OK] 2. Couche DAO JDBC (CRUD, polymorphisme Standard/Incident/Livrable) validée.");

        // 3. Test Généricité & Classes imbriquées
        var maxUrgence = CollectionUtils.trouverMax(taches);
        exiger(maxUrgence.isPresent(), "CollectionUtils.trouverMax fonctionnel");
        double somme = CollectionUtils.sommeNombres(List.of(2, 3.5, 4.5));
        exiger(Math.abs(somme - 10.0) < 1e-6, "CollectionUtils.sommeNombres wildcard fonctionnel");
        List<Tache> copieTriee = new ArrayList<>(taches);
        copieTriee.sort(Tache.Comparateurs.PAR_CHARGE_DECROISSANTE);
        exiger(copieTriee.get(0).calculerChargeEffective() >= copieTriee.get(copieTriee.size() - 1).calculerChargeEffective(),
                "Comparateur classe anonyme fonctionnel");
        System.out.println("[OK] 3. Généricité (bornes & wildcards) et classes imbriquées validées.");

        // 4. Test Moteur API Stream (StatistiquesService)
        var stats = ctx.getStatistiquesService();
        exiger(stats.compterParStatut(taches).values().stream().mapToLong(Long::longValue).sum() == 10,
                "groupingBy statut exact");
        exiger(stats.compterIncidentsCritiquesOuBloquantsActifs(taches) >= 1,
                "Filtrage polymorphe TacheIncident::isInstance exact");
        exiger(!stats.compterTachesStandardParDomaine(taches).isEmpty(),
                "Regroupement par domaine libre fonctionnel");
        exiger(stats.calculerChargeMoyenneParType(taches, TypeTache.STANDARD).isPresent(),
                "OptionalDouble moyenne par type présent");
        System.out.println("[OK] 4. Recherches et statistiques 100 % API Stream (zéro boucle) validées.");

        // 5. Test Entrées / Sorties (.csv, .txt, .ser, .log)
        taches.get(0).setNoteSessionTemporaire("Valeur volatile");
        Path csv = ctx.getExportImportService().exporterTachesCsv(
                taches, stats.indexerProjetsParId(projets), stats.indexerMembresParId(membres));
        Path txt = ctx.getExportImportService().genererRapportSyntheseTxt(projets, membres, taches, stats);
        Path ser = ctx.getExportImportService().sauvegarderSnapshotBinaire(taches);
        List<Tache> relues = ctx.getExportImportService().chargerSnapshotBinaire();
        exiger(Files.exists(csv) && Files.exists(txt) && Files.exists(ser), "Fichiers exportés créés");
        exiger(relues.size() == taches.size() && relues.get(0).getNoteSessionTemporaire() == null,
                "Sérialisation et champ transient validés");
        exiger(!ctx.getJournalService().lireDernieresLignes(10).isEmpty(), "Journal .log alimenté");
        System.out.println("[OK] 5. Entrées/Sorties (CSV, Rapport TXT, Sérialisation SER, Journal LOG) validées.");

        // 6. Test Simulation Multi-Threads concurrente
        SimulateurEquipeService.RapportSimulation sim =
                ctx.getSimulateurEquipeService().executerSimulationSprint(
                        taches, membres, 4, 35.0, 10L, null);
        exiger(sim.coherenceVerifiee(), "Zéro condition de compétition sur le budget partagé");
        exiger(sim.bilansParThread().size() == 4, "4 Future<BilanTravailleur> récupérés");
        System.out.println("[OK] 6. Simulation Multi-Threads (ExecutorService + synchronized) 100 % cohérente.");

        // 7. Test Module Intelligence Artificielle Agnostique & Parseur JSON pur JDK
        String fauxJsonGemini = """
            {"id":"inter_123","status":"completed","steps":[
              {"type":"model_output","content":[{"type":"text","text":"Plan événementiel généré !"}]}
            ]}
            """;
        exiger("Plan événementiel généré !".equals(JsonMiniParser.extraireTexteInteractionGemini(fauxJsonGemini)),
                "Extraction JSON Gemini Interactions valide");
        var decoupageEvent = ctx.getAssistantIAService().decomposerObjectifEnTaches(
                "Organiser un gala de remise des diplômes avec traiteur et sponsors", projets.get(0), membres, taches);
        exiger(decoupageEvent.getContenu().size() == 5, "Découpage IA Événementiel en 5 sous-tâches");

        var recIncident = ctx.getAssistantIAService().recommanderAssignationEtPriorite(
                "Retard bloquant du fournisseur de sonorisation", "Panne urgente avant le jour J", membres, taches);
        exiger(recIncident.getContenu().typeSuggere() == TypeTache.INCIDENT
                && recIncident.getContenu().prioriteSuggeree() == Priorite.CRITIQUE,
                "Classification NLP Incident Critique exacte");

        var recLivrable = ctx.getAssistantIAService().recommanderAssignationEtPriorite(
                "Présentation PDF du mémoire de fin d'études", "Support slides pour la soutenance", membres, taches);
        exiger(recLivrable.getContenu().typeSuggere() == TypeTache.LIVRABLE,
                "Classification NLP Livrable exacte");

        var audit = ctx.getAssistantIAService().analyserPortefeuilleEtRisques(projets, membres, taches, null);
        exiger(!audit.getContenu().isBlank(), "Audit stratégique IA généré");
        System.out.println("[OK] 7. Assistant IA multi-domaines (Événementiel, Études, Incident, Livrable) validé.");

        // 8. Vérification du chargement réel des 6 vues FXML + bascule Vue Liste <-> Tableau Kanban
        verifierVuesFxmlEtKanban();
        System.out.println("[OK] 8. Chargement des 6 vues FXML JavaFX et bascule Vue Liste / Tableau Kanban validés.");

        System.out.println("=== TOUTES LES VÉRIFICATIONS SONT PASSÉES AVEC SUCCÈS (8/8) ===");
    }

    private static void verifierVuesFxmlEtKanban() {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> erreur = new AtomicReference<>();
        Platform.startup(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(
                        VerificationCompleteApp.class.getResource("/ma/emsi/taskmanager/ui/main-layout.fxml"));
                Parent root = loader.load();
                exiger(root != null, "main-layout.fxml chargé");
                MainLayoutController ctrl = loader.getController();
                ctrl.afficherDashboard();
                ctrl.afficherTaches();
                ctrl.afficherProjetsMembres();
                ctrl.afficherAssistantIA();
                ctrl.afficherSimulationIO();

                // Vérifie directement la bascule Vue Liste <-> Tableau Kanban dans TachesController
                FXMLLoader loaderTaches = new FXMLLoader(
                        VerificationCompleteApp.class.getResource("/ma/emsi/taskmanager/ui/taches-view.fxml"));
                loaderTaches.load();
                TachesController tachesCtrl = loaderTaches.getController();
                tachesCtrl.basculerVueKanban();
                tachesCtrl.basculerVueListe();
            } catch (Throwable t) {
                erreur.set(t);
            } finally {
                latch.countDown();
                Platform.runLater(Platform::exit);
            }
        });
        try {
            exiger(latch.await(20, TimeUnit.SECONDS), "Timeout chargement JavaFX");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (erreur.get() != null) {
            throw new IllegalStateException("Erreur de chargement FXML/Kanban : " + erreur.get().getMessage(), erreur.get());
        }
    }

    private static void exiger(boolean condition, String libelle) {
        if (!condition) {
            throw new IllegalStateException("ÉCHEC VÉRIFICATION : " + libelle);
        }
    }
}
