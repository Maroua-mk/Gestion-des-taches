-- ============================================================================
-- SmartTask Manager — Projet Java Avancé (EMSI)
-- Script SQL de création et d'initialisation de la base MySQL (XAMPP)
-- ============================================================================

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS gestion_taches
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE gestion_taches;

DROP TABLE IF EXISTS commentaires;
DROP TABLE IF EXISTS taches;
DROP TABLE IF EXISTS membres;
DROP TABLE IF EXISTS projets;

-- 1. Table des projets
CREATE TABLE projets (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    nom VARCHAR(150) NOT NULL,
    description TEXT,
    date_debut DATE NOT NULL,
    date_echeance DATE NOT NULL,
    budget_heures DOUBLE NOT NULL DEFAULT 40.0,
    statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF',
    jalons_texte TEXT
) DEFAULT CHARSET = utf8mb4;

-- 2. Table des membres de l'équipe
CREATE TABLE membres (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    role VARCHAR(80) NOT NULL,
    capacite_hebdo DOUBLE NOT NULL DEFAULT 35.0,
    competences VARCHAR(500) NOT NULL DEFAULT ''
) DEFAULT CHARSET = utf8mb4;

-- 3. Table des tâches (héritage Single-Table : DEV, BUG, DOC)
CREATE TABLE taches (
    id INT AUTO_INCREMENT PRIMARY KEY,
    titre VARCHAR(180) NOT NULL,
    description TEXT,
    type_tache VARCHAR(20) NOT NULL,
    statut VARCHAR(25) NOT NULL DEFAULT 'A_FAIRE',
    priorite VARCHAR(20) NOT NULL DEFAULT 'MOYENNE',
    date_creation DATE NOT NULL,
    date_echeance DATE NOT NULL,
    duree_estimee_heures DOUBLE NOT NULL DEFAULT 2.0,
    heures_passees DOUBLE NOT NULL DEFAULT 0.0,
    tags VARCHAR(300) NOT NULL DEFAULT '',
    projet_id INT NOT NULL,
    membre_id INT NULL,

    -- Attributs spécifiques TacheDeveloppement (DEV)
    langage VARCHAR(60) NULL,
    branche_git VARCHAR(120) NULL,
    points_complexite INT NOT NULL DEFAULT 3,

    -- Attributs spécifiques TacheBug (BUG)
    severite VARCHAR(25) NULL,
    environnement VARCHAR(80) NULL,
    reproductible BOOLEAN NOT NULL DEFAULT TRUE,

    -- Attributs spécifiques TacheDocumentation (DOC)
    type_doc VARCHAR(60) NULL,
    nb_pages_estime INT NOT NULL DEFAULT 5,
    public_cible VARCHAR(80) NULL,

    CONSTRAINT fk_tache_projet FOREIGN KEY (projet_id) REFERENCES projets(id) ON DELETE CASCADE,
    CONSTRAINT fk_tache_membre FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE SET NULL
) DEFAULT CHARSET = utf8mb4;

-- 4. Table des commentaires (suivi humain & diagnostics IA)
CREATE TABLE commentaires (
    id INT AUTO_INCREMENT PRIMARY KEY,
    tache_id INT NOT NULL,
    auteur_nom VARCHAR(120) NOT NULL,
    contenu TEXT NOT NULL,
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    genere_par_ia BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_commentaire_tache FOREIGN KEY (tache_id) REFERENCES taches(id) ON DELETE CASCADE
) DEFAULT CHARSET = utf8mb4;

-- ============================================================================
-- Données initiales de démonstration
-- ============================================================================

INSERT INTO projets (code, nom, description, date_debut, date_echeance, budget_heures, statut, jalons_texte) VALUES
('PRJ-ERP', 'Plateforme SmartERP Cloud', 'Refonte modulaire de la gestion commerciale, facturation et tableau de bord analytique.', '2026-10-15', '2027-01-20', 160.0, 'ACTIF',
 'Jalon 1 - Architecture UML|2026-11-01|true;Jalon 2 - Noyau JDBC & Streams|2026-12-01|true;Jalon 3 - Concurrence & IA|2026-12-28|false;Jalon 4 - Livraison JavaFX|2027-01-15|false'),
