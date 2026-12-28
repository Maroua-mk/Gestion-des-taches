package ma.emsi.taskmanager.model;

/**
 * Interface métier définissant le contrat polymorphe d'évaluation et de planification
 * de tout élément de travail dans le système.
 */
public interface Planifiable {

    /**
     * Calcule la charge réelle pondérée (en heures) selon la nature spécifique de la tâche.
     */
    double calculerChargeEffective();

    /**
     * Calcule un score d'urgence sur 100+ combinant priorité, délai restant et critères métier.
     */
    int calculerScoreUrgence();

    /**
     * Indique si l'élément a dépassé sa date d'échéance sans être terminé.
     */
    boolean estEnRetard();

    /**
     * Retourne un diagnostic synthétique du niveau de risque.
     */
    String diagnostiquerRisque();
}
