package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.generic.PaireStatistique;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.SeveriteIncident;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheIncident;
import ma.emsi.taskmanager.model.TacheStandard;
import ma.emsi.taskmanager.model.TypeTache;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Moteur de recherches multicritères et de statistiques (Chapitre 1 — Lambdas & API Stream).
 * CONSIGNE STRICTE RESPECTÉE : 100 % API Stream, AUCUNE boucle (ni for, ni while) dans cette classe.
 */
public class StatistiquesService {

    // =========================================================================
    // 1. Prédicats composables et Recherches en Streams
    // =========================================================================

    public Predicate<Tache> critereMotCle(String motCle) {
        if (motCle == null || motCle.isBlank()) {
            return t -> true;
        }
        String aiguille = motCle.trim().toLowerCase();
        return t -> t.getTitre().toLowerCase().contains(aiguille)
                || t.getDescription().toLowerCase().contains(aiguille)
                || t.getDetailsSpecifiques().toLowerCase().contains(aiguille)
                || t.getTags().stream().anyMatch(tag -> tag.contains(aiguille));
    }

    public Predicate<Tache> critereProjet(Integer projetId) {
        return projetId == null ? t -> true : t -> projetId.equals(t.getProjetId());
    }

    public Predicate<Tache> critereMembre(Integer membreId) {
        return membreId == null ? t -> true : t -> membreId.equals(t.getMembreId());
    }

    public Predicate<Tache> critereStatut(StatutTache statut) {
        return statut == null ? t -> true : t -> t.getStatut() == statut;
    }

    public Predicate<Tache> criterePriorite(Priorite priorite) {
        return priorite == null ? t -> true : t -> t.getPriorite() == priorite;
    }

    public Predicate<Tache> critereType(TypeTache type) {
        return type == null ? t -> true : t -> t.getTypeTache() == type;
    }

    public List<Tache> rechercherMultiCriteres(List<Tache> taches,
                                               String motCle,
                                               Integer projetId,
                                               Integer membreId,
                                               StatutTache statut,
                                               Priorite priorite,
                                               TypeTache type,
                                               boolean uniquementEnRetard) {
        Predicate<Tache> filtreCombine = critereMotCle(motCle)
                .and(critereProjet(projetId))
                .and(critereMembre(membreId))
                .and(critereStatut(statut))
                .and(criterePriorite(priorite))
                .and(critereType(type));

        if (uniquementEnRetard) {
            filtreCombine = filtreCombine.and(Tache::estEnRetard);
        }

        return taches.stream()
                .filter(filtreCombine)
                .sorted()
                .collect(Collectors.toList());
    }

    public List<Tache> rechercherParTag(List<Tache> taches, String tag) {
        if (tag == null || tag.isBlank()) {
            return List.of();
        }
        String cible = tag.trim().toLowerCase();
        return taches.stream()
                .filter(t -> t.getTags().contains(cible))
                .sorted(Tache.Comparateurs.PAR_ECHEANCE)
                .collect(Collectors.toList());
    }

    public List<Tache> listerTachesEnRetard(List<Tache> taches) {
        return taches.stream()
                .filter(Tache::estEnRetard)
                .sorted()
                .collect(Collectors.toList());
    }

