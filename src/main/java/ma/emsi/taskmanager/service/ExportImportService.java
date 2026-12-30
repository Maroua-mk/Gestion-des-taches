package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TypeTache;
import ma.emsi.taskmanager.util.AppConfig;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Service d'Entrées/Sorties fichiers (Chapitre 3 — Path, Files, CSV, PrintWriter, Sérialisation).
 * Tous les flux utilisent try-with-resources et StandardCharsets.UTF_8.
 */
public class ExportImportService {

    private final JournalService journalService;

    public ExportImportService(JournalService journalService) {
        this.journalService = journalService;
    }

    /**
     * Exporte toutes les tâches au format CSV UTF-8 (compatible Excel / LibreOffice).
     */
    public Path exporterTachesCsv(List<Tache> taches,
                                  Map<Integer, Projet> projetsParId,
                                  Map<Integer, Membre> membresParId) {
        Path cible = AppConfig.getDossierData().resolve("export_taches.csv");
        return exporterTachesCsv(taches, projetsParId, membresParId, cible);
    }

    public Path exporterTachesCsv(List<Tache> taches,
                                  Map<Integer, Projet> projetsParId,
                                  Map<Integer, Membre> membresParId,
                                  Path fichierCible) {
        try {
            if (fichierCible.getParent() != null) {
                Files.createDirectories(fichierCible.getParent());
            }
            try (BufferedWriter bw = Files.newBufferedWriter(fichierCible, StandardCharsets.UTF_8);
                 PrintWriter out = new PrintWriter(bw)) {

                out.println("ID;Type;Titre;Statut;Priorite;Projet;Responsable;DateCreation;DateEcheance;"
                        + "DureeEstimeeH;ChargeEffectiveH;HeuresPasseesH;ScoreUrgence;EnRetard;Tags;DetailsSpecifiques");

                for (Tache t : taches) {
                    Projet p = projetsParId.get(t.getProjetId());
                    Membre m = t.getMembreId() != null ? membresParId.get(t.getMembreId()) : null;

                    out.printf(Locale.ROOT,
                            "%d;%s;%s;%s;%s;%s;%s;%s;%s;%.2f;%.2f;%.2f;%d;%s;%s;%s%n",
                            t.getId() != null ? t.getId() : 0,
                            t.getTypeTache().name(),
                            nettoyerCsv(t.getTitre()),
                            t.getStatut().getLibelle(),
                            t.getPriorite().getLibelle(),
                            nettoyerCsv(p != null ? p.getCode() + " - " + p.getNom() : "Projet #" + t.getProjetId()),
                            nettoyerCsv(m != null ? m.getNom() : "Non assigné"),
                            t.getDateCreation(),
                            t.getDateEcheance(),
                            t.getDureeEstimeeHeures(),
                            t.calculerChargeEffective(),
                            t.getHeuresPassees(),
                            t.calculerScoreUrgence(),
                            t.estEnRetard() ? "OUI" : "NON",
                            nettoyerCsv(t.getTagsCsv()),
                            nettoyerCsv(t.getDetailsSpecifiques())
                    );
                }
            }
            journalService.actionMetier("EXPORT_CSV",
                    taches.size() + " tâche(s) exportée(s) vers " + fichierCible.toAbsolutePath());
            return fichierCible;
        } catch (IOException e) {
            throw new AccesDonneesException("Erreur lors de l'export CSV : " + e.getMessage(), e);
        }
    }

    /**
     * Génère un rapport exécutif formaté en texte (.txt) avec PrintWriter et Locale.ROOT.
     */
    public Path genererRapportSyntheseTxt(List<Projet> projets,
                                          List<Membre> membres,
                                          List<Tache> taches,
                                          StatistiquesService stats) {
        Path cible = AppConfig.getDossierData().resolve("rapport_projet.txt");
        return genererRapportSyntheseTxt(projets, membres, taches, stats, cible);
    }

