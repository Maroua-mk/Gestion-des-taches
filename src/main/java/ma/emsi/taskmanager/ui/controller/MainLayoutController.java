package ma.emsi.taskmanager.ui.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import ma.emsi.taskmanager.dao.DatabaseConnection;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.util.AppConfig;

import java.io.IOException;
import java.util.List;

/**
 * Contrôleur principal gérant la navigation multi-écrans et la barre d'état globale.
 */
public class MainLayoutController {

    private static MainLayoutController instanceActive;

    @FXML private BorderPane rootPane;
    @FXML private StackPane contentArea;
    @FXML private Button btnDashboard;
    @FXML private Button btnTaches;
    @FXML private Button btnProjets;
    @FXML private Button btnIA;
    @FXML private Button btnSimulation;
    @FXML private Label lblBadgeMysql;
    @FXML private Label lblBadgeIA;
    @FXML private Label lblStatutGlobal;
    @FXML private Label lblCompteurGlobal;

    private final ServiceContext ctx = ServiceContext.getInstance();

    @FXML
    private void initialize() {
        instanceActive = this;
        rafraichirIndicateursGlobaux("Bienvenue dans SmartTask Manager.");
        afficherDashboard();
    }

    public static void notifierAction(String message) {
        if (instanceActive != null) {
            instanceActive.rafraichirIndicateursGlobaux(message);
        }
    }

    public void rafraichirIndicateursGlobaux(String message) {
        if (message != null && !message.isBlank()) {
            lblStatutGlobal.setText(message);
        }
        boolean mysqlOk = DatabaseConnection.testerConnexion();
        lblBadgeMysql.setText(mysqlOk
                ? "● MySQL XAMPP : " + AppConfig.getDbName()
                : "⚠ MySQL Déconnecté");

        boolean iaCloud = ctx.getAssistantIAService().cleGeminiEstConfiguree();
        lblBadgeIA.setText(iaCloud
                ? "✦ Gemini Cloud (" + AppConfig.getGeminiModel() + ")"
                : "✦ Moteur IA Local Actif");

        try {
            int nbProjets = ctx.getProjetService().listerProjets().size();
            int nbMembres = ctx.getProjetService().listerMembres().size();
            int nbTaches = ctx.getTacheService().listerToutesLesTaches().size();
            lblCompteurGlobal.setText(nbProjets + " projet(s) · " + nbMembres + " membre(s) · " + nbTaches + " tâche(s)");
        } catch (Exception ignored) {
        }
    }

    @FXML
    public void afficherDashboard() {
        chargerEcran("/ma/emsi/taskmanager/ui/dashboard-view.fxml", btnDashboard);
    }

    @FXML
    public void afficherTaches() {
        chargerEcran("/ma/emsi/taskmanager/ui/taches-view.fxml", btnTaches);
    }

    @FXML
    public void afficherProjetsMembres() {
        chargerEcran("/ma/emsi/taskmanager/ui/projets-membres-view.fxml", btnProjets);
    }

    @FXML
    public void afficherAssistantIA() {
        chargerEcran("/ma/emsi/taskmanager/ui/ia-assistant-view.fxml", btnIA);
    }

    @FXML
    public void afficherSimulationIO() {
        chargerEcran("/ma/emsi/taskmanager/ui/simulation-io-view.fxml", btnSimulation);
    }

    private void chargerEcran(String cheminFxml, Button boutonActif) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(cheminFxml));
            Node vue = loader.load();
            contentArea.getChildren().setAll(vue);
            mettreEnSurbrillance(boutonActif);
            rafraichirIndicateursGlobaux(null);
        } catch (IOException e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR,
                    "Impossible de charger la vue " + cheminFxml + " : " + e.getMessage()).showAndWait();
        }
    }

    private void mettreEnSurbrillance(Button actif) {
        List<Button> tous = List.of(btnDashboard, btnTaches, btnProjets, btnIA, btnSimulation);
        for (Button b : tous) {
            b.getStyleClass().remove("nav-btn-active");
            if (b == actif && !b.getStyleClass().contains("nav-btn-active")) {
                b.getStyleClass().add("nav-btn-active");
            }
        }
    }
}
