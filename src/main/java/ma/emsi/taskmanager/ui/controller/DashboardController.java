package ma.emsi.taskmanager.ui.controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.service.ServiceContext;
import ma.emsi.taskmanager.service.StatistiquesService;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Contrôleur de l'écran 1 : Tableau de bord analytique (alimenté exclusivement par StatistiquesService en Streams).
 */
public class DashboardController {

    @FXML private Label lblBanniereRetard;
    @FXML private Label lblKpiTotalTaches;
    @FXML private Label lblKpiDetailProjets;
    @FXML private Label lblKpiCompletion;
    @FXML private ProgressBar barCompletion;
    @FXML private Label lblKpiCharge;
    @FXML private Label lblKpiHeuresPassees;
    @FXML private Label lblKpiAlertes;
    @FXML private Label lblKpiIncidentsDetail;
    @FXML private PieChart chartStatuts;
    @FXML private BarChart<String, Number> chartChargeMembres;
    @FXML private ListView<String> listeTopUrgences;

    private final ServiceContext ctx = ServiceContext.getInstance();

    @FXML
    private void initialize() {
        actualiserDonnees();
    }

    @FXML
    public void actualiserDonnees() {
        List<Projet> projets = ctx.getProjetService().listerProjets();
        List<Membre> membres = ctx.getProjetService().listerMembres();
        List<Tache> taches = ctx.getTacheService().listerToutesLesTaches();
        StatistiquesService stats = ctx.getStatistiquesService();

        // KPIs
        double taux = stats.calculerTauxCompletionPourcent(taches);
        double chargeTotale = stats.calculerTotalChargeEffective(taches);
        double heuresPassees = stats.calculerTotalHeuresPassees(taches);
        List<Tache> retards = stats.listerTachesEnRetard(taches);
        long incidentsCritiques = stats.compterIncidentsCritiquesOuBloquantsActifs(taches);

        lblKpiTotalTaches.setText(String.valueOf(taches.size()));
        lblKpiDetailProjets.setText("Sur " + projets.size() + " projet(s) et " + membres.size() + " membre(s)");
        lblKpiCompletion.setText(String.format(Locale.ROOT, "%.1f %%", taux));
        barCompletion.setProgress(Math.max(0.0, Math.min(1.0, taux / 100.0)));
        lblKpiCharge.setText(String.format(Locale.ROOT, "%.1f h", chargeTotale));
        lblKpiHeuresPassees.setText(String.format(Locale.ROOT, "%.1f h déjà réalisées", heuresPassees));
        lblKpiAlertes.setText(String.valueOf(retards.size()));
        lblKpiIncidentsDetail.setText(incidentsCritiques + " incident(s) bloquant(s)/critique(s) actif(s)");

        if (retards.isEmpty()) {
            lblBanniereRetard.setText("✓ Aucune tâche en retard aujourd'hui — le planning du Sprint est maîtrisé.");
            lblBanniereRetard.setStyle("-fx-background-color: #ecfdf5; -fx-border-color: #a7f3d0; -fx-text-fill: #065f46;");
        } else {
            lblBanniereRetard.setText("⚠ ALERTE ÉCHÉANCE DÉPASSÉE (" + retards.size() + ") : "
                    + stats.genererBanniereAlertesRetard(taches));
            lblBanniereRetard.setStyle("");
        }

        // PieChart par Statut
        Map<StatutTache, Long> parStatut = stats.compterParStatut(taches);
        ObservableList<PieChart.Data> donneesPie = FXCollections.observableArrayList();
        parStatut.forEach((statut, nb) -> {
            if (nb > 0) {
                donneesPie.add(new PieChart.Data(statut.getLibelle() + " (" + nb + ")", nb));
            }
        });
        chartStatuts.setData(donneesPie);

        // BarChart de la charge active par membre
        chartChargeMembres.getData().clear();
        XYChart.Series<String, Number> serieCharge = new XYChart.Series<>();
        stats.classerMembresParChargeActive(taches, membres).forEach(paire -> {
            String nomCourt = paire.getCle().split(" ")[0];
            serieCharge.getData().add(new XYChart.Data<>(nomCourt, paire.getValeur()));
        });
        chartChargeMembres.getData().add(serieCharge);

        // Top 6 urgences
        ObservableList<String> lignesUrgences = FXCollections.observableArrayList();
        stats.obtenirTopNTachesUrgentes(taches, 6).forEach(t ->
                lignesUrgences.add(String.format(Locale.ROOT,
                        "[Score %d | %s] #%d %s (%s — Éch. %s)",
                        t.calculerScoreUrgence(),
                        t.getTypeTache().name(),
                        t.getId(),
                        t.getTitre(),
                        t.getPriorite().getLibelle(),
                        t.getDateEcheance())));
        listeTopUrgences.setItems(lignesUrgences);

        MainLayoutController.notifierAction("Tableau de bord analytique actualisé.");
    }
}
