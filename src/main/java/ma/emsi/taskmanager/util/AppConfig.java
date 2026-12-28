package ma.emsi.taskmanager.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Configuration centralisée de l'application (Base MySQL XAMPP & Clé API Gemini).
 * Les constantes par défaut correspondent à XAMPP (localhost:3306, utilisateur root, mot de passe vide)
 * et peuvent être surchargées via data/config.properties ou les variables d'environnement.
 */
public final class AppConfig {

    public static final String DEFAULT_HOST = "localhost";
    public static final int DEFAULT_PORT = 3306;
    public static final String DEFAULT_DB_NAME = "gestion_taches";
    public static final String DEFAULT_DB_USER = "root";
    public static final String DEFAULT_DB_PASSWORD = "";
    public static final String DEFAULT_GEMINI_MODEL = "gemini-helium";

    private static final Path DOSSIER_DATA = Paths.get("data");
    private static final Path FICHIER_CONFIG = DOSSIER_DATA.resolve("config.properties");

    private static final Properties PROPS = new Properties();

    static {
        charger();
    }

    private AppConfig() {
    }

    public static synchronized void charger() {
        PROPS.clear();
        if (Files.exists(FICHIER_CONFIG)) {
            try (InputStream in = Files.newInputStream(FICHIER_CONFIG)) {
                PROPS.load(in);
            } catch (IOException ignored) {
                // Conserve les valeurs par défaut si le fichier est illisible
            }
        }
    }

    public static synchronized void sauvegarder() {
        try {
            Files.createDirectories(DOSSIER_DATA);
            try (OutputStream out = Files.newOutputStream(FICHIER_CONFIG)) {
                PROPS.store(out, "SmartTask Manager - Configuration MySQL XAMPP & Gemini IA");
            }
        } catch (IOException ignored) {
        }
    }

    public static String getDbHost() {
        return lireValeur("db.host", "DB_HOST", DEFAULT_HOST);
    }

    public static int getDbPort() {
        String val = lireValeur("db.port", "DB_PORT", String.valueOf(DEFAULT_PORT));
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }

    public static String getDbName() {
        return lireValeur("db.name", "DB_NAME", DEFAULT_DB_NAME);
    }

    public static String getDbUser() {
        return lireValeur("db.user", "DB_USER", DEFAULT_DB_USER);
    }

    public static String getDbPassword() {
        return lireValeur("db.password", "DB_PASSWORD", DEFAULT_DB_PASSWORD);
    }

    public static String getJdbcServerUrl() {
        return "jdbc:mysql://" + getDbHost() + ":" + getDbPort()
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8";
    }

    public static String getJdbcDatabaseUrl() {
        return "jdbc:mysql://" + getDbHost() + ":" + getDbPort() + "/" + getDbName()
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8";
    }

    public static String getGeminiApiKey() {
        return lireValeur("gemini.api.key", "GEMINI_API_KEY", "");
    }

    public static synchronized void setGeminiApiKey(String apiKey) {
        PROPS.setProperty("gemini.api.key", apiKey != null ? apiKey.trim() : "");
        sauvegarder();
    }

    public static String getGeminiModel() {
        return lireValeur("gemini.model", "GEMINI_MODEL", DEFAULT_GEMINI_MODEL);
    }

    public static synchronized void setGeminiModel(String model) {
        if (model != null && !model.isBlank()) {
            PROPS.setProperty("gemini.model", model.trim());
            sauvegarder();
        }
    }

    public static Path getDossierData() {
        return DOSSIER_DATA;
    }

    private static String lireValeur(String cleProp, String cleEnv, String defaut) {
        String depuisProps = PROPS.getProperty(cleProp);
        if (depuisProps != null && !depuisProps.isBlank()) {
            return depuisProps.trim();
        }
        String depuisEnv = System.getenv(cleEnv);
        if (depuisEnv != null && !depuisEnv.isBlank()) {
            return depuisEnv.trim();
        }
        return defaut;
    }
}
