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
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import ma.emsi.taskmanager.model.Commentaire;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.SeveriteBug;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheBug;
import ma.emsi.taskmanager.model.TacheDeveloppement;
import ma.emsi.taskmanager.model.TacheDocumentation;
import ma.emsi.taskmanager.model.TypeTache;
import ma.emsi.taskmanager.service.ServiceContext;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Contrôleur de l'écran 2 : Gestion CRUD polymorphe des Tâches, filtrage Stream, aide IA et commentaires.
 * Règle respectée : on modifie l'ObservableList, zéro SQL dans l'interface.
 */
public class TachesController {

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
    private LocalDate dateCreationEnEdition = LocalDate.now();

    @FXML
    private void initialize() {
        configurerColonnesTableau();
        chargerListesDeroulantes();
        tableTaches.setItems(tachesAffichees);

        tableTaches.getSelectionModel().selectedItemProperty().addListener((obs, ancienne, selection) -> {
            if (selection != null) {
                remplirFormulaireDepuisTache(selection);
                chargerCommentaires(selection.getId());
            }
        });

        txtRecherche.textProperty().addListener((obs, oldV, newV) -> appliquerFiltres());

        nouveauFormulaire();
        rechargerDepuisBase();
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
        TypeTache type = champType.getValue() != null ? champType.getValue() : TypeTache.DEV;
        switch (type) {
            case DEV -> {
                lblSpec1.setText("Langage");
                champSpec1.setPromptText("Java 21");
                lblSpec2.setText("Branche Git");
                champSpec2.setPromptText("feature/module");
                lblSpec3.setText("Complexité (1..13)");
                champSpec3.setPromptText("5");
            }
            case BUG -> {
                lblSpec1.setText("Sévérité");
                champSpec1.setPromptText("MINEURE / MAJEURE / CRITIQUE / BLOQUANTE");
                lblSpec2.setText("Environnement");
                champSpec2.setPromptText("Production XAMPP");
                lblSpec3.setText("Reproductible");
                champSpec3.setPromptText("true ou false");
            }
            case DOC -> {
                lblSpec1.setText("Type de doc");
                champSpec1.setPromptText("UML & Architecture");
                lblSpec2.setText("Pages estimées");
                champSpec2.setPromptText("8");
                lblSpec3.setText("Public cible");
                champSpec3.setPromptText("Enseignant & Équipe");
            }
        }
    }

    @FXML
    public void nouveauFormulaire() {
        idTacheEnEdition = null;
        dateCreationEnEdition = LocalDate.now();
        tableTaches.getSelectionModel().clearSelection();
        lblTitreFormulaire.setText("Nouvelle Tâche");
        champTitre.clear();
        if (!champProjet.getItems().isEmpty()) {
            champProjet.setValue(champProjet.getItems().get(0));
        }
        champMembre.setValue(null);
        champType.setValue(TypeTache.DEV);
        champPriorite.setValue(Priorite.MOYENNE);
        champStatut.setValue(StatutTache.A_FAIRE);
        champEcheance.setValue(LocalDate.now().plusDays(7));
        champDureeEstimee.setText("4.0");
        champHeuresPassees.setText("0.0");
        champTags.clear();
        champSpec1.setText("Java 21");
        champSpec2.setText("feature/tache");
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

        if (t instanceof TacheDeveloppement dev) {
            champSpec1.setText(dev.getLangage());
            champSpec2.setText(dev.getBrancheGit());
            champSpec3.setText(String.valueOf(dev.getPointsComplexite()));
        } else if (t instanceof TacheBug bug) {
            champSpec1.setText(bug.getSeverite().name());
            champSpec2.setText(bug.getEnvironnement());
            champSpec3.setText(String.valueOf(bug.isReproductible()));
        } else if (t instanceof TacheDocumentation doc) {
            champSpec1.setText(doc.getTypeDoc());
            champSpec2.setText(String.valueOf(doc.getNbPagesEstime()));
            champSpec3.setText(doc.getPublicCible());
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

            TypeTache type = champType.getValue() != null ? champType.getValue() : TypeTache.DEV;
            Priorite prio = champPriorite.getValue() != null ? champPriorite.getValue() : Priorite.MOYENNE;
            StatutTache statut = champStatut.getValue() != null ? champStatut.getValue() : StatutTache.A_FAIRE;
            LocalDate echeance = champEcheance.getValue() != null ? champEcheance.getValue() : LocalDate.now().plusDays(7);
            Membre membre = champMembre.getValue();
            Integer membreId = membre != null ? membre.getId() : null;
            Set<String> tags = Tache.parserTags(champTags.getText());
            String desc = champDescription.getText();

            Tache entite = switch (type) {
                case DEV -> {
                    int pts = parserEntierSouple(champSpec3.getText(), 5);
                    yield new TacheDeveloppement(
                            idTacheEnEdition, titre, desc, statut, prio, dateCreationEnEdition, echeance,
                            dureeEstimee, heuresPassees, tags, projet.getId(), membreId,
                            champSpec1.getText(), champSpec2.getText(), pts
                    );
                }
                case BUG -> {
                    SeveriteBug sev = parserSeveriteSouple(champSpec1.getText());
                    boolean repro = !"false".equalsIgnoreCase(champSpec3.getText().trim())
                            && !"non".equalsIgnoreCase(champSpec3.getText().trim());
                    yield new TacheBug(
                            idTacheEnEdition, titre, desc, statut, prio, dateCreationEnEdition, echeance,
                            dureeEstimee, heuresPassees, tags, projet.getId(), membreId,
                            sev, champSpec2.getText(), repro
                    );
                }
                case DOC -> {
                    int pages = parserEntierSouple(champSpec2.getText(), 5);
                    yield new TacheDocumentation(
                            idTacheEnEdition, titre, desc, statut, prio, dateCreationEnEdition, echeance,
                            dureeEstimee, heuresPassees, tags, projet.getId(), membreId,
                            champSpec1.getText(), pages, champSpec3.getText()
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
        lblConseilIA.setText("Analyse IA en cours...");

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
        Tache sel = tableTaches.getSelectionModel().getSelectedItem();
        if (sel == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez d'abord une tâche dans le tableau.").showAndWait();
            return;
        }
        ctx.getTacheService().changerStatut(sel.getId(), StatutTache.TERMINEE);
        rechargerDepuisBase();
        MainLayoutController.notifierAction("Tâche #" + sel.getId() + " marquée comme Terminée.");
    }

    @FXML
    public void supprimerSelection() {
        Tache sel = tableTaches.getSelectionModel().getSelectedItem();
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

    private SeveriteBug parserSeveriteSouple(String txt) {
        if (txt == null || txt.isBlank()) {
            return SeveriteBug.MAJEURE;
        }
        try {
            return SeveriteBug.valueOf(txt.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return SeveriteBug.MAJEURE;
        }
    }
}
