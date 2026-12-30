package ma.emsi.taskmanager.dao;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.util.AppConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Gestionnaire centralisé de connexion JDBC MySQL (XAMPP).
 * Centralise l'URL, l'utilisateur et le mot de passe en un seul point (Chapitre 5 — JDBC)
 * et initialise ou met à jour automatiquement le schéma si la base n'est pas encore prête.
 */
public final class DatabaseConnection {

    private static volatile boolean baseInitialisee = false;

    private DatabaseConnection() {
    }

    /**
     * Ouvre et retourne une nouvelle connexion JDBC vers la base MySQL gestion_taches.
     */
    public static Connection getConnection() throws SQLException {
        if (!baseInitialisee) {
            initialiserBaseSiNecessaire();
        }
        return DriverManager.getConnection(
                AppConfig.getJdbcDatabaseUrl(),
                AppConfig.getDbUser(),
                AppConfig.getDbPassword()
        );
    }

    /**
     * Vérifie que le serveur MySQL XAMPP répond correctement.
     */
    public static boolean testerConnexion() {
        try (Connection cnx = getConnection()) {
            return cnx.isValid(2);
        } catch (SQLException | AccesDonneesException e) {
            return false;
        }
    }

    /**
     * Crée automatiquement la base gestion_taches, ses tables et ses données initiales
     * si elles n'existent pas encore (ou met à jour automatiquement le schéma si une ancienne
     * structure de table taches est détectée).
     */
    public static synchronized void initialiserBaseSiNecessaire() {
        if (baseInitialisee) {
            return;
        }
        String nomBase = AppConfig.getDbName();
        try (Connection cnxServeur = DriverManager.getConnection(
                AppConfig.getJdbcServerUrl(),
                AppConfig.getDbUser(),
                AppConfig.getDbPassword());
             Statement st = cnxServeur.createStatement()) {

            st.executeUpdate("CREATE DATABASE IF NOT EXISTS " + nomBase
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException e) {
            throw new AccesDonneesException(
                    "Impossible de joindre MySQL (vérifiez que MySQL est démarré dans XAMPP sur le port "
                            + AppConfig.getDbPort() + ") : " + e.getMessage(), e);
        }

        baseInitialisee = true;

        try (Connection cnxBase = DriverManager.getConnection(
                AppConfig.getJdbcDatabaseUrl(),
                AppConfig.getDbUser(),
                AppConfig.getDbPassword())) {

            creerTablesSiAbsentes(cnxBase);

            // Si une ancienne version de la table taches existe sans la colonne universelle "domaine",
            // réinitialise proprement vers le nouveau schéma universel.
            if (!colonneExiste(cnxBase, "taches", "domaine")) {
                reinitialiserDepuisScriptSql();
                return;
            }

            if (tableProjetsEstVide(cnxBase)) {
                chargerDonneesInitialesDepuisScript(cnxBase);
            }
        } catch (SQLException e) {
            baseInitialisee = false;
            throw new AccesDonneesException("Erreur lors de l'initialisation des tables MySQL : " + e.getMessage(), e);
        }
    }

    /**
     * Réinitialise complètement la base à partir du fichier sql/schema_mysql.sql.
     */
    public static synchronized void reinitialiserDepuisScriptSql() {
        Path cheminScript = Paths.get("sql", "schema_mysql.sql");
        if (!Files.exists(cheminScript)) {
            throw new AccesDonneesException("Fichier SQL introuvable : " + cheminScript.toAbsolutePath());
        }
        try (Connection cnx = DriverManager.getConnection(
                AppConfig.getJdbcServerUrl(),
                AppConfig.getDbUser(),
                AppConfig.getDbPassword())) {
            executerScriptSql(cnx, cheminScript, false);
            baseInitialisee = true;
        } catch (SQLException | IOException e) {
            throw new AccesDonneesException("Échec de l'exécution de sql/schema_mysql.sql : " + e.getMessage(), e);
        }
    }

    private static void creerTablesSiAbsentes(Connection cnx) throws SQLException {
        try (Statement st = cnx.createStatement()) {
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS projets (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    code VARCHAR(30) NOT NULL UNIQUE,
                    nom VARCHAR(150) NOT NULL,
                    description TEXT,
                    date_debut DATE NOT NULL,
                    date_echeance DATE NOT NULL,
                    budget_heures DOUBLE NOT NULL DEFAULT 40.0,
                    statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF',
                    jalons_texte TEXT
                ) DEFAULT CHARSET = utf8mb4
                """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS membres (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    nom VARCHAR(120) NOT NULL,
                    email VARCHAR(150) NOT NULL UNIQUE,
                    role VARCHAR(80) NOT NULL,
                    capacite_hebdo DOUBLE NOT NULL DEFAULT 35.0,
                    competences VARCHAR(500) NOT NULL DEFAULT ''
                ) DEFAULT CHARSET = utf8mb4
                """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS taches (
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
                    domaine VARCHAR(80) NULL,
                    contexte_lieu VARCHAR(120) NULL,
                    points_effort INT NOT NULL DEFAULT 3,
                    severite VARCHAR(25) NULL,
                    cause_probable VARCHAR(180) NULL,
                    impact_bloquant BOOLEAN NOT NULL DEFAULT FALSE,
                    type_livrable VARCHAR(80) NULL,
                    lien_ressource VARCHAR(255) NULL,
                    validation_requise BOOLEAN NOT NULL DEFAULT TRUE,
                    CONSTRAINT fk_tache_projet FOREIGN KEY (projet_id) REFERENCES projets(id) ON DELETE CASCADE,
                    CONSTRAINT fk_tache_membre FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE SET NULL
                ) DEFAULT CHARSET = utf8mb4
                """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS commentaires (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    tache_id INT NOT NULL,
                    auteur_nom VARCHAR(120) NOT NULL,
                    contenu TEXT NOT NULL,
                    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    genere_par_ia BOOLEAN NOT NULL DEFAULT FALSE,
                    CONSTRAINT fk_commentaire_tache FOREIGN KEY (tache_id) REFERENCES taches(id) ON DELETE CASCADE
                ) DEFAULT CHARSET = utf8mb4
                """);
        }
    }

