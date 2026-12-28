package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.generic.ResultatIA;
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
import ma.emsi.taskmanager.util.AppConfig;
import ma.emsi.taskmanager.util.JsonMiniParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service d'Intelligence Artificielle hybride 100 % JDK standard (java.net.http.HttpClient) :
 *  1. Mode Cloud : interroge l'API Google Gemini Interactions (modèle gemini-helium) lorsqu'une clé API est présente.
 *  2. Mode Local Autonome : bascule automatiquement sur un moteur heuristique NLP & scoring multicritère
 *     afin de garantir un fonctionnement immédiat même hors-ligne lors d'une soutenance.
 */
public class AssistantIAService {

    private static final String ENDPOINT_GEMINI_INTERACTIONS =
            "https://generativelanguage.googleapis.com/v1beta/interactions";

    private final HttpClient httpClient;
    private final StatistiquesService statistiquesService;
    private final JournalService journalService;

    public AssistantIAService(StatistiquesService statistiquesService, JournalService journalService) {
        this.statistiquesService = statistiquesService;
        this.journalService = journalService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /**
     * Proposition structurée d'une tâche générée par l'IA, prête à être convertie en entité polymorphe MySQL.
     */
    public record PropositionTacheIA(
            TypeTache type,
            String titre,
            String description,
            Priorite priorite,
            double dureeEstimeeHeures,
            int echeanceDansJours,
            Set<String> tags,
            Integer membreRecommandeId,
            String membreRecommandeNom,
            String justification
    ) {
        public Tache convertirEnEntite(int projetId) {
            LocalDate aujourdhui = LocalDate.now();
            LocalDate echeance = aujourdhui.plusDays(Math.max(1, echeanceDansJours));
            return switch (type) {
                case DEV -> new TacheDeveloppement(
                        null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, dureeEstimeeHeures, 0.0, tags,
                        projetId, membreRecommandeId,
                        "Java 21", "feature/ia-" + Math.abs(titre.hashCode() % 1000),
                        dureeEstimeeHeures >= 10 ? 8 : 5
                );
                case BUG -> new TacheBug(
                        null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, dureeEstimeeHeures, 0.0, tags,
                        projetId, membreRecommandeId,
                        priorite == Priorite.CRITIQUE ? SeveriteBug.BLOQUANTE : SeveriteBug.MAJEURE,
                        "Tests & Validation QA", true
                );
                case DOC -> new TacheDocumentation(
                        null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, dureeEstimeeHeures, 0.0, tags,
                        projetId, membreRecommandeId,
                        "Spécification & Guide", Math.max(3, (int) Math.round(dureeEstimeeHeures * 1.5)),
                        "Équipe & Utilisateurs"
                );
            };
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "[%s | %s | %.1fh | J+%d] %s -> Assigné suggéré : %s",
                    type.name(), priorite.getLibelle(), dureeEstimeeHeures, echeanceDansJours,
                    titre, membreRecommandeNom != null ? membreRecommandeNom : "À définir");
        }
    }

    /**
     * Recommandation complète d'assignation, de typage et de priorité pour une tâche en cours de saisie.
     */
    public record RecommandationTacheIA(
            TypeTache typeSuggere,
            Priorite prioriteSuggeree,
            double dureeSuggereeHeures,
            Set<String> tagsSuggeres,
            Membre meilleurMembre,
            double scoreAdequation,
            String explicationDetaillee
    ) {
    }

    public boolean cleGeminiEstConfiguree() {
        String cle = AppConfig.getGeminiApiKey();
        return cle != null && !cle.isBlank();
    }

    // =========================================================================
    // 1. Découpage intelligent d'un objectif métier en sous-tâches typées
    // =========================================================================

