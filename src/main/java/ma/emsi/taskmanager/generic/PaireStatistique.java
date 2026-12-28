package ma.emsi.taskmanager.generic;

import java.util.Objects;

/**
 * Classe générique à deux paramètres de type avec borne sur la valeur comparable.
 * Permet d'associer une clé métier (ex: Membre, Catégorie) à un indicateur chiffré triable sans cast.
 *
 * @param <K> type de l'étiquette / clé
 * @param <V> type de la valeur (doit implémenter Comparable)
 */
public class PaireStatistique<K, V extends Comparable<V>> implements Comparable<PaireStatistique<K, V>> {

    private final K cle;
    private final V valeur;

    public PaireStatistique(K cle, V valeur) {
        this.cle = Objects.requireNonNull(cle, "La clé ne peut pas être nulle");
        this.valeur = Objects.requireNonNull(valeur, "La valeur ne peut pas être nulle");
    }

    public K getCle() {
        return cle;
    }

    public V getValeur() {
        return valeur;
    }

    @Override
    public int compareTo(PaireStatistique<K, V> autre) {
        return this.valeur.compareTo(autre.valeur);
    }

    @Override
    public String toString() {
        return cle + " -> " + valeur;
    }
}