    public Path genererRapportSyntheseTxt(List<Projet> projets,
                                          List<Membre> membres,
                                          List<Tache> taches,
                                          StatistiquesService stats,
                                          Path fichierCible) {
        try {
            if (fichierCible.getParent() != null) {
                Files.createDirectories(fichierCible.getParent());
            }
            Map<Integer, Projet> mapProjets = stats.indexerProjetsParId(projets);
            Map<Integer, Membre> mapMembres = stats.indexerMembresParId(membres);

            try (BufferedWriter bw = Files.newBufferedWriter(fichierCible, StandardCharsets.UTF_8);
                 PrintWriter out = new PrintWriter(bw)) {

                String horodatage = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                out.println("================================================================================");
                out.println("               RAPPORT EXÉCUTIF — SMARTTASK MANAGER (JAVA AVANCÉ)               ");
                out.println("================================================================================");
                out.println("Généré le : " + horodatage);
                out.printf(Locale.ROOT, "Projets : %d | Membres : %d | Tâches totales : %d%n",
                        projets.size(), membres.size(), taches.size());
                out.printf(Locale.ROOT, "Taux d'achèvement global : %.1f %%%n",
                        stats.calculerTauxCompletionPourcent(taches));
                out.printf(Locale.ROOT, "Charge effective totale  : %.2f h (Heures déjà passées : %.2f h)%n",
                        stats.calculerTotalChargeEffective(taches),
                        stats.calculerTotalHeuresPassees(taches));
                out.printf(Locale.ROOT, "Tâches en retard         : %d | Incidents critiques/bloquants actifs : %d%n",
                        stats.listerTachesEnRetard(taches).size(),
                        stats.compterIncidentsCritiquesOuBloquantsActifs(taches));
                out.println();

                out.println("--- 1. RÉPARTITION PAR STATUT ---");
                Map<StatutTache, Long> parStatut = stats.compterParStatut(taches);
                for (StatutTache s : StatutTache.values()) {
                    out.printf(Locale.ROOT, "  %-15s : %d tâche(s)%n", s.getLibelle(), parStatut.getOrDefault(s, 0L));
                }
                out.println();

                out.println("--- 2. RÉPARTITION PAR PRIORITÉ & TYPE ---");
                Map<Priorite, Long> parPrio = stats.compterParPriorite(taches);
                for (Priorite p : Priorite.values()) {
                    out.printf(Locale.ROOT, "  Priorité %-10s : %d tâche(s)%n", p.getLibelle(), parPrio.getOrDefault(p, 0L));
                }
                Map<TypeTache, Double> parType = stats.chargeEffectiveParType(taches);
                for (TypeTache tp : TypeTache.values()) {
                    out.printf(Locale.ROOT, "  Type %-15s : %.2f h de charge effective%n",
                            tp.getLibelle(), parType.getOrDefault(tp, 0.0));
                }
                out.println();

                out.println("--- 3. CHARGE ACTIVE RESTANTE PAR MEMBRE ---");
                stats.classerMembresParChargeActive(taches, membres)
                        .forEach(paire -> out.printf(Locale.ROOT, "  %-26s : %6.2f h restantes%n",
                                paire.getCle(), paire.getValeur()));
                out.println();

                out.println("--- 4. LISTE DÉTAILLÉE DES TÂCHES (TRIÉES PAR URGENCE) ---");
                out.printf(Locale.ROOT, "%-4s %-5s %-34s %-12s %-10s %-12s %-8s %-7s%n",
                        "ID", "TYPE", "TITRE", "STATUT", "PRIORITÉ", "ÉCHÉANCE", "EFF.(h)", "SCORE");
                out.println("--------------------------------------------------------------------------------");
                taches.stream().sorted().forEach(t -> {
                    Projet p = mapProjets.get(t.getProjetId());
                    Membre m = t.getMembreId() != null ? mapMembres.get(t.getMembreId()) : null;
                    String titreCourt = t.getTitre().length() > 33
                            ? t.getTitre().substring(0, 30) + "..."
                            : t.getTitre();
                    out.printf(Locale.ROOT, "#%-3d %-5s %-34s %-12s %-10s %-12s %6.2fh %5d%n",
                            t.getId() != null ? t.getId() : 0,
                            t.getTypeTache().name(),
                            titreCourt,
                            t.getStatut().getLibelle(),
                            t.getPriorite().getLibelle(),
                            t.getDateEcheance(),
                            t.calculerChargeEffective(),
                            t.calculerScoreUrgence());
                    out.printf(Locale.ROOT, "     Projet: %s | Assigné: %s | %s%n",
                            p != null ? p.getCode() : "-",
                            m != null ? m.getNom() : "Non assigné",
                            t.getDetailsSpecifiques());
                });
                out.println("================================================================================");
            }
            journalService.actionMetier("RAPPORT_TXT",
                    "Rapport synthétique généré dans " + fichierCible.toAbsolutePath());
            return fichierCible;
        } catch (IOException e) {
            throw new AccesDonneesException("Erreur lors de la génération du rapport .txt : " + e.getMessage(), e);
        }
    }

    /**
     * Sauvegarde binaire d'une liste de tâches par sérialisation Java (ObjectOutputStream + tampon).
     */
    public Path sauvegarderSnapshotBinaire(List<Tache> taches) {
        Path cible = AppConfig.getDossierData().resolve("sauvegarde_taches.ser");
        try {
            if (cible.getParent() != null) {
                Files.createDirectories(cible.getParent());
            }
            try (ObjectOutputStream oos = new ObjectOutputStream(
                    new BufferedOutputStream(Files.newOutputStream(cible)))) {
                oos.writeObject(taches);
            }
            journalService.actionMetier("SERIALISATION",
                    taches.size() + " tâche(s) sérialisée(s) dans " + cible.toAbsolutePath());
            return cible;
        } catch (IOException e) {
            throw new AccesDonneesException("Erreur de sérialisation binaire : " + e.getMessage(), e);
        }
    }

    /**
     * Relit le snapshot binaire sérialisé (les champs transient reviennent à null).
     */
    @SuppressWarnings("unchecked")
    public List<Tache> chargerSnapshotBinaire() {
        Path source = AppConfig.getDossierData().resolve("sauvegarde_taches.ser");
        if (!Files.exists(source)) {
            throw new AccesDonneesException("Aucune sauvegarde binaire trouvée dans " + source.toAbsolutePath());
        }
        try (ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(Files.newInputStream(source)))) {
            List<Tache> relues = (List<Tache>) ois.readObject();
            journalService.actionMetier("DESERIALISATION",
                    relues.size() + " tâche(s) relue(s) depuis " + source.toAbsolutePath());
            return relues;
        } catch (IOException | ClassNotFoundException e) {
            throw new AccesDonneesException("Erreur lors de la lecture du fichier .ser : " + e.getMessage(), e);
        }
    }

    private String nettoyerCsv(String texte) {
        if (texte == null) {
            return "";
        }
        return texte.replace(";", ",").replace("\r", " ").replace("\n", " ").trim();
    }
}
