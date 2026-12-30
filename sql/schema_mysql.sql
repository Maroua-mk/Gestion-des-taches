-- ============================================================================
-- SmartTask Manager — Gestionnaire Universel de Projets & Tâches (Style Jira/Trello)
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

-- 1. Table des projets (tous domaines : Événementiel, Marketing, IT, Études, RH...)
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

-- 2. Table des membres de l'équipe multidisciplinaire
CREATE TABLE membres (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    role VARCHAR(80) NOT NULL,
    capacite_hebdo DOUBLE NOT NULL DEFAULT 35.0,
    competences VARCHAR(500) NOT NULL DEFAULT ''
) DEFAULT CHARSET = utf8mb4;

-- 3. Table des tâches (héritage Single-Table universel : STANDARD, INCIDENT, LIVRABLE)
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

    -- Attributs spécifiques TacheStandard (STANDARD)
    domaine VARCHAR(80) NULL,
    contexte_lieu VARCHAR(120) NULL,
    points_effort INT NOT NULL DEFAULT 3,

    -- Attributs spécifiques TacheIncident (INCIDENT)
    severite VARCHAR(25) NULL,
    cause_probable VARCHAR(180) NULL,
    impact_bloquant BOOLEAN NOT NULL DEFAULT FALSE,

    -- Attributs spécifiques TacheLivrable (LIVRABLE)
    type_livrable VARCHAR(80) NULL,
    lien_ressource VARCHAR(255) NULL,
    validation_requise BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT fk_tache_projet FOREIGN KEY (projet_id) REFERENCES projets(id) ON DELETE CASCADE,
    CONSTRAINT fk_tache_membre FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE SET NULL
) DEFAULT CHARSET = utf8mb4;