    public List<Tache> obtenirTopNTachesUrgentes(List<Tache> taches, int n) {
        Predicate<Tache> terminee = t -> t.getStatut() == StatutTache.TERMINEE;
        return taches.stream()
                .filter(terminee.negate())
                .sorted()
                .limit(Math.max(1, n))
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 2. Agrégations, Regroupements et Statistiques en Streams
    // =========================================================================

    public Map<StatutTache, Long> compterParStatut(List<Tache> taches) {
        return taches.stream()
                .collect(Collectors.groupingBy(
                        Tache::getStatut,
                        () -> new EnumMap<>(StatutTache.class),
                        Collectors.counting()
                ));
    }

    public Map<Priorite, Long> compterParPriorite(List<Tache> taches) {
        return taches.stream()
                .collect(Collectors.groupingBy(
                        Tache::getPriorite,
                        () -> new EnumMap<>(Priorite.class),
                        Collectors.counting()
                ));
    }

    public Map<TypeTache, List<Tache>> regrouperParType(List<Tache> taches) {
        return taches.stream()
                .collect(Collectors.groupingBy(
                        Tache::getTypeTache,
                        () -> new EnumMap<>(TypeTache.class),
                        Collectors.toList()
                ));
    }

    public Map<TypeTache, Double> chargeEffectiveParType(List<Tache> taches) {
        return taches.stream()
                .collect(Collectors.groupingBy(
                        Tache::getTypeTache,
                        () -> new EnumMap<>(TypeTache.class),
                        Collectors.summingDouble(Tache::calculerChargeEffective)
                ));
    }

    public Map<String, Long> compterTachesStandardParDomaine(List<Tache> taches) {
        return taches.stream()
                .filter(TacheStandard.class::isInstance)
                .map(TacheStandard.class::cast)
                .collect(Collectors.groupingBy(
                        TacheStandard::getDomaine,
                        LinkedHashMap::new,
                        Collectors.counting()
                ));
    }

    public Map<String, Double> chargeEffectiveParProjet(List<Tache> taches, List<Projet> projets) {
        Map<Integer, String> nomsProjets = projets.stream()
                .collect(Collectors.toMap(
                        Projet::getId,
                        p -> p.getCode() + " — " + p.getNom(),
                        (a, b) -> a
                ));
        return taches.stream()
                .collect(Collectors.groupingBy(
                        t -> nomsProjets.getOrDefault(t.getProjetId(), "Projet #" + t.getProjetId()),
                        LinkedHashMap::new,
                        Collectors.summingDouble(Tache::calculerChargeEffective)
                ));
    }

    public Map<String, Double> chargeActiveParMembre(List<Tache> taches, List<Membre> membres) {
        Map<Integer, String> nomsMembres = indexerNomsMembres(membres);
        return taches.stream()
                .filter(t -> t.getStatut() != StatutTache.TERMINEE)
                .collect(Collectors.groupingBy(
                        t -> t.getMembreId() == null
                                ? "Non assignée"
                                : nomsMembres.getOrDefault(t.getMembreId(), "Membre #" + t.getMembreId()),
                        LinkedHashMap::new,
                        Collectors.summingDouble(Tache::calculerResteAFaireHeures)
                ));
    }

    public List<PaireStatistique<String, Double>> classerMembresParChargeActive(List<Tache> taches, List<Membre> membres) {
        return chargeActiveParMembre(taches, membres).entrySet().stream()
                .map(e -> new PaireStatistique<>(e.getKey(), e.getValue()))
                .sorted(Comparator.reverseOrder())
                .collect(Collectors.toList());
    }

    public double calculerTauxCompletionPourcent(List<Tache> taches) {
        if (taches.isEmpty()) {
            return 0.0;
        }
        long terminees = taches.stream()
                .filter(t -> t.getStatut() == StatutTache.TERMINEE)
                .count();
        return (terminees * 100.0) / taches.size();
    }

    public double calculerTotalChargeEffective(List<Tache> taches) {
        return taches.stream()
                .mapToDouble(Tache::calculerChargeEffective)
                .sum();
    }

    public double calculerTotalHeuresPassees(List<Tache> taches) {
        return taches.stream()
                .mapToDouble(Tache::getHeuresPassees)
                .sum();
    }

    public OptionalDouble calculerChargeMoyenneParType(List<Tache> taches, TypeTache type) {
        return taches.stream()
                .filter(t -> t.getTypeTache() == type)
                .mapToDouble(Tache::calculerChargeEffective)
                .average();
    }

    public Map<Boolean, List<Tache>> partitionnerEnRetard(List<Tache> taches) {
        return taches.stream()
                .collect(Collectors.partitioningBy(Tache::estEnRetard));
    }

    /**
     * Filtrage polymorphe par type (instanceof / références de méthodes, Chapitre 1 Question B6).
     */
    public long compterIncidentsCritiquesOuBloquantsActifs(List<Tache> taches) {
        return taches.stream()
                .filter(TacheIncident.class::isInstance)
                .map(TacheIncident.class::cast)
                .filter(inc -> inc.getStatut() != StatutTache.TERMINEE)
                .filter(inc -> inc.getSeverite() == SeveriteIncident.CRITIQUE
                        || inc.getSeverite() == SeveriteIncident.BLOQUANTE)
                .count();
    }

    public Map<TypeTache, Optional<Tache>> tachePlusLourdeParType(List<Tache> taches) {
        return taches.stream()
                .collect(Collectors.groupingBy(
                        Tache::getTypeTache,
                        () -> new EnumMap<>(TypeTache.class),
                        Collectors.maxBy(Comparator.comparingDouble(Tache::calculerChargeEffective))
                ));
    }

    public Set<String> extraireTousLesTagsUniques(List<Tache> taches) {
        return taches.stream()
                .flatMap(t -> t.getTags().stream())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    public String genererBanniereAlertesRetard(List<Tache> taches) {
        return taches.stream()
                .filter(Tache::estEnRetard)
                .sorted()
                .map(t -> t.getTitre() + " (échéance " + t.getDateEcheance() + ")")
                .collect(Collectors.joining(" | "));
    }

    public Map<Integer, Membre> indexerMembresParId(List<Membre> membres) {
        return membres.stream()
                .filter(m -> m.getId() != null)
                .collect(Collectors.toMap(Membre::getId, Function.identity(), (a, b) -> a));
    }

    public Map<Integer, Projet> indexerProjetsParId(List<Projet> projets) {
        return projets.stream()
                .filter(p -> p.getId() != null)
                .collect(Collectors.toMap(Projet::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Integer, String> indexerNomsMembres(List<Membre> membres) {
        return membres.stream()
                .filter(m -> m.getId() != null)
                .collect(Collectors.toMap(Membre::getId, Membre::getNom, (a, b) -> a));
    }
}