    private static boolean colonneExiste(Connection cnx, String table, String colonne) throws SQLException {
        String sql = """
            SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND COLUMN_NAME = ?
            """;
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, AppConfig.getDbName());
            ps.setString(2, table);
            ps.setString(3, colonne);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean tableProjetsEstVide(Connection cnx) throws SQLException {
        String sql = "SELECT COUNT(*) FROM projets";
        try (PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    private static void chargerDonneesInitialesDepuisScript(Connection cnx) {
        Path cheminScript = Paths.get("sql", "schema_mysql.sql");
        if (!Files.exists(cheminScript)) {
            return;
        }
        try {
            executerScriptSql(cnx, cheminScript, true);
        } catch (IOException | SQLException ignored) {
        }
    }

    private static void executerScriptSql(Connection cnx, Path cheminScript, boolean uniquementInserts)
            throws IOException, SQLException {
        String contenu = Files.readString(cheminScript, StandardCharsets.UTF_8);
        StringBuilder instructionCourante = new StringBuilder();
        for (String ligne : contenu.split("\\R")) {
            String propre = ligne.trim();
            if (propre.isEmpty() || propre.startsWith("--")) {
                continue;
            }
            instructionCourante.append(ligne).append('\n');
            if (propre.endsWith(";")) {
                String sql = instructionCourante.toString().trim();
                sql = sql.substring(0, sql.length() - 1).trim();
                instructionCourante.setLength(0);
                if (sql.isEmpty()) {
                    continue;
                }
                if (uniquementInserts && !sql.toUpperCase().startsWith("INSERT")) {
                    continue;
                }
                try (Statement st = cnx.createStatement()) {
                    st.execute(sql);
                }
            }
        }
    }
}
