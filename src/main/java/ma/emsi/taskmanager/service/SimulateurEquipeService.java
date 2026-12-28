package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Simulation multi-threads concurrente (Chapitre 4 — Threads, synchronized, ExecutorService, Callable & Future).
 *
 * Scénario métier :
 * Plusieurs collaborateurs (threads d'un pool fixe) exécutent en parallèle le backlog d'un Sprint.
 * Ils partagent une ressource commune critique (SprintBacklogPartage) contenant :
 *   1. la file d'attente partagée des tâches à traiter (aucune tâche ne doit être prise par deux threads) ;
 *   2. le budget d'heures global du Sprint (aucun dépassement ni perte de mise à jour ne doit se produire).
 * Toutes les sections critiques sur la ressource partagée sont protégées par synchronized.
 */
public class SimulateurEquipeService {

    private final JournalService journalService;

    public SimulateurEquipeService(JournalService journalService) {
        this.journalService = journalService;
    }

    /**
     * Unité de travail réservée de manière atomique par un thread sur le backlog partagé.
     */
    public record ReservationTache(Tache tache, double heuresAllouees, double budgetRestantApresReservation) {
    }

    /**
     * Résultat individuel retourné par chaque Callable<BilanTravailleur> via Future.
     */
    public record BilanTravailleur(
            String nomThread,
            String nomMembre,
            int tachesTraitees,
            double heuresConsommees,
            int ordreArrivee
    ) {
    }

    /**
     * Rapport global consolidé à la fin de la simulation concurrente.
     */
    public record RapportSimulation(
            int nbThreads,
            double budgetInitialHeures,
            double budgetRestantHeures,
            double totalHeuresConsommees,
            int nbTachesTraitees,
            int nbTachesNonFinancees,
            long dureeReelleMs,
            boolean coherenceVerifiee,
            List<BilanTravailleur> bilansParThread,
            List<Integer> idsTachesTraitees,
            List<String> journalEvenements
    ) {
    }

    /**
     * Ressource partagée entre tous les threads du pool.
     * Chaque opération de lecture-vérification-modification est synchronisée pour garantir zéro incohérence.
     */
    public static class SprintBacklogPartage {
        private final Queue<Tache> fileTaches;
        private final double budgetInitial;
        private double budgetRestant;
        private double heuresConsommees;
        private int compteurTachesTraitees;
        private int compteurArrivee;
        private final List<Integer> idsTraites = new ArrayList<>();
        private final List<String> journal = new ArrayList<>();

        public SprintBacklogPartage(List<Tache> tachesActives, double budgetSprintHeures) {
            List<Tache> triees = tachesActives.stream()
                    .filter(t -> t.getStatut() != StatutTache.TERMINEE)
                    .sorted()
                    .collect(Collectors.toList());
            this.fileTaches = new ArrayDeque<>(triees);
            this.budgetInitial = budgetSprintHeures;
            this.budgetRestant = budgetSprintHeures;
        }

        /**
         * Section critique synchronisée : retire la prochaine tâche finançable dans le budget restant
         * et débite atomiquement le budget partagé.
         */
        public synchronized Optional<ReservationTache> reserverProchaineTache(String nomThread, Consumer<String> ecouteur) {
            while (!fileTaches.isEmpty()) {
                Tache candidate = fileTaches.poll();
                double besoin = Math.round(candidate.calculerResteAFaireHeures() * 100.0) / 100.0;

                if (besoin <= budgetRestant + 1e-6) {
                    budgetRestant = Math.max(0.0, Math.round((budgetRestant - besoin) * 100.0) / 100.0);
                    heuresConsommees = Math.round((heuresConsommees + besoin) * 100.0) / 100.0;
                    compteurTachesTraitees++;
                    if (candidate.getId() != null) {
                        idsTraites.add(candidate.getId());
                    }
                    String msg = String.format(Locale.ROOT,
                            "[%s] Prise en charge de #%s « %s » (%.2fh débitées | Budget sprint restant : %.2fh)",
                            nomThread,
                            candidate.getId() != null ? candidate.getId() : "?",
                            candidate.getTitre(),
                            besoin,
                            budgetRestant);
                    journal.add(msg);
                    if (ecouteur != null) {
                        ecouteur.accept(msg);
                    }
                    return Optional.of(new ReservationTache(candidate, besoin, budgetRestant));
                } else {
                    String msg = String.format(Locale.ROOT,
                            "[%s] Tâche #%s « %s » reportée (besoin %.2fh > budget restant %.2fh)",
                            nomThread,
                            candidate.getId() != null ? candidate.getId() : "?",
                            candidate.getTitre(),
                            besoin,
                            budgetRestant);
                    journal.add(msg);
                    if (ecouteur != null) {
                        ecouteur.accept(msg);
                    }
                }
            }
            return Optional.empty();
        }

        public synchronized void enregistrerEvenement(String message, Consumer<String> ecouteur) {
            journal.add(message);
            if (ecouteur != null) {
                ecouteur.accept(message);
            }
        }

        public synchronized int enregistrerArrivee() {
            compteurArrivee++;
            return compteurArrivee;
        }

        public synchronized double getBudgetInitial() {
            return budgetInitial;
        }

        public synchronized double getBudgetRestant() {
            return budgetRestant;
        }

        public synchronized double getHeuresConsommees() {
            return heuresConsommees;
        }

        public synchronized int getCompteurTachesTraitees() {
            return compteurTachesTraitees;
        }

        public synchronized List<Integer> getIdsTraites() {
            return new ArrayList<>(idsTraites);
        }

        public synchronized List<String> getJournal() {
            return Collections.unmodifiableList(new ArrayList<>(journal));
        }
    }

    /**
     * Exécute la simulation parallèle avec un pool fixe de threads, Callable et Future.
     */
    public RapportSimulation executerSimulationSprint(List<Tache> toutesLesTaches,
                                                      List<Membre> membres,
                                                      int nbThreadsDemandes,
                                                      double budgetSprintHeures,
                                                      long delaiParHeureMs,
                                                      Consumer<String> ecouteurTempsReel) {
        List<Tache> tachesEligibles = toutesLesTaches.stream()
                .filter(t -> t.getStatut() != StatutTache.TERMINEE)
                .collect(Collectors.toList());

        int nbThreads = Math.max(2, Math.min(8, nbThreadsDemandes));
        double budget = Math.max(1.0, Math.round(budgetSprintHeures * 100.0) / 100.0);
        SprintBacklogPartage ressourcePartagee = new SprintBacklogPartage(tachesEligibles, budget);

        AtomicInteger indexNom = new AtomicInteger(1);
        ThreadFactory fabriqueThreadsNommes = runnable -> {
            int idx = indexNom.getAndIncrement();
            String nomMembre = (!membres.isEmpty())
                    ? membres.get((idx - 1) % membres.size()).getNom().split(" ")[0]
                    : "Dev";
            Thread t = new Thread(runnable, "Worker-" + idx + "-" + nomMembre);
            t.setDaemon(true);
            return t;
        };

        ExecutorService pool = Executors.newFixedThreadPool(nbThreads, fabriqueThreadsNommes);
        long debutMs = System.currentTimeMillis();

        ressourcePartagee.enregistrerEvenement(String.format(Locale.ROOT,
                "=== Démarrage du Sprint parallèle : %d threads | %d tâches en attente | Budget partagé : %.2fh ===",
                nbThreads, tachesEligibles.size(), budget), ecouteurTempsReel);

        // Préparation et soumission de tous les Callable avant de collecter les Future (Chapitre 4 Partie 2)
        List<Future<BilanTravailleur>> futures = new ArrayList<>();
        for (int i = 0; i < nbThreads; i++) {
            final String nomCollaborateur = (!membres.isEmpty())
                    ? membres.get(i % membres.size()).getNom()
                    : "Collaborateur #" + (i + 1);

            Callable<BilanTravailleur> travailleur = () -> {
                String nomThread = Thread.currentThread().getName();
                int nbTraitees = 0;
                double heuresTravaillees = 0.0;

                while (!Thread.currentThread().isInterrupted()) {
                    Optional<ReservationTache> reservationOpt =
                            ressourcePartagee.reserverProchaineTache(nomThread, ecouteurTempsReel);
                    if (reservationOpt.isEmpty()) {
                        break;
                    }
                    ReservationTache reservation = reservationOpt.get();

                    // Simulation du temps de traitement parallèle hors du verrou synchronized
                    long pause = Math.max(40L, Math.min(450L, Math.round(reservation.heuresAllouees() * delaiParHeureMs)));
                    Thread.sleep(pause);

                    nbTraitees++;
                    heuresTravaillees = Math.round((heuresTravaillees + reservation.heuresAllouees()) * 100.0) / 100.0;

                    ressourcePartagee.enregistrerEvenement(String.format(Locale.ROOT,
                            "[%s] ✓ Terminé #%s « %s » (+%.2fh)",
                            nomThread,
                            reservation.tache().getId() != null ? reservation.tache().getId() : "?",
                            reservation.tache().getTitre(),
                            reservation.heuresAllouees()), ecouteurTempsReel);
                }

                int position = ressourcePartagee.enregistrerArrivee();
                ressourcePartagee.enregistrerEvenement(String.format(Locale.ROOT,
                        "*** %s (%s) a terminé son lot en position %d (%d tâche(s), %.2fh) ***",
                        nomThread, nomCollaborateur, position, nbTraitees, heuresTravaillees), ecouteurTempsReel);

                return new BilanTravailleur(nomThread, nomCollaborateur, nbTraitees, heuresTravaillees, position);
            };

            futures.add(pool.submit(travailleur));
        }

        // Arrêt propre du pool (shutdown + awaitTermination) et récupération des Future
        pool.shutdown();
        List<BilanTravailleur> bilans = new ArrayList<>();
        for (Future<BilanTravailleur> future : futures) {
            try {
                bilans.add(future.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                ressourcePartagee.enregistrerEvenement(
                        "[ERREUR THREAD] " + e.getCause().getMessage(), ecouteurTempsReel);
            }
        }
        try {
            pool.awaitTermination(1, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long dureeMs = System.currentTimeMillis() - debutMs;

        // Vérification mathématique de l'absence totale d'incohérence concurrente
        double sommeHeuresThreads = bilans.stream().mapToDouble(BilanTravailleur::heuresConsommees).sum();
        int sommeTachesThreads = bilans.stream().mapToInt(BilanTravailleur::tachesTraitees).sum();
        boolean budgetCoherent = Math.abs(
                (ressourcePartagee.getBudgetRestant() + sommeHeuresThreads) - ressourcePartagee.getBudgetInitial()
        ) < 0.02;
        boolean compteurCoherent = (sommeTachesThreads == ressourcePartagee.getCompteurTachesTraitees());
        boolean sansDoublon = ressourcePartagee.getIdsTraites().size()
                == ressourcePartagee.getIdsTraites().stream().distinct().count();
        boolean coherence = budgetCoherent && compteurCoherent && sansDoublon;

        int nonFinancees = Math.max(0, tachesEligibles.size() - ressourcePartagee.getCompteurTachesTraitees());

        ressourcePartagee.enregistrerEvenement(String.format(Locale.ROOT,
                "=== Bilan Sprint : %d/%d tâche(s) traitée(s) en %d ms | Consommé : %.2fh | Restant : %.2fh | Cohérence : %s ===",
                ressourcePartagee.getCompteurTachesTraitees(),
                tachesEligibles.size(),
                dureeMs,
                ressourcePartagee.getHeuresConsommees(),
                ressourcePartagee.getBudgetRestant(),
                coherence ? "100% VÉRIFIÉE (ZÉRO CONDITION DE COMPÉTITION)" : "ERREUR"), ecouteurTempsReel);

        journalService.actionMetier("SIMULATION_THREADS", String.format(Locale.ROOT,
                "Pool %d threads : %d tâches traitées, %.2fh/%.2fh consommées en %d ms (cohérence=%s)",
                nbThreads, ressourcePartagee.getCompteurTachesTraitees(),
                ressourcePartagee.getHeuresConsommees(), budget, dureeMs, coherence));

        return new RapportSimulation(
                nbThreads,
                ressourcePartagee.getBudgetInitial(),
                ressourcePartagee.getBudgetRestant(),
                ressourcePartagee.getHeuresConsommees(),
                ressourcePartagee.getCompteurTachesTraitees(),
                nonFinancees,
                dureeMs,
                coherence,
                bilans,
                ressourcePartagee.getIdsTraites(),
                ressourcePartagee.getJournal()
        );
    }
}