('PRJ-MOB', 'Application Mobile EcoTrack', 'Suivi d''empreinte carbone et recommandations énergétiques intelligentes.', '2026-11-10', '2027-02-15', 110.0, 'ACTIF',
 'Jalon 1 - Maquettes UI|2026-11-25|true;Jalon 2 - API REST & Auth|2027-01-10|false'),
('PRJ-SEC', 'Audit Sécurité & Sauvegarde', 'Renforcement de la sécurité SQL, chiffrement des exports et supervision multi-threads.', '2026-10-01', '2026-12-20', 75.0, 'ACTIF',
 'Jalon 1 - Audit PreparedStatement|2026-11-15|true;Jalon 2 - Rapport Final|2026-12-20|false');

INSERT INTO membres (nom, email, role, capacite_hebdo, competences) VALUES
('Amina El Fassi', 'amina.elfassi@emsi.ma', 'Tech Lead Java', 35.0, 'Java,Architecture,Streams,Concurrence,MySQL'),
('Youssef Bennani', 'youssef.bennani@emsi.ma', 'Développeur Backend', 35.0, 'Java,JDBC,MySQL,API,Sécurité'),
('Salma Chraibi', 'salma.chraibi@emsi.ma', 'Ingénieure JavaFX & UX', 32.0, 'JavaFX,FXML,CSS,Design,Java'),
('Badr Tazi', 'badr.tazi@emsi.ma', 'Ingénieur QA & DevOps', 35.0, 'Tests,Debugging,Git,Performance,Linux'),
('Omar Idrissi', 'omar.idrissi@emsi.ma', 'Rédacteur & Analyste IA', 30.0, 'Documentation,UML,IA,Prompting,Analyse');

INSERT INTO taches (
    titre, description, type_tache, statut, priorite, date_creation, date_echeance,
    duree_estimee_heures, heures_passees, tags, projet_id, membre_id,
    langage, branche_git, points_complexite,
    severite, environnement, reproductible,
    type_doc, nb_pages_estime, public_cible
) VALUES
-- Tâches Développement (DEV)
('Implémenter la couche DAO générique MySQL', 'Créer les DAO avec PreparedStatement, try-with-resources et gestion des clés auto-générées.', 'DEV', 'TERMINEE', 'HAUTE', '2026-11-05', '2026-11-25',
 12.0, 11.5, 'jdbc,mysql,dao,backend', 1, 2,
 'Java 21', 'feature/jdbc-dao-layer', 8,
 NULL, NULL, TRUE, NULL, 0, NULL),

('Moteur analytique 100% API Stream', 'Développer toutes les recherches multicritères et statistiques sans aucune boucle for/while.', 'DEV', 'EN_COURS', 'CRITIQUE', '2026-12-01', '2027-01-05',
 10.0, 6.0, 'streams,lambdas,statistiques', 1, 1,
 'Java 21', 'feature/stream-analytics', 8,
 NULL, NULL, TRUE, NULL, 0, NULL),

('Tableau de bord JavaFX multi-écrans', 'Concevoir les vues FXML responsives avec TableView observable et thème CSS moderne.', 'DEV', 'A_FAIRE', 'HAUTE', '2026-12-10', '2027-01-12',
 14.0, 2.0, 'javafx,fxml,ui,css', 1, 3,
 'JavaFX / FXML', 'feature/javafx-dashboard', 5,
 NULL, NULL, TRUE, NULL, 0, NULL),

