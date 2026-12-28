package ma.emsi.taskmanager.ui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.util.AppConfig;

/**
 * Phase 2 — Point d'entrée de l'interface graphique JavaFX (Chapitre 6 — JavaFX & FXML).
 * Branchée directement sur ServiceContext (logique métier et DAO MySQL existants).
 */
public class TaskManagerFXApp extends Application {

    @Override
    public void start(Stage stage) {
        try {
            ServiceContext ctx = ServiceContext.getInstance();
            ctx.getJournalService().info("Ouverture de l'interface graphique JavaFX.");

            FXMLLoader loader = new FXMLLoader(
                    TaskManagerFXApp.class.getResource("/ma/emsi/taskmanager/ui/main-layout.fxml"));
            Parent racine = loader.load();

            Scene scene = new Scene(racine, 1340, 840);
            String cssUrl = TaskManagerFXApp.class
                    .getResource("/ma/emsi/taskmanager/ui/styles.css")
                    .toExternalForm();
            scene.getStylesheets().add(cssUrl);

            stage.setTitle("SmartTask Manager — Gestion Intelligente de Tâches (JavaFX · MySQL · IA)");
            stage.setMinWidth(1120);
            stage.setMinHeight(720);
            stage.setScene(scene);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            Alert alerte = new Alert(Alert.AlertType.ERROR);
            alerte.setTitle("Erreur de démarrage — SmartTask Manager");
            alerte.setHeaderText("Impossible d'initialiser l'application ou la connexion MySQL XAMPP");
            alerte.setContentText("Détail : " + e.getMessage()
                    + "\n\nAssurez-vous que le service MySQL est démarré dans XAMPP sur "
                    + AppConfig.getDbHost() + ":" + AppConfig.getDbPort() + ".");
            alerte.showAndWait();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
