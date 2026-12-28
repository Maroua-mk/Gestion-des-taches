package ma.emsi.taskmanager.ui.controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.service.AssistantIAService;
import ma.emsi.taskmanager.service.AssistantIAService.PropositionTacheIA;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.util.AppConfig;

import java.util.List;
import java.util.Locale;

/**
 * Contrôleur de l'écran 4 : Assistant d'Intelligence Artificielle (Gemini Cloud + Moteur Heuristique Local).
 * Exécute tous les appels IA dans des threads d'arrière-plan pour préserver la fluidité de JavaFX.
 */
public class AssistantIAController {

    @FXML private ProgressIndicator spinnerIA;
    @FXML private Label lblMoteurActif;
    @FXML private PasswordField txtApiKey;
    @FXML private Label lblEtatCle;

    // Découpage en sous-tâches
    @FXML private ComboBox<Projet> cmbProjetCible;
    @FXML private TextField txtObjectifDecoupage;
    @FXML private Button btnGenererTaches;
    @FXML private TableView<PropositionTacheIA> tablePropositions;
    @FXML private TableColumn<PropositionTacheIA, String> colPropType;
    @FXML private TableColumn<PropositionTacheIA, String> colPropTitre;
    @FXML private TableColumn<PropositionTacheIA, String> colPropPrio;
    @FXML private TableColumn<PropositionTacheIA, String> colPropDuree;
    @FXML private TableColumn<PropositionTacheIA, String> colPropMembre;
    @FXML private Label lblResumeDecoupage;
    @FXML private Button btnPersisterPropositions;

    // Audit stratégique
    @FXML private TextField txtQuestionIA;
    @FXML private Button btnAnalyserBacklog;
    @FXML private TextArea txtReponseAudit;

    private final ServiceContext ctx = ServiceContext.getInstance();
    private final ObservableList<PropositionTacheIA> propositions = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        colPropType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().type().name()));
        colPropTitre.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().titre()));
        colPropPrio.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().priorite().getLibelle()));
        colPropDuree.setCellValueFactory(c -> new SimpleStringProperty(
                String.format(Locale.ROOT, "%.1f h", c.getValue().dureeEstimeeHeures())));
        colPropMembre.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().membreRecommandeNom()));

        tablePropositions.setItems(propositions);

        List<Projet> projets = ctx.getProjetService().listerProjets();
        cmbProjetCible.getItems().setAll(projets);
        if (!projets.isEmpty()) {
            cmbProjetCible.setValue(projets.get(0));
        }

        txtApiKey.setText(AppConfig.getGeminiApiKey());
        actualiserBandeauMoteur();
        lancerAuditIA();
    }

    private void actualiserBandeauMoteur() {
        boolean cloud = ctx.getAssistantIAService().cleGeminiEstConfiguree();
        if (cloud) {
            lblMoteurActif.setText("✦ Gemini Cloud (" + AppConfig.getGeminiModel() + ")");
            lblEtatCle.setText("Clé configurée — repli automatique local en cas de coupure réseau.");
        } else {
            lblMoteurActif.setText("✦ Moteur IA Heuristique Local (Hors-ligne)");
            lblEtatCle.setText("Mode autonome actif (aucune clé requise).");
        }
    }

    @FXML
    public void enregistrerCleApi() {
        AppConfig.setGeminiApiKey(txtApiKey.getText());
        actualiserBandeauMoteur();
        MainLayoutController.notifierAction("Configuration de l'Assistant IA mise à jour.");
    }

    @FXML
    public void effacerCleApi() {
        txtApiKey.clear();
        AppConfig.setGeminiApiKey("");
        actualiserBandeauMoteur();
        MainLayoutController.notifierAction("Bascule sur le moteur IA heuristique local.");
    }

    @FXML
    public void genererSousTaches() {
        String objectif = txtObjectifDecoupage.getText();
        if (objectif == null || objectif.isBlank()) {
            new Alert(Alert.AlertType.WARNING,
                    "Décrivez d'abord l'objectif ou la fonctionnalité à découper.").showAndWait();
            return;
        }
        Projet cible = cmbProjetCible.getValue();
        if (cible == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez un projet cible.").showAndWait();
            return;
        }

        spinnerIA.setVisible(true);
        btnGenererTaches.setDisable(true);
        btnPersisterPropositions.setDisable(true);
        lblResumeDecoupage.setText("Génération et assignation des sous-tâches par l'IA...");

        Thread worker = new Thread(() -> {
            var resultat = ctx.getAssistantIAService().decomposerObjectifEnTaches(
                    objectif,
                    cible,
                    ctx.getProjetService().listerMembres(),
                    ctx.getTacheService().listerToutesLesTaches()
            );
            Platform.runLater(() -> {
                spinnerIA.setVisible(false);
                btnGenererTaches.setDisable(false);
                propositions.setAll(resultat.getContenu());
                btnPersisterPropositions.setDisable(propositions.isEmpty());
                lblResumeDecoupage.setText(propositions.size() + " sous-tâches générées via "
                        + resultat.getMoteurUtilise() + " (" + resultat.getDureeMs() + " ms).");
                MainLayoutController.notifierAction("Découpage IA terminé : " + propositions.size() + " propositions.");
            });
        }, "Thread-Decoupage-IA");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    public void creerTachesDansMysql() {
        Projet cible = cmbProjetCible.getValue();
        if (cible == null || propositions.isEmpty()) {
            return;
        }
        int compteur = 0;
        for (AssistantIAService.PropositionTacheIA prop : propositions) {
            ctx.getTacheService().creerOuModifierTache(prop.convertirEnEntite(cible.getId()));
            compteur++;
        }
        propositions.clear();
        btnPersisterPropositions.setDisable(true);
        txtObjectifDecoupage.clear();
        lblResumeDecoupage.setText("✓ " + compteur + " nouvelles tâches créées et enregistrées dans MySQL !");
        MainLayoutController.notifierAction(compteur + " tâches générées par l'IA ajoutées au projet " + cible.getCode() + ".");
        lancerAuditIA();
    }

    @FXML
    public void lancerAuditIA() {
        String question = txtQuestionIA.getText();
        spinnerIA.setVisible(true);
        btnAnalyserBacklog.setDisable(true);
        txtReponseAudit.setText("Analyse des indicateurs temps réel de la base MySQL en cours...");

        Thread worker = new Thread(() -> {
            var resultat = ctx.getAssistantIAService().analyserPortefeuilleEtRisques(
                    ctx.getProjetService().listerProjets(),
                    ctx.getProjetService().listerMembres(),
                    ctx.getTacheService().listerToutesLesTaches(),
                    question
            );
            Platform.runLater(() -> {
                spinnerIA.setVisible(false);
                btnAnalyserBacklog.setDisable(false);
                txtReponseAudit.setText("[" + resultat.getMoteurUtilise() + " · "
                        + resultat.getDureeMs() + " ms]\n\n" + resultat.getContenu());
                MainLayoutController.notifierAction("Audit stratégique IA mis à jour.");
            });
        }, "Thread-Audit-IA");
        worker.setDaemon(true);
        worker.start();
    }
}
