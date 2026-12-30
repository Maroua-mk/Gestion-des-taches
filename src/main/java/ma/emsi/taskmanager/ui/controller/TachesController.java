package ma.emsi.taskmanager.ui.controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import ma.emsi.taskmanager.model.Commentaire;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.SeveriteIncident;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheIncident;
import ma.emsi.taskmanager.model.TacheLivrable;
import ma.emsi.taskmanager.model.TacheStandard;
import ma.emsi.taskmanager.model.TypeTache;
import ma.emsi.taskmanager.service.ServiceContext;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Contrôleur de l'écran 2 : Gestion CRUD polymorphe des Tâches (Standard, Incident, Livrable),
 * bascule dynamique Vue Liste (TableView) <-> Tableau Kanban 3 colonnes (style Jira / Trello),
 * filtrage Stream, aide IA agnostique et commentaires.
 */
public class TachesController {

    // Sélecteur Liste / Kanban
    @FXML private ToggleButton btnVueListe;
    @FXML private ToggleButton btnVueKanban;
    @FXML private HBox paneKanban;
    @FXML private Label lblColAFaire;
    @FXML private Label lblColEnCours;
    @FXML private Label lblColTerminee;
    @FXML private VBox colonneKanbanAFaire;
    @FXML private VBox colonneKanbanEnCours;
    @FXML private VBox colonneKanbanTerminee;

    // Barre de filtres
    @FXML private TextField txtRecherche;
    @FXML private ComboBox<Projet> cmbFiltreProjet;
    @FXML private ComboBox<TypeTache> cmbFiltreType;
    @FXML private ComboBox<StatutTache> cmbFiltreStatut;
    @FXML private ComboBox<Priorite> cmbFiltrePriorite;
    @FXML private CheckBox chkEnRetard;
    @FXML private Label lblResultatsFiltre;

    // Tableau
    @FXML private TableView<Tache> tableTaches;
    @FXML private TableColumn<Tache, Integer> colId;
    @FXML private TableColumn<Tache, String> colType;
    @FXML private TableColumn<Tache, String> colTitre;
    @FXML private TableColumn<Tache, String> colProjet;
    @FXML private TableColumn<Tache, String> colMembre;
    @FXML private TableColumn<Tache, String> colPriorite;
    @FXML private TableColumn<Tache, String> colStatut;
    @FXML private TableColumn<Tache, String> colEcheance;
    @FXML private TableColumn<Tache, String> colCharge;
    @FXML private TableColumn<Tache, Integer> colUrgence;

    // Formulaire
    @FXML private Label lblTitreFormulaire;
    @FXML private Button btnSuggestionIA;
    @FXML private TextField champTitre;
    @FXML private ComboBox<Projet> champProjet;
    @FXML private ComboBox<Membre> champMembre;
    @FXML private ComboBox<TypeTache> champType;
    @FXML private ComboBox<Priorite> champPriorite;
    @FXML private ComboBox<StatutTache> champStatut;
    @FXML private DatePicker champEcheance;
    @FXML private TextField champDureeEstimee;
    @FXML private TextField champHeuresPassees;
    @FXML private TextField champTags;
    @FXML private Label lblSpec1;
    @FXML private TextField champSpec1;
    @FXML private Label lblSpec2;
    @FXML private TextField champSpec2;
    @FXML private Label lblSpec3;
    @FXML private TextField champSpec3;
    @FXML private TextArea champDescription;
    @FXML private Label lblConseilIA;

    // Commentaires
    @FXML private ListView<String> listeCommentaires;
    @FXML private TextField champNouveauCommentaire;

    private final ServiceContext ctx = ServiceContext.getInstance();
    private final ObservableList<Tache> tachesAffichees = FXCollections.observableArrayList();
    private Map<Integer, Projet> indexProjets = new HashMap<>();
    private Map<Integer, Membre> indexMembres = new HashMap<>();
    private Integer idTacheEnEdition = null;
    private Tache tacheSelectionnee = null;
    private LocalDate dateCreationEnEdition = LocalDate.now();