-- 4. Table des commentaires (suivi d'équipe & analyses IA)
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
-- Données initiales de démonstration multi-domaines
-- ============================================================================

INSERT INTO projets (code, nom, description, date_debut, date_echeance, budget_heures, statut, jalons_texte) VALUES
('PRJ-CONF', 'Forum Innovation & Carrières 2027', 'Organisation complète de la conférence annuelle étudiante : logistique amphithéâtre, intervenants, sponsors et accueil.', '2026-11-01', '2027-02-10', 140.0, 'ACTIF',
 'Jalon 1 - Validation Salle & Budget|2026-11-25|true;Jalon 2 - Confirmation Intervenants|2027-01-12|false;Jalon 3 - Jour J Forum|2027-02-10|false'),
('PRJ-MKT', 'Campagne Lancement EcoStyle Maroc', 'Stratégie de lancement omnicanale : shooting visuel, réseaux sociaux, relations presse et partenariat influenceurs.', '2026-11-15', '2027-01-30', 95.0, 'ACTIF',
 'Jalon 1 - Identité Visuelle|2026-12-05|true;Jalon 2 - Lancement Campagne|2027-01-15|false'),
('PRJ-APP', 'Portail Client & Onboarding Interne', 'Modernisation du portail web client, migration base de données MySQL et refonte du parcours d''accueil RH.', '2026-10-15', '2027-01-25', 130.0, 'ACTIF',
 'Jalon 1 - Architecture & Maquettes|2026-11-15|true;Jalon 2 - Déploiement & Formation RH|2027-01-20|false');

INSERT INTO membres (nom, email, role, capacite_hebdo, competences) VALUES
('Amina El Fassi', 'amina.elfassi@emsi.ma', 'Cheffe de Projet & Coordination', 35.0, 'Gestion,Planning,Budget,Coordination,Présentation'),
('Youssef Bennani', 'youssef.bennani@emsi.ma', 'Ingénieur IT & Systèmes', 35.0, 'IT,MySQL,Réseau,Sécurité,Support,Automatisation'),
('Salma Chraibi', 'salma.chraibi@emsi.ma', 'Responsable Marketing & Design', 32.0, 'Marketing,Design,Réseaux Sociaux,Communication,Visuels'),
('Badr Tazi', 'badr.tazi@emsi.ma', 'Coordinateur Logistique & Qualité', 35.0, 'Événementiel,Logistique,Fournisseurs,Audit,Qualité'),
('Omar Idrissi', 'omar.idrissi@emsi.ma', 'Analyste RH, Études & IA', 30.0, 'RH,Formation,Admin,Études,Rédaction,IA');

INSERT INTO taches (
    titre, description, type_tache, statut, priorite, date_creation, date_echeance,
    duree_estimee_heures, heures_passees, tags, projet_id, membre_id,
    domaine, contexte_lieu, points_effort,
    severite, cause_probable, impact_bloquant,
    type_livrable, lien_ressource, validation_requise
) VALUES
-- Tâches Standard multi-domaines (STANDARD)
('Réserver l''amphithéâtre et négocier le traiteur', 'Confirmer la capacité de 400 places, le matériel audiovisuel et les pauses café du Forum.', 'STANDARD', 'TERMINEE', 'HAUTE', '2026-11-05', '2026-11-24',
 8.0, 7.5, 'evenementiel,logistique,budget', 1, 4,
 'Événementiel', 'Campus Principal', 5,
 NULL, NULL, FALSE, NULL, NULL, TRUE),

('Concevoir le calendrier éditorial Instagram & LinkedIn', 'Planifier 20 publications, reels et visuels produits pour les 4 semaines de lancement.', 'STANDARD', 'EN_COURS', 'HAUTE', '2026-12-08', '2027-01-08',
 10.0, 5.5, 'marketing,design,reseaux', 2, 3,
 'Marketing', 'Studio Créatif / Distanciel', 5,
 NULL, NULL, FALSE, NULL, NULL, TRUE),

('Configurer l''espace client et la sauvegarde MySQL', 'Mettre en place l''accès sécurisé au portail client et les sauvegardes quotidiennes automatisées.', 'STANDARD', 'EN_COURS', 'CRITIQUE', '2026-12-01', '2027-01-06',
 12.0, 7.0, 'it,mysql,securite,portail', 3, 2,
 'IT', 'Infrastructure Cloud / XAMPP', 8,
 NULL, NULL, FALSE, NULL, NULL, TRUE),

('Préparer les ateliers CV et entretiens étudiants', 'Recruter 6 recruteurs partenaires et répartir les créneaux individuels pour les étudiants.', 'STANDARD', 'A_FAIRE', 'MOYENNE', '2026-12-16', '2027-01-18',
 7.0, 1.0, 'etudes,rh,evenementiel', 1, 5,
 'Études & RH', 'Salles B10-B14', 5,
 NULL, NULL, FALSE, NULL, NULL, TRUE),

('Organiser le shooting photo de la nouvelle collection', 'Coordonner le photographe, les modèles et la sélection des 30 clichés haute définition.', 'STANDARD', 'A_FAIRE', 'HAUTE', '2026-12-18', '2027-01-11',
 9.0, 0.0, 'marketing,design,photo', 2, 3,
 'Design', 'Studio Casablanca', 5,
 NULL, NULL, FALSE, NULL, NULL, TRUE),

-- Tâches Incident / Blocage (INCIDENT)
('Retard de livraison du prestataire sonorisation', 'Le fournisseur principal annonce un délai de 10 jours sur les micros HF ; prévoir un plan B.', 'INCIDENT', 'EN_COURS', 'CRITIQUE', '2026-12-10', '2026-12-23',
 5.0, 2.5, 'incident,logistique,urgence,fournisseur', 1, 4,
 NULL, NULL, 3,
 'BLOQUANTE', 'Rupture de stock chez le prestataire audiovisuel', TRUE, NULL, NULL, TRUE),

('Lenteur critique lors de l''export des factures clients', 'Le portail met plus de 15 secondes à exporter les rapports mensuels en période de pic.', 'INCIDENT', 'A_FAIRE', 'HAUTE', '2026-12-18', '2026-12-27',
 6.0, 0.0, 'incident,it,performance,mysql', 3, 2,
 NULL, NULL, 3,
 'MAJEURE', 'Requête SQL non indexée et traitement synchrone', TRUE, NULL, NULL, TRUE),

('Erreur d''impression sur le premier lot de flyers', 'Décalage de couleur sur le logo EcoStyle avant distribution en boutique.', 'INCIDENT', 'TERMINEE', 'MOYENNE', '2026-11-28', '2026-12-06',
 3.0, 3.0, 'incident,marketing,qualite', 2, 3,
 NULL, NULL, 3,
 'MINEURE', 'Profil colorimétrique RVB au lieu de CMJN', FALSE, NULL, NULL, TRUE),

-- Tâches Livrable / Jalon (LIVRABLE)
('Dossier de sponsoring et présentation comité direction', 'Rédiger la plaquette partenaires PDF et présenter le budget prévisionnel à la direction.', 'LIVRABLE', 'TERMINEE', 'HAUTE', '2026-11-02', '2026-11-20',
 6.5, 6.5, 'livrable,presentation,budget,admin', 1, 1,
 NULL, NULL, 3,
 NULL, NULL, FALSE,
 'Présentation & Budget PDF', 'https://drive.emsi.ma/forum-2027/dossier-sponsors.pdf', TRUE),

('Guide d''accueil RH & Réunion de passation équipe', 'Finaliser le livret d''intégration des nouveaux collaborateurs et animer la session de lancement.', 'LIVRABLE', 'A_FAIRE', 'MOYENNE', '2026-12-20', '2027-01-19',
 5.0, 1.0, 'livrable,rh,formation,reunion', 3, 5,
 NULL, NULL, 3,
 NULL, NULL, FALSE,
 'Livret PDF & Réunion', 'docs/onboarding_rh_2027.pdf', TRUE);

INSERT INTO commentaires (tache_id, auteur_nom, contenu, date_creation, genere_par_ia) VALUES
(6, 'Assistant IA SmartTask', 'ALERTE ÉCHÉANCE : Cet incident BLOQUANT impacte directement le Forum 2027. Recommandation : activer immédiatement le devis de secours avec Amina El Fassi.', '2026-12-28 11:30:00', TRUE),
(2, 'Salma Chraibi', 'Les 10 premiers visuels EcoStyle sont validés, reste à programmer les posts LinkedIn.', '2026-12-27 16:10:00', FALSE),
(3, 'Youssef Bennani', 'Sauvegarde automatique MySQL testée avec succès sur l''environnement XAMPP.', '2026-12-26 14:45:00', FALSE);