    public ResultatIA<List<PropositionTacheIA>> decomposerObjectifEnTaches(
            String objectifMetier,
            Projet projetCible,
            List<Membre> membres,
            List<Tache> tachesExistantes) {

        long debut = System.currentTimeMillis();
        String sujet = (objectifMetier == null || objectifMetier.isBlank())
                ? "Module fonctionnel complet"
                : objectifMetier.trim();

        if (cleGeminiEstConfiguree()) {
            String systemPrompt = """
                Tu es un architecte logiciel agile expert. Découpe l'objectif fourni en exactement 5 tâches concrètes.
                Réponds UNIQUEMENT avec 5 lignes au format strict suivant (séparateur pipe |, aucun markdown) :
                TYPE|TITRE|DESCRIPTION|PRIORITE|HEURES|JOURS|TAGS
                Où :
                - TYPE vaut DEV, BUG ou DOC (inclus au moins un DEV, un BUG/QA et un DOC)
                - PRIORITE vaut BASSE, MOYENNE, HAUTE ou CRITIQUE
                - HEURES est un nombre décimal (ex: 6.5)
                - JOURS est un entier positif d'échéance (ex: 7)
                - TAGS est une liste de mots-clés séparés par virgule (ex: java,api,securite)
                """;
            String userPrompt = "Projet : " + (projetCible != null ? projetCible.getNom() : "Projet")
                    + "\nObjectif à découper : " + sujet;

            Optional<String> reponseCloud = appelerGeminiInteractions(systemPrompt, userPrompt);
            if (reponseCloud.isPresent()) {
                List<PropositionTacheIA> parsees = parserLignesPropositions(
                        reponseCloud.get(), membres, tachesExistantes);
                if (!parsees.isEmpty()) {
                    long duree = System.currentTimeMillis() - debut;
                    String moteur = "Google Gemini Cloud (" + AppConfig.getGeminiModel() + ")";
                    journalService.actionMetier("IA_DECOUPAGE_CLOUD",
                            parsees.size() + " sous-tâches générées via " + moteur + " pour « " + sujet + " »");
                    return new ResultatIA<>(parsees, moteur, duree, true);
                }
            }
        }

        List<PropositionTacheIA> locales = genererDecoupageHeuristique(sujet, membres, tachesExistantes);
        long duree = System.currentTimeMillis() - debut;
        String moteur = "Moteur IA Heuristique Local (NLP & Équilibrage de charge)";
        journalService.actionMetier("IA_DECOUPAGE_LOCAL",
                locales.size() + " sous-tâches générées localement pour « " + sujet + " »");
        return new ResultatIA<>(locales, moteur, duree, false);
    }

    // =========================================================================
    // 2. Recommandation intelligente d'assignation, type, priorité et durée
    // =========================================================================

