# SmartTask Manager — Gestionnaire Universel de Projets & Tâches (Style Jira/Trello · MySQL & IA)

Application complète et **multi-domaines** de gestion collaborative de projets, d'équipes et de tâches (**IT, Études, Marketing, Événementiel, Admin, RH, Design, Personnel...**) développée dans le cadre du module **Java Avancé** (EMSI).  
Le projet respecte intégralement toutes les consignes de l'énoncé (**Phase 1 Console** puis **Phase 2 JavaFX avec vue Liste & Tableau Kanban** branchée sur la même logique métier, **zéro bibliothèque externe** hors JDK, JavaFX et pilote JDBC MySQL) et intègre un **Assistant d'Intelligence Artificielle hybride** (Google Gemini `gemini-helium` via `java.net.http.HttpClient` + moteur heuristique NLP universel hors-ligne).

---

## 1. Description du sujet et fonctionnalités

**SmartTask Manager** offre une expérience de pilotage de tâches inspirée de **Jira / Trello**, utilisable dans n'importe quel domaine d'activité à travers deux interfaces totalement découplées de la logique métier :

- **Gestion de 4+ entités métier universelles reliées dans MySQL (`gestion_taches`)** :
  - `Projet` (avec ses classes imbriquées `Projet.Builder` et `Projet.Jalon`) — exemples fournis : *Forum Innovation & Carrières* (Événementiel), *Campagne EcoStyle Maroc* (Marketing), *Portail Client & Onboarding RH* (IT & Organisation) ;
  - `Membre` (équipe multidisciplinaire avec compétences uniques stockées dans un `Set<String>`) ;
  - `Tache` (classe abstraite implémentant l'interface métier `Planifiable`, `Comparable<Tache>` et `Serializable`), déclinée en **3 sous-classes polymorphes universelles** :
    1. `TacheStandard` (tâche opérationnelle avec `domaine` libre : IT, Marketing, Études, Événementiel, RH, Admin, Design, Perso..., `contexteLieu`, `pointsEffort`) ;
    2. `TacheIncident` (problème, retard ou blocage à résoudre avec `SeveriteIncident`, `causeProbable`, `impactBloquant`) ;
    3. `TacheLivrable` (livrable, rapport, présentation, dossier ou réunion clé avec `typeLivrable`, `lienRessource`, `validationRequise`) ;
  - `Commentaire` (suivi d'équipe et recommandations générées par l'IA).
- **Double affichage Liste & Tableau Kanban (JavaFX)** : bascule instantanée entre une vue **Liste (`TableView`)** et un **Tableau Kanban 3 colonnes (*À faire* · *En cours* · *Terminée*)** avec cartes affichant badges de type/priorité/retard, responsable, échéance et boutons de déplacement rapide sauvegardés en direct dans MySQL.
- **Moteur analytique 100 % API Stream (aucune boucle)** : recherches multicritères par prédicats composables (`Predicate.and`, `Predicate.negate`), taux d'achèvement, regroupements par statut/priorité/domaine/projet/membre (`groupingBy`, `summingDouble`, `counting`, `partitioningBy`), détection des retards et classement des urgences.
- **Simulation concurrente Multi-Threads d'un Sprint** : exécution parallèle du backlog par un pool fixe de threads nommés (`ExecutorService`, `Callable<BilanTravailleur>`, `Future`) partageant une ressource critique (`SprintBacklogPartage`) protégée par `synchronized` sans aucune incohérence.
- **Entrées / Sorties complètes (`data/`)** : journal horodaté des opérations (`journal_operations.log`), export tableur UTF-8 (`export_taches.csv`), rapport exécutif formaté (`rapport_projet.txt`) et sauvegarde/restauration par sérialisation binaire (`sauvegarde_taches.ser` avec attribut `transient`).
- **Assistant d'Intelligence Artificielle multi-domaines** :
  1. **Découpage automatique d'un objectif** (événementiel, marketing, mémoire/études, IT, organisation...) en 5 sous-tâches typées (`STANDARD`, `INCIDENT`, `LIVRABLE`) enregistrables en 1 clic dans MySQL ;
  2. **Bouton « ✨ Aide IA »** qui détecte automatiquement le type, le domaine/livrable, la priorité, la durée et le meilleur membre de l'équipe ;
  3. **Audit stratégique des risques & Coach Productivité** sur les données réelles de la base MySQL.

---

## 2. Architecture en couches (« Règle d'or »)

Conformément à la règle d'or de l'énoncé, **la logique métier ne dépend jamais de l'interface** et **aucune requête SQL n'apparaît hors de la couche DAO** :

```
┌──────────────────────────────┐     ┌────────────────────────────────────────┐
│   Phase 1 : ConsoleApp       │     │   Phase 2 : TaskManagerFXApp (JavaFX)  │
│   (Menu CLI interactif)      │     │   5 écrans FXML (Liste + Kanban) + CSS │
└──────────────┬───────────────┘     └───────────────────┬────────────────────┘
               └────────────────────┬────────────────────┘
                                    ▼
                     ┌─────────────────────────────┐
                     │       ServiceContext        │
                     ├─────────────────────────────┤
                     │ • TacheService              │
                     │ • ProjetService             │
                     │ • StatistiquesService       │  (100 % API Stream, 0 boucle)
                     │ • SimulateurEquipeService   │  (ExecutorService + synchronized)
                     │ • ExportImportService       │  (.csv, .txt, .ser)
                     │ • JournalService            │  (journal_operations.log)
                     │ • AssistantIAService        │  (HttpClient Gemini + NLP Universel)
                     └──────────────┬──────────────┘
                                    ▼
                     ┌─────────────────────────────┐
                     │   Couche DAO JDBC (MySQL)   │  Implémente Repository<T, Integer>
                     │ • ProjetDao / MembreDao     │  100 % PreparedStatement (?)
                     │ • TacheDao / CommentaireDao │  100 % try-with-resources
                     └──────────────┬──────────────┘
                                    ▼
                     ┌─────────────────────────────┐
                     │  MySQL (XAMPP : port 3306)  │  Base : gestion_taches
                     └─────────────────────────────┘
```

---

## 3. Diagramme de classes UML

```mermaid
classDiagram
    direction TB

    class Identifiable~ID~ {
        <<interface>>
        +getId() ID
        +setId(ID id) void
    }

    class Repository~T, ID~ {
        <<interface>>
        +findAll() List~T~
        +findById(ID id) Optional~T~
        +sauvegarder(T entite) T
        +supprimer(ID id) boolean
        +compter() long
    }

    class InMemoryRepository~T, ID~ {
        -Map~ID, T~ stockage
        +findAll() List~T~
        +findById(ID id) Optional~T~
        +sauvegarder(T entite) T
        +supprimer(ID id) boolean
        +rechercher(Predicate~T~ critere) List~T~
    }

    class Planifiable {
        <<interface>>
        +calculerChargeEffective() double
        +calculerScoreUrgence() int
        +estEnRetard() boolean
        +diagnostiquerRisque() String
    }

    class Tache {
        <<abstract>>
        -Integer id
        -String titre
        -String description
        -StatutTache statut
        -Priorite priorite
        -LocalDate dateCreation
        -LocalDate dateEcheance
        -double dureeEstimeeHeures
        -double heuresPassees
        -Set~String~ tags
        -Integer projetId
        -Integer membreId
        -String noteSessionTemporaire
        +getTypeTache()* TypeTache
        +calculerChargeEffective()* double
        +calculerScoreUrgence()* int
        +getDetailsSpecifiques()* String
        +estEnRetard() boolean
        +compareTo(Tache autre) int
    }

    class TacheStandard {
        -String domaine
        -String contexteLieu
        -int pointsEffort
        +calculerChargeEffective() double
        +calculerScoreUrgence() int
    }

    class TacheIncident {
        -SeveriteIncident severite
        -String causeProbable
        -boolean impactBloquant
        +calculerChargeEffective() double
        +calculerScoreUrgence() int
    }

    class TacheLivrable {
        -String typeLivrable
        -String lienRessource
        -boolean validationRequise
        +calculerChargeEffective() double
        +calculerScoreUrgence() int
    }

    class Projet {
        -Integer id
        -String code
        -String nom
        -LocalDate dateDebut
        -LocalDate dateEcheance
        -double budgetHeures
        -StatutProjet statut
        -List~Jalon~ jalons
        +encoderJalons() String
    }

    class Projet_Builder["Projet.Builder (imbriquée)"] {
        +description(String) Builder
        +dates(LocalDate, LocalDate) Builder
        +budgetHeures(double) Builder
        +ajouterJalon(String, LocalDate, boolean) Builder
        +build() Projet
    }

    class Projet_Jalon["Projet.Jalon (imbriquée)"] {
        -String titre
        -LocalDate dateCible
        -boolean atteint
    }

    class Membre {
        -Integer id
        -String nom
        -String email
        -String role
        -double capaciteHebdoHeures
        -Set~String~ competences
        +possedeCompetence(String) boolean
    }

    class Commentaire {
        -Integer id
        -Integer tacheId
        -String auteurNom
        -String contenu
        -LocalDateTime dateCreation
        -boolean genereParIA
    }

    class TacheDao {
        +findAll() List~Tache~
        +findById(Integer) Optional~Tache~
        +sauvegarder(Tache) Tache
        +modifierStatutEtHeures(int, StatutTache, double) boolean
        +supprimer(Integer) boolean
    }

    class StatistiquesService {
        +rechercherMultiCriteres(...) List~Tache~
        +compterParStatut(List~Tache~) Map~StatutTache, Long~
        +compterTachesStandardParDomaine(List~Tache~) Map~String, Long~
        +chargeEffectiveParProjet(...) Map~String, Double~
        +chargeActiveParMembre(...) Map~String, Double~
        +compterIncidentsCritiquesOuBloquantsActifs(List~Tache~) long
    }

    class SimulateurEquipeService {
        +executerSimulationSprint(...) RapportSimulation
    }

    class AssistantIAService {
        +decomposerObjectifEnTaches(...) ResultatIA~List~
        +recommanderAssignationEtPriorite(...) ResultatIA~RecommandationTacheIA~
        +analyserPortefeuilleEtRisques(...) ResultatIA~String~
    }

    Repository <|.. InMemoryRepository
    Repository <|.. TacheDao
    Identifiable <|.. Tache
    Identifiable <|.. Projet
    Identifiable <|.. Membre
    Identifiable <|.. Commentaire
    Planifiable <|.. Tache
    Tache <|-- TacheStandard
    Tache <|-- TacheIncident
    Tache <|-- TacheLivrable
    Projet *-- Projet_Jalon
    Projet <.. Projet_Builder : construit
    Projet "1" --> "*" Tache : contient
    Membre "0..1" --> "*" Tache : responsable
    Tache "1" --> "*" Commentaire : documentée par
    TacheDao --> Tache
    StatistiquesService --> Tache
    SimulateurEquipeService --> Tache
    AssistantIAService --> StatistiquesService
```

---

## 4. Instructions d'installation et de lancement

### 4.1. Prérequis
- **XAMPP** avec **Apache** et **MySQL** démarrés (`localhost:3306`, utilisateur par défaut `root`, mot de passe vide `""`).
- **JDK 21 ou supérieur** et **Maven** (inclus dans IntelliJ IDEA).

### 4.2. Création de la base de données MySQL
Deux possibilités :
1. **Automatique au lancement** : `DatabaseConnection.initialiserBaseSiNecessaire()` crée (ou met à jour) automatiquement la base `gestion_taches`, ses 4 tables (`projets`, `membres`, `taches`, `commentaires`) et les données multi-domaines de `sql/schema_mysql.sql`.
2. **Manuelle via phpMyAdmin (`http://localhost/phpmyadmin`) ou console MySQL** : importez ou exécutez le fichier `sql/schema_mysql.sql` :
   ```sql
   SOURCE sql/schema_mysql.sql;
   ```
*(Si votre MySQL XAMPP utilise un mot de passe personnalisé, renseignez `db.user` et `db.password` dans `data/config.properties` ou via les variables d'environnement `DB_USER` / `DB_PASSWORD`.)*

### 4.3. Lancer l'interface graphique JavaFX (Phase 2 — Recommandé)
- **Via le lanceur rapide** : double-cliquez sur `lancer-javafx.bat`.
- **Depuis IntelliJ IDEA** : ouvrez le projet Maven (*Load Maven Changes*), puis exécutez `ma.emsi.taskmanager.ui.TaskManagerFXApp` ou la tâche Maven `javafx:run`.
- **En ligne de commande Maven** :
  ```bash
  mvn javafx:run
  ```
L'interface propose **5 écrans complets** :
1. **Tableau de bord** (KPIs, `PieChart`, `BarChart`, alertes de retard & incidents critiques, Top 6 urgences) ;
2. **Gestion des tâches — Liste & Tableau Kanban** (bascule `📋 Vue Liste` / `🗂️ Tableau Kanban` 3 colonnes avec cartes déplaçables en direct dans MySQL, filtres Streams, formulaire polymorphe, bouton `✨ Aide IA`, commentaires) ;
3. **Projets & Équipe** (création via `Projet.Builder`, jalons `Projet.Jalon`, membres multidisciplinaires avec `Set<String>` de compétences) ;
4. **Assistant IA** (configuration optionnelle de clé Gemini, découpage d'objectifs tous domaines en sous-tâches MySQL, audit stratégique) ;
5. **Concurrence & Fichiers** (simulation multi-threads temps réel, export CSV, rapport `.txt`, sérialisation `.ser`, journal `.log`, reset SQL).

### 4.4. Lancer l'application en mode Console (Phase 1)
Double-cliquez sur `lancer-console.bat` ou exécutez la classe `ma.emsi.taskmanager.console.ConsoleApp`.

### 4.5. Configurer l'Intelligence Artificielle (Optionnel)
- **Sans clé API** : le **Moteur IA Heuristique Local Universel** (détection automatique du domaine et du type, équilibrage de charge et diagnostic prédictif) fonctionne immédiatement hors-ligne.
- **Avec Google Gemini (`gemini-helium`)** : collez votre clé API Gemini dans l'onglet **🤖 Assistant IA** de l'interface JavaFX (ou menu Console `8 -> 3`, ou variable d'environnement `GEMINI_API_KEY`).

---

## 5. Tableau des exigences techniques complété

| Notion | Exigence minimale de l'énoncé | Où elle est utilisée dans notre projet (Classes & Méthodes exactes) |
|---|---|---|
| **POO : héritage, classes abstraites, interfaces** | Au moins une hiérarchie de 3 classes et une interface métier, avec polymorphisme | Interface métier `Planifiable` implémentée par la classe abstraite `Tache` et ses **3 sous-classes universelles** `TacheStandard`, `TacheIncident`, `TacheLivrable` : méthodes polymorphes `calculerChargeEffective()`, `calculerScoreUrgence()`, `getTypeTache()`, `getDetailsSpecifiques()`, `diagnostiquerRisque()`. |
| **Collections et génériques** | Utiliser `List`, `Set` et `Map` à bon escient ; au moins une classe ou méthode générique | • `Set<String>` : unicité des compétences dans `Membre.competences` et des tags dans `Tache.tags`, extraction dans `StatistiquesService.extraireTousLesTagsUniques()`.<br>• `List<T>` : listes ordonnées de tâches, projets et jalons.<br>• `Map<K, V>` : indexations et agrégations dans `InMemoryRepository.stockage` et `StatistiquesService.compterParStatut()`, `compterTachesStandardParDomaine()`, `chargeActiveParMembre()`.<br>• **Interfaces & classes génériques** : `Identifiable<ID>`, `Repository<T extends Identifiable<ID>, ID>`, `InMemoryRepository<T, ID>`, `PaireStatistique<K, V extends Comparable<V>>`, `ResultatIA<T>`.<br>• **Méthodes génériques bornées & wildcards** : `CollectionUtils.trouverMax()`, `trierCopie()`, `filtrer()`, `sommeNombres(Collection<? extends Number>)`, `copierElements(Collection<? super T>, Collection<? extends T>)`. |
| **Classes imbriquées** | Au moins une classe imbriquée ou anonyme justifiée | • `Projet.Builder` (classe statique imbriquée Builder fluide avec validation dans `Projet.Builder.build()`).<br>• `Projet.Jalon` (classe statique imbriquée modélisant les jalons d'un projet).<br>• `Tache.Comparateurs.PAR_CHARGE_DECROISSANTE` (classe anonyme `new Comparator<Tache>() { ... }` aux côtés des versions lambda et référence de méthode) et `SimulateurEquipeService.SprintBacklogPartage`. |
| **Lambdas et Streams** | Toutes les recherches et statistiques écrites avec l'API Stream (aucune boucle) | **100 % des méthodes de `StatistiquesService`** (zéro boucle `for`/`while`) : `rechercherMultiCriteres()` (composition de `Predicate<Tache>` avec `.and()` et `.negate()`), `rechercherParTag()`, `listerTachesEnRetard()`, `obtenirTopNTachesUrgentes()`, `compterParStatut()`, `compterParPriorite()`, `regrouperParType()`, `chargeEffectiveParType()`, `compterTachesStandardParDomaine()` (`TacheStandard.class::isInstance`), `chargeEffectiveParProjet()`, `chargeActiveParMembre()`, `classerMembresParChargeActive()`, `calculerTauxCompletionPourcent()`, `calculerChargeMoyenneParType()` (`OptionalDouble`), `partitionnerEnRetard()`, `compterIncidentsCritiquesOuBloquantsActifs()` (`TacheIncident.class::isInstance` / `cast`), `tachePlusLourdeParType()`, `extraireTousLesTagsUniques()`, `genererBanniereAlertesRetard()`. |
| **Entrées / sorties** | Produire au moins un fichier exporté et un journal des opérations dans un fichier | • **Journal persistant** : `JournalService.journaliser()` et `lireDernieresLignes()` dans `data/journal_operations.log` (`APPEND`, UTF-8).<br>• **Export CSV** : `ExportImportService.exporterTachesCsv()` dans `data/export_taches.csv`.<br>• **Rapport formaté `.txt`** : `ExportImportService.genererRapportSyntheseTxt()` avec `PrintWriter` + `printf(Locale.ROOT, ...)` dans `data/rapport_projet.txt`.<br>• **Sérialisation binaire** : `ExportImportService.sauvegarderSnapshotBinaire()` et `chargerSnapshotBinaire()` dans `data/sauvegarde_taches.ser` (avec champ `transient noteSessionTemporaire`). |
| **JDBC (MySQL)** | Stocker les données dans une base relationnelle via JDBC, avec `PreparedStatement` et une couche DAO séparée | • Connexion MySQL XAMPP centralisée : `DatabaseConnection.getConnection()` et `initialiserBaseSiNecessaire()`.<br>• Couche DAO dédiée implémentant `Repository<T, Integer>` : `ProjetDao`, `MembreDao`, `TacheDao` (mapping polymorphe `versTache(ResultSet)` pour `STANDARD`, `INCIDENT`, `LIVRABLE`), `CommentaireDao` (`PreparedStatement` avec `?`, `RETURN_GENERATED_KEYS`, `try-with-resources`, zéro SQL dans les services ou contrôleurs). |
| **Threads et concurrence** | Une simulation où plusieurs threads partagent une ressource, sans incohérence | `SimulateurEquipeService.executerSimulationSprint()` : pool fixe `Executors.newFixedThreadPool(n)` de threads nommés exécutant des `Callable<BilanTravailleur>` récupérés par `Future<BilanTravailleur>`, partageant `SprintBacklogPartage` dont les méthodes `reserverProchaineTache()` et `enregistrerArrivee()` sont protégées par `synchronized`, avec vérification mathématique finale de cohérence (`coherenceVerifiee`). |
| **JavaFX (Phase 2)** | Au moins 3 écrans reliés à la logique existante, sans dupliquer de règles métier | **5 écrans FXML** stylisés par `styles.css` et orchestrés par `MainLayoutController` : `DashboardController` (`dashboard-view.fxml`), `TachesController` (`taches-view.fxml` avec bascule **Vue Liste / Tableau Kanban 3 colonnes**), `ProjetsMembresController` (`projets-membres-view.fxml`), `AssistantIAController` (`ia-assistant-view.fxml`), `SimulationIOController` (`simulation-io-view.fxml`), tous branchés sur `ServiceContext`. |
| **Bonus — Intelligence Artificielle (100 % JDK)** | Intégration IA multi-domaines respectant l'absence de librairie externe | `AssistantIAService` (`decomposerObjectifEnTaches()`, `recommanderAssignationEtPriorite()`, `analyserPortefeuilleEtRisques()`) + `JsonMiniParser` (`extraireTexteInteractionGemini()`) via `java.net.http.HttpClient` vers l'API Google Gemini (`gemini-helium`) avec repli heuristique NLP multi-domaines transparent. |

---

## 6. Répartition du travail dans le groupe

| Membre du groupe | Rôle principal | Modules et jalons pris en charge |
|---|---|---|
| **Étudiant 1** *(à compléter)* | Architecture, Modèle POO & JDBC MySQL | Jalon 1 & Jalon 2 : Hiérarchie universelle `Tache` (`TacheStandard`, `TacheIncident`, `TacheLivrable`) / `Planifiable`, `Projet.Builder`, schéma `sql/schema_mysql.sql`, couche DAO JDBC (`TacheDao`, `ProjetDao`, `MembreDao`, `CommentaireDao`), `ConsoleApp`. |
| **Étudiant 2** *(à compléter)* | Streams, Concurrence, I/O & Intelligence Artificielle | Jalon 2 & Jalon 3 : `StatistiquesService` (100 % Streams), `SimulateurEquipeService` (`ExecutorService` + `synchronized`), `ExportImportService`, `JournalService`, `AssistantIAService` multi-domaines & `JsonMiniParser`. |
| **Étudiant 3** *(à compléter si trinôme)* | Interface Graphique JavaFX, Kanban & Intégration | Jalon 4 : `TaskManagerFXApp`, navigation `MainLayoutController`, les 5 vues FXML incluant la bascule **Liste / Tableau Kanban**, feuille de style `styles.css`, tests de bout en bout (`VerificationCompleteApp`) et documentation `README.md`. |