('Connecteur Assistant IA Gemini & Fallback', 'Intégrer HttpClient JDK vers Gemini API avec découpage automatique de projet en tâches.', 'DEV', 'EN_COURS', 'HAUTE', '2026-12-15', '2027-01-08',
 9.0, 4.5, 'ia,gemini,httpclient,nlp', 2, 5,
 'Java 21', 'feature/ai-assistant', 8,
 NULL, NULL, TRUE, NULL, 0, NULL),

('Simulateur concurrent ExecutorService', 'Simuler le traitement parallèle d''un backlog partagé par un pool de threads synchronisé.', 'DEV', 'A_FAIRE', 'MOYENNE', '2026-12-18', '2027-01-10',
 8.0, 0.0, 'threads,concurrence,executor', 1, 1,
 'Java 21', 'feature/thread-simulator', 5,
 NULL, NULL, TRUE, NULL, 0, NULL),

-- Tâches Bug (BUG)
('Fuite de connexions SQL sous forte charge', 'Certaines connexions restaient ouvertes lors d''exceptions SQL avant passage à try-with-resources.', 'BUG', 'EN_COURS', 'CRITIQUE', '2026-12-05', '2026-12-22',
 6.0, 4.0, 'bug,mysql,urgence,memoire', 3, 4,
 NULL, NULL, 3,
 'BLOQUANTE', 'Production XAMPP', TRUE, NULL, 0, NULL),

('Décalage d''encodage UTF-8 à l''export CSV', 'Les caractères accentués français s''affichaient mal sous Windows sans StandardCharsets.UTF_8.', 'BUG', 'TERMINEE', 'MOYENNE', '2026-11-20', '2026-12-02',
 3.5, 3.0, 'csv,utf8,io', 1, 2,
 NULL, NULL, 3,
 'MAJEURE', 'Windows 11', TRUE, NULL, 0, NULL),

('Gel temporaire UI lors d''analyse longue', 'Déporter l''appel réseau IA hors du JavaFX Application Thread pour garder l''écran fluide.', 'BUG', 'A_FAIRE', 'HAUTE', '2026-12-19', '2026-12-26',
 5.0, 0.0, 'javafx,threads,ux', 2, 3,
 NULL, NULL, 3,
 'MAJEURE', 'Desktop JavaFX', TRUE, NULL, 0, NULL),

-- Tâches Documentation (DOC)
('Dossier d''architecture & Diagramme UML', 'Rédiger le dossier de conception complet avec hiérarchie de classes, DAO et séquences.', 'DOC', 'TERMINEE', 'HAUTE', '2026-10-28', '2026-11-15',
 6.0, 6.0, 'uml,conception,architecture', 1, 5,
 NULL, NULL, 3,
 NULL, NULL, TRUE,
 'UML & Architecture', 12, 'Enseignant & Équipe'),

('Guide d''installation XAMPP, Maven & IA', 'Documenter le lancement Console et JavaFX, le script SQL et la matrice des exigences.', 'DOC', 'A_FAIRE', 'MOYENNE', '2026-12-20', '2027-01-14',
 4.5, 1.0, 'readme,guide,installation', 1, 5,
 NULL, NULL, 3,
 NULL, NULL, TRUE,
 'Guide Utilisateur', 8, 'Évaluateur & Développeurs');

INSERT INTO commentaires (tache_id, auteur_nom, contenu, date_creation, genere_par_ia) VALUES
(2, 'Amina El Fassi', 'Vérification effectuée : aucune boucle for ou while dans StatistiquesService, tout utilise groupingBy et mapToDouble.', '2026-12-22 10:15:00', FALSE),
(6, 'Assistant IA SmartTask', 'ALERTE RETARD : Ce bug BLOQUANT a dépassé son échéance du 2026-12-22. Recommandation : prioriser immédiatement avec Youssef Bennani en renfort.', '2026-12-27 14:30:00', TRUE),
(4, 'Omar Idrissi', 'Le moteur bascule automatiquement sur l''analyse heuristique locale si aucune clé API Gemini n''est configurée.', '2026-12-26 16:45:00', FALSE);