    public ResultatIA<RecommandationTacheIA> recommanderAssignationEtPriorite(
            String titre,
            String description,
            List<Membre> membres,
            List<Tache> tachesExistantes) {

        long debut = System.currentTimeMillis();
        String texteComplet = ((titre != null ? titre : "") + " " + (description != null ? description : "")).trim();
        String minuscule = texteComplet.toLowerCase();

        TypeTache typeDetecte = detecterTypeNLP(minuscule);
        Priorite prioriteDetectee = detecterPrioriteNLP(minuscule, typeDetecte);
        Set<String> tagsDetectes = extraireMotsClesTechniques(minuscule, typeDetecte);
        double dureeSuggeree = estimerDureeHeuristique(minuscule, typeDetecte, prioriteDetectee);

        Map<String, Double> chargeParMembre = statistiquesService.chargeActiveParMembre(tachesExistantes, membres);

        Membre meilleur = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for (Membre m : membres) {
            double scoreCompetences = calculerScoreCompetences(m, tagsDetectes, typeDetecte, minuscule);
            double chargeActuelle = chargeParMembre.getOrDefault(m.getNom(), 0.0);
            double tauxOccupation = chargeActuelle / Math.max(10.0, m.getCapaciteHebdoHeures());
            // Formule multicritère IA : adéquation technique - pénalité de surcharge
            double scoreFinal = (scoreCompetences * 25.0) + 55.0 - (tauxOccupation * 30.0);
            if (scoreFinal > meilleurScore) {
                meilleurScore = scoreFinal;
                meilleur = m;
            }
        }

        double scoreNormalise = Math.max(40.0, Math.min(99.0, meilleurScore));
        double chargeRetenue = meilleur != null ? chargeParMembre.getOrDefault(meilleur.getNom(), 0.0) : 0.0;

        String explicationLocale = String.format(Locale.ROOT,
                "Analyse sémantique : catégorie détectée = %s, priorité recommandée = %s, estimation = %.1fh.%n"
                        + "Collaborateur optimal : %s (Score d'adéquation : %.0f/100, charge active actuelle : %.1fh / %.0fh hebdo, compétences : %s).",
                typeDetecte.getLibelle(),
                prioriteDetectee.getLibelle(),
                dureeSuggeree,
                meilleur != null ? meilleur.getNom() + " [" + meilleur.getRole() + "]" : "Aucun membre disponible",
                scoreNormalise,
                chargeRetenue,
                meilleur != null ? meilleur.getCapaciteHebdoHeures() : 35.0,
                meilleur != null ? meilleur.getCompetencesCsv() : "-"
        );

        boolean cloud = false;
        String moteur = "Moteur IA Heuristique Local (Scoring Multicritère)";
        if (cleGeminiEstConfiguree() && !texteComplet.isBlank()) {
            String prompt = "En 3 phrases courtes en français, justifie pourquoi la tâche « " + texteComplet
                    + " » (classée " + typeDetecte.getLibelle() + ", priorité " + prioriteDetectee.getLibelle()
                    + ") est idéalement confiée à " + (meilleur != null ? meilleur.getNom() : "un développeur")
                    + " (rôle: " + (meilleur != null ? meilleur.getRole() : "-")
                    + ", compétences: " + (meilleur != null ? meilleur.getCompetencesCsv() : "-")
                    + ", charge active: " + String.format(Locale.ROOT, "%.1fh", chargeRetenue) + ") et donne un conseil technique.";
            Optional<String> conseilGemini = appelerGeminiInteractions(
                    "Tu es un coach technique agile concis et précis. Réponds en français sans markdown lourd.",
                    prompt);
            if (conseilGemini.isPresent() && !conseilGemini.get().isBlank()) {
                explicationLocale = explicationLocale + "\n\nConseil Gemini IA : " + conseilGemini.get();
                cloud = true;
                moteur = "Google Gemini Cloud (" + AppConfig.getGeminiModel() + ") + Scoring Charge";
            }
        }

        long dureeMs = System.currentTimeMillis() - debut;
        journalService.actionMetier("IA_RECOMMANDATION",
                "Tâche « " + (titre != null ? titre : "Sans titre") + " » -> "
                        + (meilleur != null ? meilleur.getNom() : "N/A") + " (" + moteur + ")");

        return new ResultatIA<>(
                new RecommandationTacheIA(
                        typeDetecte, prioriteDetectee, dureeSuggeree, tagsDetectes,
                        meilleur, scoreNormalise, explicationLocale),
                moteur,
                dureeMs,
                cloud
        );
    }

    // =========================================================================
    // 3. Audit de portefeuille, diagnostic de risques & Assistant Conversationnel
    // =========================================================================

    public ResultatIA<String> analyserPortefeuilleEtRisques(List<Projet> projets,
                                                            List<Membre> membres,
                                                            List<Tache> taches,
                                                            String questionUtilisateur) {
        long debut = System.currentTimeMillis();
        String contexteChiffre = construireContextePortefeuille(projets, membres, taches);

        if (cleGeminiEstConfiguree()) {
            String systemInstruction = """
                Tu es l'Assistant IA intégré à SmartTask Manager (application Java Avancé de gestion de projets et tâches).
                Appuie-toi strictement sur les indicateurs réels de la base MySQL fournis ci-dessous pour donner :
                1) Un diagnostic clair des risques (retards, bugs bloquants, surcharge d'équipe) ;
                2) 3 actions prioritaires concrètes en nommant les tâches et les membres concernés ;
                3) Une réponse directe à la question de l'utilisateur s'il en a posé une.
                Sois structuré, professionnel et concis en français.
                """;
            String input = "DONNÉES TEMPS RÉEL DE LA BASE MYSQL :\n" + contexteChiffre
                    + "\n\nDEMANDE DE L'UTILISATEUR : "
                    + ((questionUtilisateur == null || questionUtilisateur.isBlank())
                    ? "Effectue un audit complet des risques du sprint et propose un plan d'action optimal."
                    : questionUtilisateur.trim());

            Optional<String> reponseCloud = appelerGeminiInteractions(systemInstruction, input);
            if (reponseCloud.isPresent() && !reponseCloud.get().isBlank()) {
                long duree = System.currentTimeMillis() - debut;
                String moteur = "Google Gemini Cloud (" + AppConfig.getGeminiModel() + ")";
                journalService.actionMetier("IA_AUDIT_CLOUD", "Diagnostic IA généré via " + moteur);
                return new ResultatIA<>(reponseCloud.get(), moteur, duree, true);
            }
        }

        String rapportLocal = genererDiagnosticStrategiqueLocal(projets, membres, taches, questionUtilisateur);
        long duree = System.currentTimeMillis() - debut;
        String moteur = "Moteur IA Heuristique Local (Analyse Prédictive)";
        journalService.actionMetier("IA_AUDIT_LOCAL", "Diagnostic stratégique généré localement");
        return new ResultatIA<>(rapportLocal, moteur, duree, false);
    }