    @FXML
    private void initialize() {
        ToggleGroup groupeVues = new ToggleGroup();
        btnVueListe.setToggleGroup(groupeVues);
        btnVueKanban.setToggleGroup(groupeVues);
        btnVueListe.setSelected(true);

        configurerColonnesTableau();
        chargerListesDeroulantes();
        tableTaches.setItems(tachesAffichees);

        tableTaches.getSelectionModel().selectedItemProperty().addListener((obs, ancienne, selection) -> {
            if (selection != null) {
                selectionnerTachePourEdition(selection);
            }
        });

        txtRecherche.textProperty().addListener((obs, oldV, newV) -> appliquerFiltres());

        nouveauFormulaire();
        rechargerDepuisBase();
    }

    @FXML
    public void basculerVueListe() {
        btnVueListe.setSelected(true);
        tableTaches.setVisible(true);
        tableTaches.setManaged(true);
        paneKanban.setVisible(false);
        paneKanban.setManaged(false);
    }

    @FXML
    public void basculerVueKanban() {
        btnVueKanban.setSelected(true);
        tableTaches.setVisible(false);
        tableTaches.setManaged(false);
        paneKanban.setVisible(true);
        paneKanban.setManaged(true);
        construireTableauKanban(tachesAffichees);
    }

    private void selectionnerTachePourEdition(Tache selection) {
        tacheSelectionnee = selection;
        remplirFormulaireDepuisTache(selection);
        chargerCommentaires(selection.getId());
    }

