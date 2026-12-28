package ma.emsi.taskmanager.ui.controller;

import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.StatutProjet;
import ma.emsi.taskmanager.service.ServiceContext;

import java.time.LocalDate;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Contrôleur de l'écran 3 : Gestion des Projets (Projet.Builder & Projet.Jalon) et de l'Équipe (Membre & Set).
 */
public class ProjetsMembresController {

    // Projets
    @FXML private TableView<Projet> tableProjets;
    @FXML private TableColumn<Projet, Integer> colProjetId;
    @FXML private TableColumn<Projet, String> colProjetCode;
    @FXML private TableColumn<Projet, String> colProjetNom;
    @FXML private TableColumn<Projet, String> colProjetStatut;
    @FXML private TableColumn<Projet, String> colProjetBudget;
    @FXML private TableColumn<Projet, String> colProjetEcheance;
    @FXML private Label lblJalonsProjet;
    @FXML private TextField txtCodeProjet;
    @FXML private TextField txtNomProjet;
    @FXML private TextField txtBudgetProjet;
    @FXML private ComboBox<StatutProjet> cmbStatutProjet;
    @FXML private DatePicker dpEcheanceProjet;
    @FXML private TextField txtJalonInitial;
    @FXML private TextArea txtDescProjet;

    // Membres
    @FXML private TableView<Membre> tableMembres;
    @FXML private TableColumn<Membre, Integer> colMembreId;
    @FXML private TableColumn<Membre, String> colMembreNom;
    @FXML private TableColumn<Membre, String> colMembreRole;
    @FXML private TableColumn<Membre, String> colMembreCap;
    @FXML private TableColumn<Membre, String> colMembreComp;
    @FXML private TextField txtNomMembre;
    @FXML private TextField txtEmailMembre;
    @FXML private TextField txtRoleMembre;
    @FXML private TextField txtCapaciteMembre;
    @FXML private TextField txtCompetencesMembre;

    private final ServiceContext ctx = ServiceContext.getInstance();
    private final ObservableList<Projet> projetsData = FXCollections.observableArrayList();
    private final ObservableList<Membre> membresData = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        colProjetId.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        colProjetCode.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCode()));
        colProjetNom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNom()));
        colProjetStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatut().getLibelle()));
        colProjetBudget.setCellValueFactory(c -> new SimpleStringProperty(
                String.format(Locale.ROOT, "%.1f h", c.getValue().getBudgetHeures())));
        colProjetEcheance.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().getDateEcheance())));

        colMembreId.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        colMembreNom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNom()));
        colMembreRole.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRole()));
        colMembreCap.setCellValueFactory(c -> new SimpleStringProperty(
                String.format(Locale.ROOT, "%.0f h", c.getValue().getCapaciteHebdoHeures())));
        colMembreComp.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCompetencesCsv()));

        tableProjets.setItems(projetsData);
        tableMembres.setItems(membresData);

        tableProjets.getSelectionModel().selectedItemProperty().addListener((obs, oldV, sel) -> {
            if (sel != null) {
                if (sel.getJalons().isEmpty()) {
                    lblJalonsProjet.setText("Jalons de " + sel.getCode() + " : aucun jalon défini.");
                } else {
                    String resume = sel.getJalons().stream()
                            .map(Projet.Jalon::toString)
                            .collect(Collectors.joining("  |  "));
                    lblJalonsProjet.setText("Jalons de " + sel.getCode() + " : " + resume);
                }
            }
        });

        cmbStatutProjet.getItems().setAll(StatutProjet.values());
        cmbStatutProjet.setValue(StatutProjet.ACTIF);
        dpEcheanceProjet.setValue(LocalDate.now().plusMonths(2));
        txtBudgetProjet.setText("90.0");
        txtCapaciteMembre.setText("35.0");

        rechargerTout();
    }

    private void rechargerTout() {
        projetsData.setAll(ctx.getProjetService().listerProjets());
        membresData.setAll(ctx.getProjetService().listerMembres());
    }

    @FXML
    public void creerProjet() {
        try {
            double budget;
            try {
                budget = Double.parseDouble(txtBudgetProjet.getText().trim().replace(",", "."));
            } catch (NumberFormatException e) {
                new Alert(Alert.AlertType.ERROR, "Le budget du projet doit être un nombre.").showAndWait();
                return;
            }

            LocalDate echeance = dpEcheanceProjet.getValue() != null
                    ? dpEcheanceProjet.getValue()
                    : LocalDate.now().plusMonths(2);

            Projet.Builder builder = new Projet.Builder(txtCodeProjet.getText(), txtNomProjet.getText())
                    .description(txtDescProjet.getText())
                    .dates(LocalDate.now(), echeance)
                    .budgetHeures(budget)
                    .statut(cmbStatutProjet.getValue());

            if (txtJalonInitial.getText() != null && !txtJalonInitial.getText().isBlank()) {
                builder.ajouterJalon(txtJalonInitial.getText(), LocalDate.now().plusDays(15), false);
            }

            Projet cree = ctx.getProjetService().creerOuModifierProjet(builder.build());
            txtCodeProjet.clear();
            txtNomProjet.clear();
            txtJalonInitial.clear();
            txtDescProjet.clear();
            rechargerTout();
            MainLayoutController.notifierAction("Projet " + cree.getCode() + " créé via Projet.Builder.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void supprimerProjetSelectionne() {
        Projet sel = tableProjets.getSelectionModel().getSelectedItem();
        if (sel == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez d'abord un projet.").showAndWait();
            return;
        }
        Alert conf = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer le projet " + sel.getCode() + " et toutes ses tâches associées ?");
        if (conf.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            ctx.getProjetService().supprimerProjet(sel.getId());
            rechargerTout();
            MainLayoutController.notifierAction("Projet " + sel.getCode() + " supprimé.");
        }
    }

    @FXML
    public void ajouterMembre() {
        try {
            double cap;
            try {
                cap = Double.parseDouble(txtCapaciteMembre.getText().trim().replace(",", "."));
            } catch (NumberFormatException e) {
                new Alert(Alert.AlertType.ERROR, "La capacité hebdomadaire doit être un nombre.").showAndWait();
                return;
            }
            Membre m = new Membre(
                    null,
                    txtNomMembre.getText(),
                    txtEmailMembre.getText(),
                    txtRoleMembre.getText(),
                    cap,
                    Membre.parserCompetences(txtCompetencesMembre.getText())
            );
            Membre cree = ctx.getProjetService().creerOuModifierMembre(m);
            txtNomMembre.clear();
            txtEmailMembre.clear();
            txtRoleMembre.clear();
            txtCompetencesMembre.clear();
            rechargerTout();
            MainLayoutController.notifierAction("Membre " + cree.getNom() + " ajouté à l'équipe.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void supprimerMembreSelectionne() {
        Membre sel = tableMembres.getSelectionModel().getSelectedItem();
        if (sel == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez d'abord un membre.").showAndWait();
            return;
        }
        Alert conf = new Alert(Alert.AlertType.CONFIRMATION,
                "Retirer " + sel.getNom() + " de l'équipe (ses tâches passeront en Non assigné) ?");
        if (conf.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            ctx.getProjetService().supprimerMembre(sel.getId());
            rechargerTout();
            MainLayoutController.notifierAction("Membre " + sel.getNom() + " supprimé.");
        }
    }
}