    // =========================================================================
    // Appel HTTP pur JDK vers Google Gemini Interactions API
    // =========================================================================

    private Optional<String> appelerGeminiInteractions(String systemInstruction, String input) {
        String apiKey = AppConfig.getGeminiApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }
        String modele = AppConfig.getGeminiModel();
        String corpsJson = "{"
                + "\"model\":\"" + JsonMiniParser.echapperChaine(modele) + "\","
                + "\"system_instruction\":\"" + JsonMiniParser.echapperChaine(systemInstruction) + "\","
                + "\"input\":\"" + JsonMiniParser.echapperChaine(input) + "\","
                + "\"store\":false"
                + "}";

        try {
            HttpRequest requete = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT_GEMINI_INTERACTIONS))
                    .timeout(Duration.ofSeconds(25))
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(corpsJson, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> reponse = httpClient.send(
                    requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (reponse.statusCode() >= 200 && reponse.statusCode() < 300) {
                String texte = JsonMiniParser.extraireTexteInteractionGemini(reponse.body());
                if (!texte.isBlank()) {
                    return Optional.of(texte);
                }
            }
        } catch (Exception ignored) {
            // En cas d'absence de réseau ou de clé invalide, repli transparent sur le moteur local
        }
        return Optional.empty();
    }

    // =========================================================================
    // Moteur Heuristique NLP & Scoring Local (100 % autonome hors-ligne)
    // =========================================================================

    private List<PropositionTacheIA> parserLignesPropositions(String texteBrut,
                                                              List<Membre> membres,
                                                              List<Tache> existantes) {
        List<PropositionTacheIA> resultat = new ArrayList<>();
        List<Tache> simulationCharge = new ArrayList<>(existantes);

        for (String ligne : texteBrut.split("\\R")) {
            String propre = ligne.trim().replaceAll("^[-*0-9.)\\s]+", "");
            if (!propre.contains("|")) {
                continue;
            }
            String[] cols = propre.split("\\|");
            if (cols.length < 6) {
                continue;
            }
            try {
                TypeTache type = parserTypeRobuste(cols[0].trim());
                String titre = cols[1].trim();
                String desc = cols[2].trim();
                Priorite prio = parserPrioriteRobuste(cols[3].trim());
                double heures = Math.max(1.0, Double.parseDouble(cols[4].trim().replace(",", ".")));
                int jours = Math.max(1, Integer.parseInt(cols[5].trim().replaceAll("[^0-9]", "")));
                Set<String> tags = cols.length >= 7
                        ? Tache.parserTags(cols[6])
                        : extraireMotsClesTechniques((titre + " " + desc).toLowerCase(), type);

                Membre assigne = choisirMembreOptimal(titre + " " + desc, type, tags, membres, simulationCharge);
                PropositionTacheIA prop = new PropositionTacheIA(
                        type, titre, desc, prio, heures, jours, tags,
                        assigne != null ? assigne.getId() : null,
                        assigne != null ? assigne.getNom() : "Non assigné",
                        "Généré par Gemini IA & assigné selon la disponibilité et les compétences."
                );
                resultat.add(prop);
                simulationCharge.add(prop.convertirEnEntite(1));
            } catch (Exception ignored) {
            }
        }
        return resultat;
    }

    private List<PropositionTacheIA> genererDecoupageHeuristique(String sujet,
                                                                 List<Membre> membres,
                                                                 List<Tache> existantes) {
        List<PropositionTacheIA> liste = new ArrayList<>();
        List<Tache> simulationCharge = new ArrayList<>(existantes);
        Set<String> tagsBase = extraireMotsClesTechniques(sujet.toLowerCase(), TypeTache.DEV);

        Object[][] gabarits = {
                {TypeTache.DOC, "Spécification & Modélisation UML : " + sujet,
                        "Analyser les règles métier, concevoir le schéma relationnel MySQL et les diagrammes UML pour « " + sujet + " ».",
                        Priorite.HAUTE, 4.5, 3, "uml,conception,architecture"},
                {TypeTache.DEV, " Couche DAO & Modèle Métier : " + sujet,
                        "Implémenter les entités orientées objet et la persistance JDBC PreparedStatement pour « " + sujet + " ».",
                        Priorite.HAUTE, 8.0, 6, "java,jdbc,mysql,backend"},
                {TypeTache.DEV, "Logique Service, Streams & Interface : " + sujet,
                        "Développer les règles de validation, les traitements API Stream et l'écran JavaFX relié pour « " + sujet + " ».",
                        Priorite.CRITIQUE, 10.0, 10, "streams,javafx,fxml,service"},
                {TypeTache.BUG, "Campagne QA, Sécurité & Correction d'anomalies : " + sujet,
                        "Vérifier les cas limites, prévenir les injections SQL/concurrence et corriger les anomalies détectées.",
                        Priorite.HAUTE, 5.5, 12, "tests,securite,qa,bug"},
                {TypeTache.DOC, "Guide Utilisateur & Recette Finale : " + sujet,
                        "Rédiger la documentation d'exploitation, les jeux d'essai et le rapport de livraison finale.",
                        Priorite.MOYENNE, 3.5, 14, "documentation,guide,livraison"}
        };

        for (Object[] g : gabarits) {
            TypeTache type = (TypeTache) g[0];
            String titre = ((String) g[1]).trim();
            if (titre.length() > 165) {
                titre = titre.substring(0, 162) + "...";
            }
            String desc = (String) g[2];
            Priorite prio = (Priorite) g[3];
            double heures = (double) g[4];
            int jours = (int) g[5];
            Set<String> tags = Tache.parserTags(g[6] + "," + String.join(",", tagsBase));

            Membre choisi = choisirMembreOptimal(titre + " " + desc, type, tags, membres, simulationCharge);
            PropositionTacheIA prop = new PropositionTacheIA(
                    type, titre, desc, prio, heures, jours, tags,
                    choisi != null ? choisi.getId() : null,
                    choisi != null ? choisi.getNom() : "Non assigné",
                    choisi != null
                            ? "Compétences alignées (" + choisi.getRole() + ") et charge équilibrée."
                            : "À assigner lors du Sprint Planning."
            );
            liste.add(prop);
            simulationCharge.add(prop.convertirEnEntite(1));
        }
        return liste;
    }

    private Membre choisirMembreOptimal(String texte,
                                        TypeTache type,
                                        Set<String> tags,
                                        List<Membre> membres,
                                        List<Tache> tachesActuelles) {
        if (membres == null || membres.isEmpty()) {
            return null;
        }
        Map<String, Double> charges = statistiquesService.chargeActiveParMembre(tachesActuelles, membres);
        return membres.stream()
                .max(Comparator.comparingDouble(m -> {
                    double comp = calculerScoreCompetences(m, tags, type, texte.toLowerCase());
                    double charge = charges.getOrDefault(m.getNom(), 0.0);
                    return (comp * 25.0) - (charge * 1.4);
                }))
                .orElse(membres.get(0));
    }

    private double calculerScoreCompetences(Membre m, Set<String> tags, TypeTache type, String texteMin) {
        double score = 0.0;
        for (String tag : tags) {
            if (m.possedeCompetence(tag)) {
                score += 1.2;
            }
        }
        String roleMin = m.getRole().toLowerCase();
        if (type == TypeTache.BUG && (roleMin.contains("qa") || roleMin.contains("test") || m.possedeCompetence("debugging"))) {
            score += 1.8;
        } else if (type == TypeTache.DOC && (roleMin.contains("rédacteur") || roleMin.contains("analyste") || m.possedeCompetence("uml"))) {
            score += 1.8;
        } else if (type == TypeTache.DEV && (roleMin.contains("lead") || roleMin.contains("développeur") || roleMin.contains("javafx"))) {
            score += 1.3;
        }
        if ((texteMin.contains("javafx") || texteMin.contains("fxml") || texteMin.contains("écran")) && m.possedeCompetence("javafx")) {
            score += 1.6;
        }
        if ((texteMin.contains("sql") || texteMin.contains("jdbc") || texteMin.contains("mysql")) && m.possedeCompetence("mysql")) {
            score += 1.5;
        }
        return score;
    }

    private TypeTache detecterTypeNLP(String texte) {
        if (contientUnDe(texte, "bug", "erreur", "crash", "exception", "fuite", "anomalie", "lent", "gel", "corriger", "fix")) {
            return TypeTache.BUG;
        }
        if (contientUnDe(texte, "doc", "uml", "readme", "rapport", "guide", "manuel", "cahier", "spécification", "présentation")) {
            return TypeTache.DOC;
        }
        return TypeTache.DEV;
    }

    private Priorite detecterPrioriteNLP(String texte, TypeTache type) {
        if (contientUnDe(texte, "bloquant", "critique", "urgent", "immédiat", "sécurité", "injection", "panne", "production")) {
            return Priorite.CRITIQUE;
        }
        if (type == TypeTache.BUG || contientUnDe(texte, "important", "prioritaire", "architecture", "dao", "stream", "principal")) {
            return Priorite.HAUTE;
        }
        if (contientUnDe(texte, "optionnel", "mineur", "cosmétique", "plus tard", "bonus")) {
            return Priorite.BASSE;
        }
        return Priorite.MOYENNE;
    }

    private double estimerDureeHeuristique(String texte, TypeTache type, Priorite priorite) {
        double base = switch (type) {
            case DEV -> 8.0;
            case BUG -> 5.0;
            case DOC -> 4.0;
        };
        if (contientUnDe(texte, "complet", "architecture", "multi", "refonte", "tableau de bord")) {
            base += 3.5;
        }
        if (priorite == Priorite.CRITIQUE) {
            base += 1.5;
        } else if (priorite == Priorite.BASSE) {
            base = Math.max(2.0, base - 2.0);
        }
        return base;
    }

    private Set<String> extraireMotsClesTechniques(String texte, TypeTache type) {
        List<String> lexique = List.of(
                "java", "javafx", "fxml", "css", "jdbc", "mysql", "dao", "streams",
                "threads", "concurrence", "ia", "gemini", "securite", "uml", "csv", "tests"
        );
        Set<String> trouves = lexique.stream()
                .filter(texte::contains)
                .collect(Collectors.toSet());
        if (trouves.isEmpty()) {
            trouves.add(type.name().toLowerCase());
            trouves.add("sprint");
        }
        return trouves;
    }

    private String construireContextePortefeuille(List<Projet> projets, List<Membre> membres, List<Tache> taches) {
        List<Tache> enRetard = statistiquesService.listerTachesEnRetard(taches);
        List<Tache> topUrgentes = statistiquesService.obtenirTopNTachesUrgentes(taches, 5);

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT,
                "- Projets: %d | Membres: %d | Tâches: %d | Taux d'achèvement: %.1f%%%n",
                projets.size(), membres.size(), taches.size(),
                statistiquesService.calculerTauxCompletionPourcent(taches)));
        sb.append(String.format(Locale.ROOT,
                "- Charge effective totale: %.1fh | Heures réalisées: %.1fh | Tâches en retard: %d | Bugs critiques actifs: %d%n",
                statistiquesService.calculerTotalChargeEffective(taches),
                statistiquesService.calculerTotalHeuresPassees(taches),
                enRetard.size(),
                statistiquesService.compterBugsCritiquesOuBloquantsActifs(taches)));

        sb.append("- Charge active restante par membre : ");
        sb.append(statistiquesService.classerMembresParChargeActive(taches, membres).stream()
                .map(p -> String.format(Locale.ROOT, "%s (%.1fh)", p.getCle(), p.getValeur()))
                .collect(Collectors.joining(", "))).append("\n");

        sb.append("- Top 5 tâches les plus urgentes :\n");
        topUrgentes.forEach(t -> sb.append("  * ").append(t.toString()).append("\n"));
        return sb.toString();
    }

    private String genererDiagnosticStrategiqueLocal(List<Projet> projets,
                                                     List<Membre> membres,
                                                     List<Tache> taches,
                                                     String question) {
        List<Tache> retards = statistiquesService.listerTachesEnRetard(taches);
        List<Tache> topUrgentes = statistiquesService.obtenirTopNTachesUrgentes(taches, 3);
        long bugsCritiques = statistiquesService.compterBugsCritiquesOuBloquantsActifs(taches);
        double taux = statistiquesService.calculerTauxCompletionPourcent(taches);

        StringBuilder sb = new StringBuilder();
        sb.append("=== DIAGNOSTIC STRATÉGIQUE DE L'ASSISTANT IA SMARTTASK ===\n\n");

        if (question != null && !question.isBlank()) {
            sb.append("Question analysée : « ").append(question.trim()).append(" »\n\n");
        }

        sb.append(String.format(Locale.ROOT,
                "1. ÉTAT DE SANTÉ DU PORTEFEUILLE (%d projets, %d tâches)%n", projets.size(), taches.size()));
        sb.append(String.format(Locale.ROOT,
                "   • Avancement global : %.1f %% des tâches sont clôturées.%n", taux));
        sb.append(String.format(Locale.ROOT,
                "   • Charge effective cumulée : %.1f h (dont %.1f h déjà investies).%n",
                statistiquesService.calculerTotalChargeEffective(taches),
                statistiquesService.calculerTotalHeuresPassees(taches)));
        sb.append(String.format(Locale.ROOT,
                "   • Niveau d'alerte : %d tâche(s) en retard et %d bug(s) critique(s)/bloquant(s) non résolu(s).%n%n",
                retards.size(), bugsCritiques));

        sb.append("2. TOP PRIORITÉS IMMÉDIATES RECOMMANDÉES PAR LE MODÈLE D'URGENCE\n");
        if (topUrgentes.isEmpty()) {
            sb.append("   • Félicitations : toutes les tâches du backlog sont terminées !\n");
        } else {
            int rang = 1;
            for (Tache t : topUrgentes) {
                sb.append(String.format(Locale.ROOT,
                        "   %d) #%d [%s] %s — Score d'urgence : %d | Échéance : %s | Risque : %s%n",
                        rang++, t.getId(), t.getTypeTache(), t.getTitre(),
                        t.calculerScoreUrgence(), t.getDateEcheance(), t.diagnostiquerRisque()));
            }
        }
        sb.append("\n");

        sb.append("3. ÉQUILIBRAGE DE CHARGE DE L'ÉQUIPE & RECOMMANDATIONS\n");
        var classementCharge = statistiquesService.classerMembresParChargeActive(taches, membres);
        if (classementCharge.isEmpty()) {
            sb.append("   • Aucune charge active restante sur les collaborateurs.\n");
        } else {
            var plusCharge = classementCharge.get(0);
            var moinsCharge = classementCharge.get(classementCharge.size() - 1);
            sb.append(String.format(Locale.ROOT,
                    "   • Collaborateur le plus sollicité : %s (%.1f h restantes).%n",
                    plusCharge.getCle(), plusCharge.getValeur()));
            sb.append(String.format(Locale.ROOT,
                    "   • Capacité disponible identifiée : %s (%.1f h restantes).%n",
                    moinsCharge.getCle(), moinsCharge.getValeur()));
            if (plusCharge.getValeur() - moinsCharge.getValeur() > 8.0) {
                sb.append("   • Conseil IA : Réaffecter une tâche de priorité Moyenne de ")
                        .append(plusCharge.getCle()).append(" vers ").append(moinsCharge.getCle())
                        .append(" pour fluidifier la vélocité du sprint.\n");
            } else {
                sb.append("   • Conseil IA : La répartition actuelle de l'équipe est bien équilibrée.\n");
            }
        }

        if (!cleGeminiEstConfiguree()) {
            sb.append("\n[Astuce] Saisissez une clé API Google Gemini dans l'onglet IA pour activer en plus la génération Cloud (gemini-helium).");
        }
        return sb.toString();
    }

    private boolean contientUnDe(String texte, String... mots) {
        for (String m : mots) {
            if (texte.contains(m)) {
                return true;
            }
        }
        return false;
    }

    private TypeTache parserTypeRobuste(String brut) {
        String u = brut.toUpperCase();
        if (u.contains("BUG")) {
            return TypeTache.BUG;
        }
        if (u.contains("DOC")) {
            return TypeTache.DOC;
        }
        return TypeTache.DEV;
    }

    private Priorite parserPrioriteRobuste(String brut) {
        String u = brut.toUpperCase();
        if (u.contains("CRIT")) {
            return Priorite.CRITIQUE;
        }
        if (u.contains("HAUT") || u.contains("HIGH")) {
            return Priorite.HAUTE;
        }
        if (u.contains("BAS") || u.contains("LOW")) {
            return Priorite.BASSE;
        }
        return Priorite.MOYENNE;
    }
}