    private void configurerColonnesTableau() {
        colId.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        colType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTypeTache().name()));
        colTitre.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitre()));
        colProjet.setCellValueFactory(c -> {
            Projet p = indexProjets.get(c.getValue().getProjetId());
            return new SimpleStringProperty(p != null ? p.getCode() : "#" + c.getValue().getProjetId());
        });
        colMembre.setCellValueFactory(c -> {
            Integer mid = c.getValue().getMembreId();
            Membre m = mid != null ? indexMembres.get(mid) : null;
            return new SimpleStringProperty(m != null ? m.getNom() : "Non assigné");
        });
        colPriorite.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPriorite().getLibelle()));
        colStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatut().getLibelle()));
        colEcheance.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDateEcheance() + (c.getValue().estEnRetard() ? " ⚠" : "")));
        colCharge.setCellValueFactory(c -> new SimpleStringProperty(
                String.format(Locale.ROOT, "%.1f h", c.getValue().calculerChargeEffective())));
        colUrgence.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().calculerScoreUrgence()));
    }

    private void chargerListesDeroulantes() {
        List<Projet> projets = ctx.getProjetService().listerProjets();
        List<Membre> membres = ctx.getProjetService().listerMembres();
        indexProjets = ctx.getStatistiquesService().indexerProjetsParId(projets);
        indexMembres = ctx.getStatistiquesService().indexerMembresParId(membres);

        cmbFiltreProjet.getItems().setAll(projets);
        cmbFiltreType.getItems().setAll(TypeTache.values());
        cmbFiltreStatut.getItems().setAll(StatutTache.values());
        cmbFiltrePriorite.getItems().setAll(Priorite.values());

        champProjet.getItems().setAll(projets);
        champMembre.getItems().clear();
        champMembre.getItems().add(null);
        champMembre.getItems().addAll(membres);

        champType.getItems().setAll(TypeTache.values());
        champPriorite.getItems().setAll(Priorite.values());
        champStatut.getItems().setAll(StatutTache.values());
    }

    private void rechargerDepuisBase() {
        chargerListesDeroulantes();
        appliquerFiltres();
    }

    @FXML
    public void appliquerFiltres() {
        List<Tache> toutes = ctx.getTacheService().listerToutesLesTaches();
        Projet filtreProjet = cmbFiltreProjet.getValue();
        List<Tache> filtrees = ctx.getStatistiquesService().rechercherMultiCriteres(
                toutes,
                txtRecherche.getText(),
                filtreProjet != null ? filtreProjet.getId() : null,
                null,
                cmbFiltreStatut.getValue(),
                cmbFiltrePriorite.getValue(),
                cmbFiltreType.getValue(),
                chkEnRetard.isSelected()
        );
        tachesAffichees.setAll(filtrees);
        lblResultatsFiltre.setText("Tâches affichées : " + filtrees.size() + " / " + toutes.size());
        construireTableauKanban(filtrees);
    }

    private void construireTableauKanban(List<Tache> taches) {
        colonneKanbanAFaire.getChildren().clear();
        colonneKanbanEnCours.getChildren().clear();
        colonneKanbanTerminee.getChildren().clear();

        int nbAFaire = 0;
        int nbEnCours = 0;
        int nbTerminee = 0;

        for (Tache t : taches) {
            VBox carte = creerCarteKanban(t);
            StatutTache s = t.getStatut();
            if (s == StatutTache.TERMINEE) {
                colonneKanbanTerminee.getChildren().add(carte);
                nbTerminee++;
            } else if (s == StatutTache.EN_COURS || s == StatutTache.EN_REVUE) {
                colonneKanbanEnCours.getChildren().add(carte);
                nbEnCours++;
            } else {
                colonneKanbanAFaire.getChildren().add(carte);
                nbAFaire++;
            }
        }

        lblColAFaire.setText("📌 À faire (" + nbAFaire + ")");
        lblColEnCours.setText("⚙ En cours (" + nbEnCours + ")");
        lblColTerminee.setText("✅ Terminée (" + nbTerminee + ")");
    }

    private VBox creerCarteKanban(Tache t) {
        VBox carte = new VBox(6.0);
        carte.getStyleClass().add("kanban-card");
        carte.setStyle("-fx-border-color: " + couleurAccentPriorite(t.getPriorite())
                + " #e2e8f0 #e2e8f0 #e2e8f0; -fx-border-width: 3 1 1 1;");

        // Ligne 1 : Badges Type + Priorité + Retard / Statut spécial
        FlowPane badges = new FlowPane(6.0, 4.0);
        Label badgeType = new Label(t.getTypeTache().name());
        badgeType.getStyleClass().add(switch (t.getTypeTache()) {
            case STANDARD -> "badge-standard";
            case INCIDENT -> "badge-incident";
            case LIVRABLE -> "badge-livrable";
        });

        Label badgePrio = new Label(t.getPriorite().getLibelle());
        badgePrio.getStyleClass().add(switch (t.getPriorite()) {
            case CRITIQUE -> "badge-prio-critique";
            case HAUTE -> "badge-prio-haute";
            case MOYENNE -> "badge-prio-moyenne";
            case BASSE -> "badge-prio-basse";
        });
        badges.getChildren().addAll(badgeType, badgePrio);

        if (t.estEnRetard()) {
            Label badgeRetard = new Label("⚠ Retard");
            badgeRetard.getStyleClass().add("badge-incident");
            badges.getChildren().add(badgeRetard);
        } else if (t.getStatut() == StatutTache.BLOQUEE) {
            Label badgeBloque = new Label("⛔ Bloquée");
            badgeBloque.getStyleClass().add("badge-incident");
            badges.getChildren().add(badgeBloque);
        } else if (t.getStatut() == StatutTache.EN_REVUE) {
            Label badgeRevue = new Label("👁 En revue");
            badgeRevue.getStyleClass().add("badge-livrable");
            badges.getChildren().add(badgeRevue);
        }

        // Ligne 2 : Titre + détail spécifique
        Label lblTitre = new Label("#" + t.getId() + " " + t.getTitre());
        lblTitre.getStyleClass().add("kanban-card-title");
        lblTitre.setWrapText(true);

        Label lblDetail = new Label(t.getDetailsSpecifiques());
        lblDetail.getStyleClass().add("kanban-card-meta");
        lblDetail.setWrapText(true);

        // Ligne 3 : Responsable, Projet et Échéance
        Projet proj = indexProjets.get(t.getProjetId());
        Membre mem = t.getMembreId() != null ? indexMembres.get(t.getMembreId()) : null;
        Label lblMeta = new Label("📁 " + (proj != null ? proj.getCode() : "#" + t.getProjetId())
                + "  ·  👤 " + (mem != null ? mem.getNom() : "Non assigné")
                + "  ·  📅 " + t.getDateEcheance());
        lblMeta.getStyleClass().add("kanban-card-meta");
        lblMeta.setWrapText(true);

        // Ligne 4 : Boutons de déplacement rapide entre colonnes (mise à jour directe MySQL)
        HBox actions = new HBox(6.0);
        actions.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        if (t.getStatut() == StatutTache.TERMINEE) {
            Button btnRouvrir = creerBoutonKanban("↺ En cours", () -> deplacerCarteKanban(t, StatutTache.EN_COURS));
            Button btnAFaire = creerBoutonKanban("◀ À faire", () -> deplacerCarteKanban(t, StatutTache.A_FAIRE));
            actions.getChildren().addAll(btnAFaire, spacer, btnRouvrir);
        } else if (t.getStatut() == StatutTache.EN_COURS || t.getStatut() == StatutTache.EN_REVUE) {
            Button btnGauche = creerBoutonKanban("◀ À faire", () -> deplacerCarteKanban(t, StatutTache.A_FAIRE));
            Button btnTerminer = creerBoutonKanban("Terminer ✓", () -> deplacerCarteKanban(t, StatutTache.TERMINEE));
            actions.getChildren().addAll(btnGauche, spacer, btnTerminer);
        } else {
            Button btnDemarrer = creerBoutonKanban("En cours ▶", () -> deplacerCarteKanban(t, StatutTache.EN_COURS));
            Button btnTerminer = creerBoutonKanban("Terminer ✓", () -> deplacerCarteKanban(t, StatutTache.TERMINEE));
            actions.getChildren().addAll(btnDemarrer, spacer, btnTerminer);
        }

        carte.getChildren().addAll(badges, lblTitre, lblDetail, lblMeta, actions);
        carte.setOnMouseClicked(event -> selectionnerTachePourEdition(t));
        return carte;
    }

    private Button creerBoutonKanban(String texte, Runnable action) {
        Button btn = new Button(texte);
        btn.getStyleClass().add("btn-kanban-move");
        btn.setOnAction(e -> {
            e.consume();
            action.run();
        });
        return btn;
    }

    private void deplacerCarteKanban(Tache tache, StatutTache nouveauStatut) {
        ctx.getTacheService().changerStatut(tache.getId(), nouveauStatut);
        rechargerDepuisBase();
        MainLayoutController.notifierAction("Kanban : tâche #" + tache.getId()
                + " déplacée vers « " + nouveauStatut.getLibelle() + " » (MySQL mis à jour).");
    }

    private String couleurAccentPriorite(Priorite p) {
        return switch (p) {
            case CRITIQUE -> "#dc2626";
            case HAUTE -> "#ea580c";
            case MOYENNE -> "#2563eb";
            case BASSE -> "#10b981";
        };
    }

    @FXML
    public void reinitialiserFiltres() {
        txtRecherche.clear();
        cmbFiltreProjet.setValue(null);
        cmbFiltreType.setValue(null);
        cmbFiltreStatut.setValue(null);
        cmbFiltrePriorite.setValue(null);
        chkEnRetard.setSelected(false);
        appliquerFiltres();
    }

    @FXML
    public void actualiserChampsSpecifiques() {
        TypeTache type = champType.getValue() != null ? champType.getValue() : TypeTache.STANDARD;
        switch (type) {
            case STANDARD -> {
                lblSpec1.setText("Domaine");
                champSpec1.setPromptText("IT, Marketing, Études, Événementiel, RH...");
                lblSpec2.setText("Contexte / Lieu");
                champSpec2.setPromptText("Hybride, Campus, En ligne...");
                lblSpec3.setText("Effort (1..13)");
                champSpec3.setPromptText("5");
            }
            case INCIDENT -> {
                lblSpec1.setText("Sévérité");
                champSpec1.setPromptText("MINEURE / MAJEURE / CRITIQUE / BLOQUANTE");
                lblSpec2.setText("Cause probable");
                champSpec2.setPromptText("Retard prestataire, panne, budget...");
                lblSpec3.setText("Bloquant ?");
                champSpec3.setPromptText("true ou false");
            }
            case LIVRABLE -> {
                lblSpec1.setText("Type livrable");
                champSpec1.setPromptText("Rapport PDF, Présentation, Réunion...");
                lblSpec2.setText("Lien / Ressource");
                champSpec2.setPromptText("https://drive... ou docs/fichier.pdf");
                lblSpec3.setText("Validation ?");
                champSpec3.setPromptText("true ou false");
            }
        }
    }

    @FXML
    public void nouveauFormulaire() {
        idTacheEnEdition = null;
        tacheSelectionnee = null;
        dateCreationEnEdition = LocalDate.now();
        tableTaches.getSelectionModel().clearSelection();
        lblTitreFormulaire.setText("Nouvelle Tâche");
        champTitre.clear();
        if (!champProjet.getItems().isEmpty()) {
            champProjet.setValue(champProjet.getItems().get(0));
        }
        champMembre.setValue(null);
        champType.setValue(TypeTache.STANDARD);
        champPriorite.setValue(Priorite.MOYENNE);
        champStatut.setValue(StatutTache.A_FAIRE);
        champEcheance.setValue(LocalDate.now().plusDays(7));
        champDureeEstimee.setText("4.0");
        champHeuresPassees.setText("0.0");
        champTags.clear();
        champSpec1.setText("Organisation");
        champSpec2.setText("Hybride");
        champSpec3.setText("5");
        champDescription.clear();
        lblConseilIA.setText("");
        listeCommentaires.getItems().clear();
        actualiserChampsSpecifiques();
    }

    private void remplirFormulaireDepuisTache(Tache t) {
        idTacheEnEdition = t.getId();
        dateCreationEnEdition = t.getDateCreation();
        lblTitreFormulaire.setText("Édition Tâche #" + t.getId());
        champTitre.setText(t.getTitre());
        champProjet.setValue(indexProjets.get(t.getProjetId()));
        champMembre.setValue(t.getMembreId() != null ? indexMembres.get(t.getMembreId()) : null);
        champType.setValue(t.getTypeTache());
        actualiserChampsSpecifiques();
        champPriorite.setValue(t.getPriorite());
        champStatut.setValue(t.getStatut());
        champEcheance.setValue(t.getDateEcheance());
        champDureeEstimee.setText(String.valueOf(t.getDureeEstimeeHeures()));
        champHeuresPassees.setText(String.valueOf(t.getHeuresPassees()));
        champTags.setText(t.getTagsCsv());
        champDescription.setText(t.getDescription());

        if (t instanceof TacheStandard std) {
            champSpec1.setText(std.getDomaine());
            champSpec2.setText(std.getContexteLieu());
            champSpec3.setText(String.valueOf(std.getPointsEffort()));
        } else if (t instanceof TacheIncident inc) {
            champSpec1.setText(inc.getSeverite().name());
            champSpec2.setText(inc.getCauseProbable());
            champSpec3.setText(String.valueOf(inc.isImpactBloquant()));
        } else if (t instanceof TacheLivrable liv) {
            champSpec1.setText(liv.getTypeLivrable());
            champSpec2.setText(liv.getLienRessource());
            champSpec3.setText(String.valueOf(liv.isValidationRequise()));
        }
    }

    @FXML
    public void enregistrerTache() {
        try {
            String titre = champTitre.getText() != null ? champTitre.getText().trim() : "";
            if (titre.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Le titre de la tâche est obligatoire.").showAndWait();
                return;
            }
            Projet projet = champProjet.getValue();
            if (projet == null) {
                new Alert(Alert.AlertType.WARNING, "Sélectionnez un projet.").showAndWait();
                return;
            }

            double dureeEstimee;
            double heuresPassees;
            try {
                dureeEstimee = Double.parseDouble(champDureeEstimee.getText().trim().replace(",", "."));
                heuresPassees = champHeuresPassees.getText().isBlank()
                        ? 0.0
                        : Double.parseDouble(champHeuresPassees.getText().trim().replace(",", "."));
            } catch (NumberFormatException e) {
                new Alert(Alert.AlertType.ERROR,
                        "La durée estimée et les heures passées doivent être des nombres valides.").showAndWait();
                return;
            }

            TypeTache type = champType.getValue() != null ? champType.getValue() : TypeTache.STANDARD;
            Priorite prio = champPriorite.getValue() != null ? champPriorite.getValue() : Priorite.MOYENNE;
            StatutTache statut = champStatut.getValue() != null ? champStatut.getValue() : StatutTache.A_FAIRE;
            LocalDate echeance = champEcheance.getValue() != null ? champEcheance.getValue() : LocalDate.now().plusDays(7);
            Membre membre = champMembre.getValue();
            Integer membreId = membre != null ? membre.getId() : null;
            Set<String> tags = Tache.parserTags(champTags.getText());
            String desc = champDescription.getText();

            Tache entite = switch (type) {
                case STANDARD -> {
                    int effort = parserEntierSouple(champSpec3.getText(), 5);
                    yield new TacheStandard(
                            idTacheEnEdition, titre, desc, statut, prio, dateCreationEnEdition, echeance,
                            dureeEstimee, heuresPassees, tags, projet.getId(), membreId,
                            champSpec1.getText(), champSpec2.getText(), effort
                    );
                }
                case INCIDENT -> {
                    SeveriteIncident sev = parserSeveriteSouple(champSpec1.getText());
                    boolean bloquant = "true".equalsIgnoreCase(champSpec3.getText().trim())
                            || "oui".equalsIgnoreCase(champSpec3.getText().trim());
                    yield new TacheIncident(
                            idTacheEnEdition, titre, desc, statut, prio, dateCreationEnEdition, echeance,
                            dureeEstimee, heuresPassees, tags, projet.getId(), membreId,
                            sev, champSpec2.getText(), bloquant
                    );
                }
                case LIVRABLE -> {
                    boolean validation = !"false".equalsIgnoreCase(champSpec3.getText().trim())
                            && !"non".equalsIgnoreCase(champSpec3.getText().trim());
                    yield new TacheLivrable(
                            idTacheEnEdition, titre, desc, statut, prio, dateCreationEnEdition, echeance,
                            dureeEstimee, heuresPassees, tags, projet.getId(), membreId,
                            champSpec1.getText(), champSpec2.getText(), validation
                    );
                }
            };

            Tache sauvegardee = ctx.getTacheService().creerOuModifierTache(entite);
            rechargerDepuisBase();
            nouveauFormulaire();
            MainLayoutController.notifierAction("Tâche #" + sauvegardee.getId()
                    + " « " + sauvegardee.getTitre() + " » enregistrée dans MySQL.");
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void suggereParIA() {
        String titre = champTitre.getText();
        String desc = champDescription.getText();
        if ((titre == null || titre.isBlank()) && (desc == null || desc.isBlank())) {
            new Alert(Alert.AlertType.WARNING,
                    "Saisissez d'abord un titre ou une description pour que l'Assistant IA l'analyse.").showAndWait();
            return;
        }

        btnSuggestionIA.setDisable(true);
        lblConseilIA.setText("Analyse IA multi-domaines en cours...");

        Thread t = new Thread(() -> {
            var resultat = ctx.getAssistantIAService().recommanderAssignationEtPriorite(
                    titre, desc,
                    ctx.getProjetService().listerMembres(),
                    ctx.getTacheService().listerToutesLesTaches()
            );
            Platform.runLater(() -> {
                btnSuggestionIA.setDisable(false);
                var rec = resultat.getContenu();
                champType.setValue(rec.typeSuggere());
                actualiserChampsSpecifiques();
                champPriorite.setValue(rec.prioriteSuggeree());
                champDureeEstimee.setText(String.valueOf(rec.dureeSuggereeHeures()));
                champTags.setText(String.join(",", rec.tagsSuggeres()));

                switch (rec.typeSuggere()) {
                    case STANDARD -> champSpec1.setText(rec.domaineOuDetailSuggere());
                    case INCIDENT -> {
                        champSpec1.setText(rec.prioriteSuggeree() == Priorite.CRITIQUE ? "BLOQUANTE" : "MAJEURE");
                        champSpec2.setText(rec.domaineOuDetailSuggere());
                        champSpec3.setText(String.valueOf(rec.prioriteSuggeree() == Priorite.CRITIQUE));
                    }
                    case LIVRABLE -> {
                        champSpec1.setText(rec.domaineOuDetailSuggere());
                        champSpec2.setText("Dossier partagé");
                        champSpec3.setText("true");
                    }
                }

                if (rec.meilleurMembre() != null) {
                    champMembre.setValue(indexMembres.get(rec.meilleurMembre().getId()));
                }
                lblConseilIA.setText("✦ [" + resultat.getMoteurUtilise() + "]\n" + rec.explicationDetaillee());
                MainLayoutController.notifierAction("Pré-remplissage intelligent appliqué par l'IA.");
            });
        }, "Thread-Suggestion-IA");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    public void marquerSelectionTerminee() {
        Tache sel = obtenirSelectionCourante();
        if (sel == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez d'abord une tâche (dans la liste ou le Kanban).").showAndWait();
            return;
        }
        ctx.getTacheService().changerStatut(sel.getId(), StatutTache.TERMINEE);
        rechargerDepuisBase();
        MainLayoutController.notifierAction("Tâche #" + sel.getId() + " marquée comme Terminée.");
    }

    @FXML
    public void supprimerSelection() {
        Tache sel = obtenirSelectionCourante();
        if (sel == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez d'abord une tâche à supprimer.").showAndWait();
            return;
        }
        Alert conf = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer définitivement la tâche #" + sel.getId() + " « " + sel.getTitre() + " » ?");
        if (conf.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            ctx.getTacheService().supprimerTache(sel.getId());
            nouveauFormulaire();
            rechargerDepuisBase();
            MainLayoutController.notifierAction("Tâche #" + sel.getId() + " supprimée de MySQL.");
        }
    }

    private Tache obtenirSelectionCourante() {
        Tache depuisTable = tableTaches.getSelectionModel().getSelectedItem();
        return depuisTable != null ? depuisTable : tacheSelectionnee;
    }

    private void chargerCommentaires(Integer tacheId) {
        listeCommentaires.getItems().clear();
        if (tacheId == null) {
            return;
        }
        List<Commentaire> commentaires = ctx.getTacheService().listerCommentaires(tacheId);
        commentaires.forEach(c -> listeCommentaires.getItems().add(c.toString()));
    }

    @FXML
    public void ajouterCommentaire() {
        if (idTacheEnEdition == null) {
            new Alert(Alert.AlertType.WARNING,
                    "Sélectionnez d'abord une tâche existante pour lui ajouter un commentaire.").showAndWait();
            return;
        }
        String contenu = champNouveauCommentaire.getText();
        if (contenu == null || contenu.isBlank()) {
            return;
        }
        ctx.getTacheService().ajouterCommentaire(idTacheEnEdition, "Chef de Projet", contenu, false);
        champNouveauCommentaire.clear();
        chargerCommentaires(idTacheEnEdition);
        MainLayoutController.notifierAction("Commentaire ajouté sur la tâche #" + idTacheEnEdition + ".");
    }

    private int parserEntierSouple(String txt, int defaut) {
        if (txt == null || txt.isBlank()) {
            return defaut;
        }
        try {
            return Integer.parseInt(txt.trim());
        } catch (NumberFormatException e) {
            return defaut;
        }
    }

    private SeveriteIncident parserSeveriteSouple(String txt) {
        if (txt == null || txt.isBlank()) {
            return SeveriteIncident.MAJEURE;
        }
        try {
            return SeveriteIncident.valueOf(txt.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return SeveriteIncident.MAJEURE;
        }
    }
}
