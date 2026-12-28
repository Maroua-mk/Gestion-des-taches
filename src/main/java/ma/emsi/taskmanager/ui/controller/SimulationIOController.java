package ma.emsi.taskmanager.ui.controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import ma.emsi.taskmanager.dao.DatabaseConnection;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.service.SimulateurEquipeService.BilanTravailleur;
import ma.emsi.taskmanager.service.SimulateurEquipeService.RapportSimulation;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Contrôleur de l'écran 5 : Simulation Multi-Threads (ExecutorService, Callable, Future, synchronized)
 * et Entrées / Sorties Fichiers (CSV, TXT, SER, Journal .log).
 */
public class SimulationIOController {

    @FXML private Label lblBadgeCoherence;
    @FXML private Spinner<Integer> spinNbThreads;
    @FXML private TextField txtBudgetSprint;
    @FXML private CheckBox chkPersisterMysql;
    @FXML private Button btnLancerSimulation;
    @FXML private TextArea txtConsoleThreads;
    @FXML private TableView<BilanTravailleur> tableBilansThreads;
    @FXML private TableColumn<BilanTravailleur, String> colOrdre;
    @FXML private TableColumn<BilanTravailleur, String> colThread;
    @FXML private TableColumn<BilanTravailleur, String> colCollaborateur;
    @FXML private TableColumn<BilanTravailleur, Integer> colNbTraitees;
    @FXML private TableColumn<BilanTravailleur, String> colHeuresThread;

    @FXML private Label lblMessageIO;
    @FXML private TextArea txtJournal;

    private final ServiceContext ctx = ServiceContext.getInstance();
    private final ObservableList<BilanTravailleur> bilans = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        spinNbThreads.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 8, 4));

        colOrdre.setCellValueFactory(c -> new SimpleStringProperty("#" + c.getValue().ordreArrivee()));
        colThread.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().nomThread()));
        colCollaborateur.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().nomMembre()));
        colNbTraitees.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().tachesTraitees()));
        colHeuresThread.setCellValueFactory(c -> new SimpleStringProperty(
                String.format(Locale.ROOT, "%.2f h", c.getValue().heuresConsommees())));

        tableBilansThreads.setItems(bilans);
        rafraichirJournal();
    }

    @FXML
    public void lancerSimulation() {
        double budget;
        try {
            budget = Double.parseDouble(txtBudgetSprint.getText().trim().replace(",", "."));
        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Le budget d'heures du Sprint doit être un nombre.").showAndWait();
            return;
        }

        int nbThreads = spinNbThreads.getValue();
        boolean persister = chkPersisterMysql.isSelected();

        btnLancerSimulation.setDisable(true);
        txtConsoleThreads.clear();
        bilans.clear();
        lblBadgeCoherence.setText("Exécution parallèle en cours...");

        Thread orchestrateur = new Thread(() -> {
            List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
            List<Membre> membres = ctx.getProjetService().listerMembres();

            RapportSimulation rapport = ctx.getSimulateurEquipeService().executerSimulationSprint(
                    taches,
                    membres,
                    nbThreads,
                    budget,
                    35L,
                    ligne -> Platform.runLater(() -> txtConsoleThreads.appendText(ligne + "\n"))
            );

            if (persister && !rapport.idsTachesTraitees().isEmpty()) {
                ctx.getTacheService().appliquerClotureSimulation(rapport.idsTachesTraitees());
            }

            Platform.runLater(() -> {
                btnLancerSimulation.setDisable(false);
                bilans.setAll(rapport.bilansParThread());
                lblBadgeCoherence.setText(rapport.coherenceVerifiee()
                        ? "✓ Cohérence 100 % vérifiée (" + rapport.dureeReelleMs() + " ms)"
                        : "⚠ Anomalie détectée");
                rafraichirJournal();
                MainLayoutController.notifierAction("Simulation parallèle terminée : "
                        + rapport.nbTachesTraitees() + " tâche(s) traitée(s) par " + rapport.nbThreads() + " threads.");
            });
        }, "Orchestrateur-Simulation-UI");
        orchestrateur.setDaemon(true);
        orchestrateur.start();
    }

    @FXML
    public void exporterCsv() {
        try {
            List<Projet> projets = ctx.getProjetService().listerProjets();
            List<Membre> membres = ctx.getProjetService().listerMembres();
            List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();

            Path fichier = ctx.getExportImportService().exporterTachesCsv(
                    taches,
                    ctx.getStatistiquesService().indexerProjetsParId(projets),
                    ctx.getStatistiquesService().indexerMembresParId(membres)
            );
            lblMessageIO.setText("✓ Export CSV généré : " + fichier.toAbsolutePath());
            rafraichirJournal();
            MainLayoutController.notifierAction("Export CSV créé dans data/export_taches.csv.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void genererRapportTxt() {
        try {
            Path fichier = ctx.getExportImportService().genererRapportSyntheseTxt(
                    ctx.getProjetService().listerProjets(),
                    ctx.getProjetService().listerMembres(),
                    ctx.getTacheService().listerToutesLesTaches(),
                    ctx.getStatistiquesService()
            );
            lblMessageIO.setText("✓ Rapport exécutif généré : " + fichier.toAbsolutePath());
            rafraichirJournal();
            MainLayoutController.notifierAction("Rapport texte généré dans data/rapport_projet.txt.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void sauvegarderSer() {
        try {
            List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
            taches.forEach(t -> t.setNoteSessionTemporaire("Session volatile non sérialisée"));
            Path fichier = ctx.getExportImportService().sauvegarderSnapshotBinaire(taches);
            lblMessageIO.setText("✓ Snapshot binaire sérialisé (" + taches.size() + " tâches) : " + fichier.toAbsolutePath());
            rafraichirJournal();
            MainLayoutController.notifierAction("Sauvegarde binaire .ser enregistrée.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void chargerSer() {
        try {
            List<Tache> relues = ctx.getExportImportService().chargerSnapshotBinaire();
            String apercuTransient = relues.isEmpty()
                    ? "vide"
                    : "transient=" + relues.get(0).getNoteSessionTemporaire();
            lblMessageIO.setText("✓ Désérialisation réussie : " + relues.size()
                    + " tâche(s) relue(s) depuis data/sauvegarde_taches.ser (" + apercuTransient + ").");
            rafraichirJournal();
            MainLayoutController.notifierAction("Lecture de data/sauvegarde_taches.ser vérifiée.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void reinitialiserBaseDemo() {
        Alert conf = new Alert(Alert.AlertType.CONFIRMATION,
                "Réinitialiser toute la base MySQL gestion_taches avec le jeu de données de sql/schema_mysql.sql ?");
        if (conf.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            DatabaseConnection.reinitialiserDepuisScriptSql();
            ctx.getJournalService().actionMetier("RESET_SQL", "Base MySQL réinitialisée depuis l'interface JavaFX");
            lblMessageIO.setText("✓ Base MySQL réinitialisée avec les 3 projets, 5 membres et 10 tâches de départ.");
            rafraichirJournal();
            MainLayoutController.notifierAction("Base MySQL réinitialisée avec succès.");
        }
    }

    @FXML
    public void rafraichirJournal() {
        List<String> lignes = ctx.getJournalService().lireDernieresLignes(80);
        txtJournal.setText(String.join("\n", lignes));
        txtJournal.positionCaret(txtJournal.getText().length());
    }
}
