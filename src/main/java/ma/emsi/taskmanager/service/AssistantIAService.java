package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.generic.ResultatIA;
import ma.emsi.taskmanager.model.Membre;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.SeveriteIncident;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheIncident;
import ma.emsi.taskmanager.model.TacheLivrable;
import ma.emsi.taskmanager.model.TacheStandard;
import ma.emsi.taskmanager.model.StatutTache;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service d'Intelligence Artificielle hybride 100 % JDK standard (java.net.http.HttpClient)
 * et 100 % agnostique du domaine (IT, Études, Marketing, Événementiel, RH, Admin, Perso...) :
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
     * Proposition structurée d'une tâche universelle générée par l'IA,
     * prête à être convertie en entité polymorphe (TacheStandard, TacheIncident ou TacheLivrable).
     */
    public record PropositionTacheIA(
            TypeTache type,
            String titre,
            String description,
            Priorite priorite,
            double dureeEstimeeHeures,
            int echeanceDansJours,
            Set<String> tags,
            String detailMetierSuggere,
            Integer membreRecommandeId,
            String membreRecommandeNom,
            String justification
    ) {
        public Tache convertirEnEntite(int projetId) {
            LocalDate aujourdhui = LocalDate.now();
            LocalDate echeance = aujourdhui.plusDays(Math.max(1, echeanceDansJours));
            String detail = (detailMetierSuggere != null && !detailMetierSuggere.isBlank())
                    ? detailMetierSuggere
                    : "Général";

            return switch (type) {
                case STANDARD -> new TacheStandard(
                        null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, dureeEstimeeHeures, 0.0, tags,
                        projetId, membreRecommandeId,
                        detail,
                        "Équipe / Hybride",
                        dureeEstimeeHeures >= 9 ? 8 : 5
                );
                case INCIDENT -> new TacheIncident(
                        null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, dureeEstimeeHeures, 0.0, tags,
                        projetId, membreRecommandeId,
                        priorite == Priorite.CRITIQUE ? SeveriteIncident.BLOQUANTE : SeveriteIncident.MAJEURE,
                        detail,
                        priorite == Priorite.CRITIQUE
                );
                case LIVRABLE -> new TacheLivrable(
                        null, titre, description, StatutTache.A_FAIRE, priorite,
                        aujourdhui, echeance, dureeEstimeeHeures, 0.0, tags,
                        projetId, membreRecommandeId,
                        detail,
                        "Dossier projet partagé",
                        true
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
     * Recommandation complète d'assignation, de typage universel, de domaine/détail et de priorité.
     */
    public record RecommandationTacheIA(
            TypeTache typeSuggere,
            Priorite prioriteSuggeree,
            double dureeSuggereeHeures,
            Set<String> tagsSuggeres,
            String domaineOuDetailSuggere,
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
    // 1. Découpage intelligent multi-domaines d'un objectif en sous-tâches
    // =========================================================================

    public ResultatIA<List<PropositionTacheIA>> decomposerObjectifEnTaches(
            String objectifMetier,
            Projet projetCible,
            List<Membre> membres,
            List<Tache> tachesExistantes) {

        long debut = System.currentTimeMillis();
        String sujet = (objectifMetier == null || objectifMetier.isBlank())
                ? "Plan d'action complet du projet"
                : objectifMetier.trim();

        if (cleGeminiEstConfiguree()) {
            String systemPrompt = """
                Tu es un chef de projet polyvalent expert (IT, Marketing, Événementiel, Études, RH, Admin, Perso).
                Découpe l'objectif fourni en exactement 5 tâches concrètes et réalistes, parfaitement adaptées à son domaine.
                Réponds UNIQUEMENT avec 5 lignes au format strict suivant (séparateur pipe |, aucun markdown) :
                TYPE|TITRE|DESCRIPTION|PRIORITE|HEURES|JOURS|TAGS|DETAIL
                Où :
                - TYPE vaut STANDARD, INCIDENT ou LIVRABLE (inclus au moins un STANDARD, un INCIDENT/risque à lever et un LIVRABLE)
                - PRIORITE vaut BASSE, MOYENNE, HAUTE ou CRITIQUE
                - HEURES est un nombre décimal (ex: 5.5)
                - JOURS est un entier positif d'échéance (ex: 7)
                - TAGS est une liste de mots-clés pertinents séparés par virgule (ex: marketing,budget,presentation)
                - DETAIL est le domaine si STANDARD (ex: Marketing, Événementiel, Études, IT, RH), la cause/risque si INCIDENT, ou le type de livrable si LIVRABLE (ex: Présentation PDF, Réunion)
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
        String moteur = "Moteur IA Heuristique Local (NLP Universel & Équilibrage)";
        journalService.actionMetier("IA_DECOUPAGE_LOCAL",
                locales.size() + " sous-tâches générées localement pour « " + sujet + " »");
        return new ResultatIA<>(locales, moteur, duree, false);
    }

    // =========================================================================
    // 2. Recommandation intelligente d'assignation, type, domaine et priorité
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
        String domaineDetecte = detecterDomaineNLP(minuscule);
        Priorite prioriteDetectee = detecterPrioriteNLP(minuscule, typeDetecte);
        Set<String> tagsDetectes = extraireMotsClesUniversels(minuscule, typeDetecte, domaineDetecte);
        double dureeSuggeree = estimerDureeHeuristique(minuscule, typeDetecte, prioriteDetectee);

        String detailSuggere = switch (typeDetecte) {
            case STANDARD -> domaineDetecte;
            case INCIDENT -> "Blocage ou anomalie identifiée (" + domaineDetecte + ")";
            case LIVRABLE -> detecterTypeLivrableNLP(minuscule);
        };

        Map<String, Double> chargeParMembre = statistiquesService.chargeActiveParMembre(tachesExistantes, membres);

        Membre meilleur = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for (Membre m : membres) {
            double scoreCompetences = calculerScoreCompetences(m, tagsDetectes, typeDetecte, domaineDetecte, minuscule);
            double chargeActuelle = chargeParMembre.getOrDefault(m.getNom(), 0.0);
            double tauxOccupation = chargeActuelle / Math.max(10.0, m.getCapaciteHebdoHeures());
            double scoreFinal = (scoreCompetences * 24.0) + 55.0 - (tauxOccupation * 30.0);
            if (scoreFinal > meilleurScore) {
                meilleurScore = scoreFinal;
                meilleur = m;
            }
        }

        double scoreNormalise = Math.max(42.0, Math.min(99.0, meilleurScore));
        double chargeRetenue = meilleur != null ? chargeParMembre.getOrDefault(meilleur.getNom(), 0.0) : 0.0;

        String explicationLocale = String.format(Locale.ROOT,
                "Analyse IA universelle : type = %s | domaine/détail = %s | priorité = %s | durée estimée = %.1fh.%n"
                        + "Responsable optimal : %s (Adéquation : %.0f/100, charge active : %.1fh / %.0fh hebdo, compétences : %s).",
                typeDetecte.getLibelle(),
                detailSuggere,
                prioriteDetectee.getLibelle(),
                dureeSuggeree,
                meilleur != null ? meilleur.getNom() + " [" + meilleur.getRole() + "]" : "Aucun membre disponible",
                scoreNormalise,
                chargeRetenue,
                meilleur != null ? meilleur.getCapaciteHebdoHeures() : 35.0,
                meilleur != null ? meilleur.getCompetencesCsv() : "-"
        );

        boolean cloud = false;
        String moteur = "Moteur IA Heuristique Local (Scoring Universel)";
        if (cleGeminiEstConfiguree() && !texteComplet.isBlank()) {
            String prompt = "En 3 phrases courtes en français, justifie pourquoi la tâche « " + texteComplet
                    + " » (type " + typeDetecte.getLibelle() + ", domaine " + domaineDetecte
                    + ", priorité " + prioriteDetectee.getLibelle()
                    + ") est idéalement confiée à " + (meilleur != null ? meilleur.getNom() : "un membre de l'équipe")
                    + " (rôle : " + (meilleur != null ? meilleur.getRole() : "-")
                    + ", compétences : " + (meilleur != null ? meilleur.getCompetencesCsv() : "-")
                    + ", charge active : " + String.format(Locale.ROOT, "%.1fh", chargeRetenue)
                    + ") et donne un conseil pratique pour réussir cette tâche.";
            Optional<String> conseilGemini = appelerGeminiInteractions(
                    "Tu es un assistant de gestion de projet polyvalent et concis. Réponds en français sans markdown lourd.",
                    prompt);
            if (conseilGemini.isPresent() && !conseilGemini.get().isBlank()) {
                explicationLocale = explicationLocale + "\n\nConseil Gemini IA : " + conseilGemini.get();
                cloud = true;
                moteur = "Google Gemini Cloud (" + AppConfig.getGeminiModel() + ") + Scoring Charge";
            }
        }

        long dureeMs = System.currentTimeMillis() - debut;
        journalService.actionMetier("IA_RECOMMANDATION",
                "Tâche « " + (titre != null ? titre : "Sans titre") + " » [" + typeDetecte + " / " + domaineDetecte + "] -> "
                        + (meilleur != null ? meilleur.getNom() : "N/A") + " (" + moteur + ")");

        return new ResultatIA<>(
                new RecommandationTacheIA(
                        typeDetecte, prioriteDetectee, dureeSuggeree, tagsDetectes, detailSuggere,
                        meilleur, scoreNormalise, explicationLocale),
                moteur,
                dureeMs,
                cloud
        );
    }

    // =========================================================================
    // 3. Audit de portefeuille, diagnostic de risques & Coach Productivité
    // =========================================================================

    public ResultatIA<String> analyserPortefeuilleEtRisques(List<Projet> projets,
                                                            List<Membre> membres,
                                                            List<Tache> taches,
                                                            String questionUtilisateur) {
        long debut = System.currentTimeMillis();
        String contexteChiffre = construireContextePortefeuille(projets, membres, taches);

        if (cleGeminiEstConfiguree()) {
            String systemInstruction = """
                Tu es l'Assistant IA de SmartTask Manager (gestionnaire universel de projets et tâches multi-domaines type Jira/Trello).
                Appuie-toi strictement sur les indicateurs réels de la base MySQL fournis ci-dessous pour donner :
                1) Un diagnostic clair des risques (retards, incidents bloquants, surcharge d'équipe) ;
                2) 3 actions prioritaires concrètes en nommant les tâches et les membres concernés ;
                3) Une réponse directe à la question de l'utilisateur s'il en a posé une.
                Sois structuré, bienveillant, professionnel et concis en français.
                """;
            String input = "DONNÉES TEMPS RÉEL DE LA BASE MYSQL :\n" + contexteChiffre
                    + "\n\nDEMANDE DE L'UTILISATEUR : "
                    + ((questionUtilisateur == null || questionUtilisateur.isBlank())
                    ? "Effectue un audit complet des risques de nos projets et propose un plan d'action priorisé."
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
            // Repli transparent vers le moteur local hors-ligne
        }
        return Optional.empty();
    }

    // =========================================================================
    // Moteur Heuristique NLP Universel (100 % autonome hors-ligne)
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
                String domaine = detecterDomaineNLP((titre + " " + desc).toLowerCase());
                Set<String> tags = cols.length >= 7
                        ? Tache.parserTags(cols[6])
                        : extraireMotsClesUniversels((titre + " " + desc).toLowerCase(), type, domaine);
                String detail = cols.length >= 8 && !cols[7].isBlank() ? cols[7].trim() : domaine;

                Membre assigne = choisirMembreOptimal(titre + " " + desc, type, domaine, tags, membres, simulationCharge);
                PropositionTacheIA prop = new PropositionTacheIA(
                        type, titre, desc, prio, heures, jours, tags, detail,
                        assigne != null ? assigne.getId() : null,
                        assigne != null ? assigne.getNom() : "Non assigné",
                        "Généré par Gemini IA & assigné selon les compétences et la charge."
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
        String domaine = detecterDomaineNLP(sujet.toLowerCase());
        Set<String> tagsBase = extraireMotsClesUniversels(sujet.toLowerCase(), TypeTache.STANDARD, domaine);

        Object[][] gabarits = construireGabaritsParDomaine(sujet, domaine);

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
            String detail = (String) g[6];
            Set<String> tags = Tache.parserTags(g[7] + "," + String.join(",", tagsBase));

            Membre choisi = choisirMembreOptimal(titre + " " + desc, type, domaine, tags, membres, simulationCharge);
            PropositionTacheIA prop = new PropositionTacheIA(
                    type, titre, desc, prio, heures, jours, tags, detail,
                    choisi != null ? choisi.getId() : null,
                    choisi != null ? choisi.getNom() : "Non assigné",
                    choisi != null
                            ? "Compétences alignées (" + choisi.getRole() + ") et charge équilibrée."
                            : "À assigner lors de la planification."
            );
            liste.add(prop);
            simulationCharge.add(prop.convertirEnEntite(1));
        }
        return liste;
    }

    private Object[][] construireGabaritsParDomaine(String sujet, String domaine) {
        return switch (domaine) {
            case "Événementiel" -> new Object[][]{
                    {TypeTache.LIVRABLE, "Cadrage budget, programme et rétroplanning : " + sujet,
                            "Définir le budget prévisionnel, la liste des besoins et le planning global pour « " + sujet + " ».",
                            Priorite.HAUTE, 4.5, 3, "Plan & Budget PDF", "evenementiel,budget,planning"},
                    {TypeTache.STANDARD, "Réservation lieu, prestataires et logistique : " + sujet,
                            "Confirmer la salle, l'équipement audiovisuel, l'accueil et les fournisseurs clés.",
                            Priorite.CRITIQUE, 8.0, 6, "Événementiel", "evenementiel,logistique,fournisseurs"},
                    {TypeTache.STANDARD, "Communication, invitations et inscriptions : " + sujet,
                            "Diffuser les visuels, ouvrir le formulaire d'inscription et relancer les participants/intervenants.",
                            Priorite.HAUTE, 6.5, 9, "Marketing", "communication,marketing,design"},
                    {TypeTache.INCIDENT, "Plan de secours logistique & gestion des imprévus : " + sujet,
                            "Identifier les blocages potentiels (retard prestataire, matériel, météo, accès) et préparer des alternatives.",
                            Priorite.HAUTE, 4.0, 11, "Risque logistique ou retard fournisseur", "incident,logistique,qualite"},
                    {TypeTache.LIVRABLE, "Bilan post-événement et rapport de clôture : " + sujet,
                            "Consolider les retours participants, factures finales et recommandations pour la prochaine édition.",
                            Priorite.MOYENNE, 3.5, 15, "Rapport de clôture", "livrable,rapport,bilan"}
            };
            case "Marketing" -> new Object[][]{
                    {TypeTache.LIVRABLE, "Brief créatif & stratégie de positionnement : " + sujet,
                            "Formaliser la cible, les messages clés, le budget média et les KPIs de campagne pour « " + sujet + " ».",
                            Priorite.HAUTE, 4.0, 3, "Brief & Présentation", "marketing,strategie,presentation"},
                    {TypeTache.STANDARD, "Création des visuels, vidéos et supports : " + sujet,
                            "Produire les déclinaisons graphiques (réseaux sociaux, bannières, supports imprimés).",
                            Priorite.CRITIQUE, 9.0, 7, "Design", "design,visuels,marketing"},
                    {TypeTache.STANDARD, "Programmation des canaux et partenariats : " + sujet,
                            "Mettre en place le calendrier éditorial, les campagnes sponsorisées et les relais partenaires.",
                            Priorite.HAUTE, 7.0, 10, "Marketing", "marketing,reseaux,communication"},
                    {TypeTache.INCIDENT, "Contrôle conformité, délais imprimeur & qualité : " + sujet,
                            "Vérifier l'absence d'anomalies visuelles, de liens cassés ou de retards avant diffusion.",
                            Priorite.HAUTE, 3.5, 12, "Anomalie créative ou retard de validation", "incident,qualite,marketing"},
                    {TypeTache.LIVRABLE, "Rapport de performance et ROI campagne : " + sujet,
                            "Analyser portée, clics, conversions et présenter le bilan final à l'équipe.",
                            Priorite.MOYENNE, 4.0, 16, "Rapport Analytics PDF", "livrable,rapport,analyse"}
            };
            case "Études" -> new Object[][]{
                    {TypeTache.LIVRABLE, "Définition de la problématique et plan détaillé : " + sujet,
                            "Formuler les objectifs académiques, la bibliographie de départ et le sommaire validé pour « " + sujet + " ».",
                            Priorite.HAUTE, 4.5, 3, "Plan & Bibliographie", "etudes,recherche,plan"},
                    {TypeTache.STANDARD, "Recherche documentaire et collecte de données : " + sujet,
                            "Synthétiser les sources fiables, études de cas et données empiriques liées au sujet.",
                            Priorite.HAUTE, 8.5, 7, "Études", "etudes,analyse,recherche"},
                    {TypeTache.STANDARD, "Rédaction approfondie et mise en forme : " + sujet,
                            "Développer les chapitres principaux, illustrer par des schémas/tableaux et citer les références.",
                            Priorite.CRITIQUE, 10.0, 12, "Études", "etudes,redaction,rapport"},
                    {TypeTache.INCIDENT, "Relecture critique & correction des lacunes : " + sujet,
                            "Lever les incohérences méthodologiques, fautes de mise en page ou références manquantes avant dépôt.",
                            Priorite.HAUTE, 4.0, 14, "Incohérence de fond ou de forme détectée", "incident,qualite,relecture"},
                    {TypeTache.LIVRABLE, "Dossier final PDF & support de soutenance : " + sujet,
                            "Exporter la version finale relue et préparer les diapositives pour l'oral.",
                            Priorite.CRITIQUE, 5.0, 16, "Mémoire PDF & Slides", "livrable,presentation,soutenance"}
            };
            default -> new Object[][]{
                    {TypeTache.LIVRABLE, "Cadrage des besoins et feuille de route : " + sujet,
                            "Clarifier les objectifs, ressources nécessaires, responsabilités et jalons pour « " + sujet + " ».",
                            Priorite.HAUTE, 4.5, 3, "Note de cadrage & Planning", "gestion,planning,cadrage"},
                    {TypeTache.STANDARD, "Mise en œuvre principale (Lot 1) : " + sujet,
                            "Exécuter les actions opérationnelles centrales et préparer les éléments clés dans le domaine " + domaine + ".",
                            Priorite.CRITIQUE, 9.0, 7, domaine, domaine.toLowerCase() + ",execution,prioritaire"},
                    {TypeTache.STANDARD, "Coordination d'équipe et intégration (Lot 2) : " + sujet,
                            "Finaliser les volets complémentaires, synchroniser les intervenants et préparer le déploiement.",
                            Priorite.HAUTE, 7.5, 10, domaine, domaine.toLowerCase() + ",coordination,equipe"},
                    {TypeTache.INCIDENT, "Vérification des risques & levée des blocages : " + sujet,
                            "Traiter les anomalies, retards ou contraintes identifiées avant validation finale.",
                            Priorite.HAUTE, 4.5, 12, "Blocage opérationnel ou écart qualité", "incident,qualite,risque"},
                    {TypeTache.LIVRABLE, "Livraison finale, réunion de bilan & documentation : " + sujet,
                            "Présenter les résultats obtenus, archiver les ressources et clôturer le livrable.",
                            Priorite.MOYENNE, 4.0, 15, "Livrable & Réunion bilan", "livrable,reunion,bilan"}
            };
        };
    }

    private Membre choisirMembreOptimal(String texte,
                                        TypeTache type,
                                        String domaine,
                                        Set<String> tags,
                                        List<Membre> membres,
                                        List<Tache> tachesActuelles) {
        if (membres == null || membres.isEmpty()) {
            return null;
        }
        Map<String, Double> charges = statistiquesService.chargeActiveParMembre(tachesActuelles, membres);
        return membres.stream()
                .max(Comparator.comparingDouble(m -> {
                    double comp = calculerScoreCompetences(m, tags, type, domaine, texte.toLowerCase());
                    double charge = charges.getOrDefault(m.getNom(), 0.0);
                    return (comp * 24.0) - (charge * 1.35);
                }))
                .orElse(membres.get(0));
    }

    private double calculerScoreCompetences(Membre m,
                                            Set<String> tags,
                                            TypeTache type,
                                            String domaine,
                                            String texteMin) {
        double score = 0.0;
        for (String tag : tags) {
            if (m.possedeCompetence(tag)) {
                score += 1.3;
            }
        }
        if (m.possedeCompetence(domaine)) {
            score += 2.0;
        }
        String roleMin = m.getRole().toLowerCase();
        if (type == TypeTache.INCIDENT && (roleMin.contains("qualité") || roleMin.contains("logistique")
                || roleMin.contains("it") || m.possedeCompetence("support"))) {
            score += 1.6;
        } else if (type == TypeTache.LIVRABLE && (roleMin.contains("chef") || roleMin.contains("analyste")
                || m.possedeCompetence("rédaction") || m.possedeCompetence("présentation"))) {
            score += 1.6;
        }
        if (domaine.equals("Marketing") || domaine.equals("Design")) {
            if (roleMin.contains("marketing") || roleMin.contains("design")) score += 2.2;
        } else if (domaine.equals("Événementiel")) {
            if (roleMin.contains("logistique") || m.possedeCompetence("événementiel")) score += 2.2;
        } else if (domaine.equals("IT")) {
            if (roleMin.contains("it") || m.possedeCompetence("mysql")) score += 2.2;
        } else if (domaine.equals("Études") || domaine.equals("RH & Formation")) {
            if (roleMin.contains("rh") || roleMin.contains("analyste") || m.possedeCompetence("études")) score += 2.2;
        }
        if ((texteMin.contains("budget") || texteMin.contains("planning")) && m.possedeCompetence("budget")) {
            score += 1.5;
        }
        return score;
    }

    private TypeTache detecterTypeNLP(String texte) {
        if (contientUnDe(texte, "incident", "blocage", "bloquant", "problème", "probleme", "panne",
                "retard", "erreur", "anomalie", "bug", "crash", "rupture", "litige", "lenteur", "corriger", "urgence")) {
            return TypeTache.INCIDENT;
        }
        if (contientUnDe(texte, "livrable", "rapport", "présentation", "presentation", "réunion", "reunion",
                "soutenance", "dossier", "contrat", "guide", "livret", "bilan", "mémoire", "memoire", "pdf", "slides", "compte-rendu")) {
            return TypeTache.LIVRABLE;
        }
        return TypeTache.STANDARD;
    }

    private String detecterDomaineNLP(String texte) {
        if (contientUnDe(texte, "forum", "conférence", "conference", "événement", "evenement", "gala",
                "mariage", "salon", "salle", "traiteur", "amphithéâtre", "intervenant", "logistique", "stand", "sonorisation")) {
            return "Événementiel";
        }
        if (contientUnDe(texte, "marketing", "campagne", "instagram", "linkedin", "réseaux", "reseaux",
                "communication", "pub", "publicité", "marque", "flyer", "presse", "influenceur", "client")) {
            return "Marketing";
        }
        if (contientUnDe(texte, "mémoire", "memoire", "pfe", "examen", "cours", "étudiant", "etudiant",
                "soutenance", "université", "exposé", "expose", "recherche", "stage", "thèse")) {
            return "Études";
        }
        if (contientUnDe(texte, "rh", "recrutement", "onboarding", "entretien", "cv", "formation",
                "collaborateur", "salarié", "accueil")) {
            return "RH & Formation";
        }
        if (contientUnDe(texte, "design", "maquette", "logo", "affiche", "shooting", "photo", "vidéo",
                "video", "visuel", "charte", "graphique")) {
            return "Design";
        }
        if (contientUnDe(texte, "budget", "facture", "contrat", "devis", "juridique", "sponsor",
                "comptabilité", "admin", "administratif")) {
            return "Admin & Finance";
        }
        if (contientUnDe(texte, "mysql", "base de données", "serveur", "site", "portail", "application",
                "logiciel", "api", "réseau", "sécurité", "securite", "it", "cloud", "automatisation")) {
            return "IT";
        }
        if (contientUnDe(texte, "voyage", "vacances", "déménagement", "maison", "sport", "santé", "perso")) {
            return "Personnel";
        }
        return "Organisation";
    }

    private String detecterTypeLivrableNLP(String texte) {
        if (contientUnDe(texte, "réunion", "reunion", "atelier", "comité")) return "Réunion & Compte-rendu";
        if (contientUnDe(texte, "présentation", "presentation", "slides", "soutenance")) return "Présentation / Diaporama";
        if (contientUnDe(texte, "contrat", "devis", "budget", "facture")) return "Dossier Administratif / Budget";
        if (contientUnDe(texte, "guide", "livret", "manuel", "onboarding")) return "Guide / Livret PDF";
        if (contientUnDe(texte, "maquette", "visuel", "logo", "affiche")) return "Livrable Créatif / Maquette";
        return "Rapport / Dossier PDF";
    }

    private Priorite detecterPrioriteNLP(String texte, TypeTache type) {
        if (contientUnDe(texte, "bloquant", "critique", "urgent", "immédiat", "immediat", "sécurité",
                "panne", "rupture", "demain", "soutenance", "jour j")) {
            return Priorite.CRITIQUE;
        }
        if (type == TypeTache.INCIDENT || contientUnDe(texte, "important", "prioritaire", "budget", "direction", "lancement")) {
            return Priorite.HAUTE;
        }
        if (contientUnDe(texte, "optionnel", "mineur", "plus tard", "bonus", "secondaire")) {
            return Priorite.BASSE;
        }
        return Priorite.MOYENNE;
    }

    private double estimerDureeHeuristique(String texte, TypeTache type, Priorite priorite) {
        double base = switch (type) {
            case STANDARD -> 7.0;
            case INCIDENT -> 4.5;
            case LIVRABLE -> 5.0;
        };
        if (contientUnDe(texte, "complet", "campagne", "forum", "conférence", "mémoire", "refonte", "organiser")) {
            base += 3.0;
        }
        if (priorite == Priorite.CRITIQUE) {
            base += 1.5;
        } else if (priorite == Priorite.BASSE) {
            base = Math.max(2.0, base - 2.0);
        }
        return base;
    }

    private Set<String> extraireMotsClesUniversels(String texte, TypeTache type, String domaine) {
        List<String> lexique = List.of(
                "marketing", "evenementiel", "etudes", "it", "rh", "design", "admin", "budget",
                "logistique", "communication", "reseaux", "fournisseur", "qualite", "securite",
                "mysql", "rapport", "presentation", "reunion", "formation", "planning", "urgence"
        );
        String normalise = texte.replace("é", "e").replace("è", "e").replace("ê", "e");
        Set<String> trouves = lexique.stream()
                .filter(normalise::contains)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        trouves.add(domaine.toLowerCase().replace(" & ", "-").replace(" ", "-"));
        if (trouves.size() < 2) {
            trouves.add(type.name().toLowerCase());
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
                "- Charge effective totale: %.1fh | Heures réalisées: %.1fh | Tâches en retard: %d | Incidents critiques actifs: %d%n",
                statistiquesService.calculerTotalChargeEffective(taches),
                statistiquesService.calculerTotalHeuresPassees(taches),
                enRetard.size(),
                statistiquesService.compterIncidentsCritiquesOuBloquantsActifs(taches)));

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
        long incidentsCritiques = statistiquesService.compterIncidentsCritiquesOuBloquantsActifs(taches);
        double taux = statistiquesService.calculerTauxCompletionPourcent(taches);

        StringBuilder sb = new StringBuilder();
        sb.append("=== DIAGNOSTIC STRATÉGIQUE DE L'ASSISTANT IA SMARTTASK ===\n\n");

        if (question != null && !question.isBlank()) {
            sb.append("Question analysée : « ").append(question.trim()).append(" »\n\n");
        }

        sb.append(String.format(Locale.ROOT,
                "1. ÉTAT DE SANTÉ DU PORTEFEUILLE (%d projets multi-domaines, %d tâches)%n",
                projets.size(), taches.size()));
        sb.append(String.format(Locale.ROOT,
                "   • Avancement global : %.1f %% des tâches sont clôturées.%n", taux));
        sb.append(String.format(Locale.ROOT,
                "   • Charge effective cumulée : %.1f h (dont %.1f h déjà réalisées).%n",
                statistiquesService.calculerTotalChargeEffective(taches),
                statistiquesService.calculerTotalHeuresPassees(taches)));
        sb.append(String.format(Locale.ROOT,
                "   • Niveau d'alerte : %d tâche(s) en retard et %d incident(s) critique(s)/bloquant(s) non résolu(s).%n%n",
                retards.size(), incidentsCritiques));

        sb.append("2. TOP PRIORITÉS IMMÉDIATES RECOMMANDÉES\n");
        if (topUrgentes.isEmpty()) {
            sb.append("   • Félicitations : toutes les tâches du tableau sont terminées !\n");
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
                        .append(" pour équilibrer l'avancement des projets.\n");
            } else {
                sb.append("   • Conseil IA : La répartition de charge entre les membres est équilibrée.\n");
            }
        }

        if (!cleGeminiEstConfiguree()) {
            sb.append("\n[Astuce] Ajoutez une clé API Google Gemini dans l'onglet IA pour activer en plus la génération Cloud (gemini-helium).");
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
        if (u.contains("INC") || u.contains("BUG") || u.contains("BLOQ")) {
            return TypeTache.INCIDENT;
        }
        if (u.contains("LIV") || u.contains("DOC") || u.contains("RAP") || u.contains("JAL")) {
            return TypeTache.LIVRABLE;
        }
        return TypeTache.STANDARD;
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
