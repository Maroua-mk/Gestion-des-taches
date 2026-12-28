package ma.emsi.taskmanager.generic;

/**
 * Enveloppe générique typée pour les résultats produits par l'Assistant IA
 * (Gemini Cloud ou moteur heuristique local).
 *
 * @param <T> type de la charge utile retournée par l'IA
 */
public class ResultatIA<T> {

    private final T contenu;
    private final String moteurUtilise;
    private final long dureeMs;
    private final boolean modeCloud;

    public ResultatIA(T contenu, String moteurUtilise, long dureeMs, boolean modeCloud) {
        this.contenu = contenu;
        this.moteurUtilise = moteurUtilise;
        this.dureeMs = dureeMs;
        this.modeCloud = modeCloud;
    }

    public T getContenu() {
        return contenu;
    }

    public String getMoteurUtilise() {
        return moteurUtilise;
    }

    public long getDureeMs() {
        return dureeMs;
    }

    public boolean isModeCloud() {
        return modeCloud;
    }
}
