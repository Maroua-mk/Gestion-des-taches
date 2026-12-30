package ma.emsi.taskmanager.dao;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.generic.Repository;
import ma.emsi.taskmanager.model.Priorite;
import ma.emsi.taskmanager.model.SeveriteIncident;
import ma.emsi.taskmanager.model.StatutTache;
import ma.emsi.taskmanager.model.Tache;
import ma.emsi.taskmanager.model.TacheIncident;
import ma.emsi.taskmanager.model.TacheLivrable;
import ma.emsi.taskmanager.model.TacheStandard;
import ma.emsi.taskmanager.model.TypeTache;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * DAO JDBC polymorphe pour la hiérarchie universelle Tache
 * (TacheStandard, TacheIncident, TacheLivrable).
 * Toutes les requêtes utilisent PreparedStatement (?) et try-with-resources.
 */
public class TacheDao implements Repository<Tache, Integer> {

    private static final String COLONNES = """
        id, titre, description, type_tache, statut, priorite, date_creation, date_echeance,
        duree_estimee_heures, heures_passees, tags, projet_id, membre_id,
        domaine, contexte_lieu, points_effort,
        severite, cause_probable, impact_bloquant,
        type_livrable, lien_ressource, validation_requise
        """;

    @Override
    public List<Tache> findAll() {
        String sql = "SELECT " + COLONNES + " FROM taches ORDER BY id";
        List<Tache> liste = new ArrayList<>();
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                liste.add(versTache(rs));
            }
            return liste;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors du chargement des tâches : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Tache> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT " + COLONNES + " FROM taches WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(versTache(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la recherche de la tâche #" + id + " : " + e.getMessage(), e);
        }
    }

    public List<Tache> findByProjetId(int projetId) {
        String sql = "SELECT " + COLONNES + " FROM taches WHERE projet_id = ? ORDER BY id";
        List<Tache> liste = new ArrayList<>();
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, projetId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(versTache(rs));
                }
                return liste;
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la lecture des tâches du projet #" + projetId, e);
        }
    }

    @Override
    public Tache sauvegarder(Tache tache) {
        if (tache.getId() == null) {
            return inserer(tache);
        }
        mettreAJour(tache);
        return tache;
    }

    private Tache inserer(Tache tache) {
        String sql = """
            INSERT INTO taches (
                titre, description, type_tache, statut, priorite, date_creation, date_echeance,
                duree_estimee_heures, heures_passees, tags, projet_id, membre_id,
                domaine, contexte_lieu, points_effort,
                severite, cause_probable, impact_bloquant,
                type_livrable, lien_ressource, validation_requise
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            remplirParametres(ps, tache);
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    tache.setId(cles.getInt(1));
                }
            }
            return tache;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de l'insertion de la tâche : " + e.getMessage(), e);
        }
    }

    public boolean mettreAJour(Tache tache) {
        String sql = """
            UPDATE taches SET
                titre = ?, description = ?, type_tache = ?, statut = ?, priorite = ?,
                date_creation = ?, date_echeance = ?, duree_estimee_heures = ?, heures_passees = ?,
                tags = ?, projet_id = ?, membre_id = ?,
                domaine = ?, contexte_lieu = ?, points_effort = ?,
                severite = ?, cause_probable = ?, impact_bloquant = ?,
                type_livrable = ?, lien_ressource = ?, validation_requise = ?
            WHERE id = ?
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            remplirParametres(ps, tache);
            ps.setInt(22, tache.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la mise à jour de la tâche : " + e.getMessage(), e);
        }
    }

    public boolean modifierStatutEtHeures(int id, StatutTache statut, double heuresPassees) {
        String sql = "UPDATE taches SET statut = ?, heures_passees = ? WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setDouble(2, heuresPassees);
            ps.setInt(3, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors du changement de statut de la tâche #" + id, e);
        }
    }

    @Override
    public boolean supprimer(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM taches WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la suppression de la tâche #" + id, e);
        }
    }

    private void remplirParametres(PreparedStatement ps, Tache tache) throws SQLException {
        ps.setString(1, tache.getTitre());
        ps.setString(2, tache.getDescription());
        ps.setString(3, tache.getTypeTache().name());
        ps.setString(4, tache.getStatut().name());
        ps.setString(5, tache.getPriorite().name());
        ps.setDate(6, Date.valueOf(tache.getDateCreation()));
        ps.setDate(7, Date.valueOf(tache.getDateEcheance()));
        ps.setDouble(8, tache.getDureeEstimeeHeures());
        ps.setDouble(9, tache.getHeuresPassees());
        ps.setString(10, tache.getTagsCsv());
        ps.setInt(11, tache.getProjetId());
        if (tache.getMembreId() != null) {
            ps.setInt(12, tache.getMembreId());
        } else {
            ps.setNull(12, Types.INTEGER);
        }

        // Réinitialisation par défaut des colonnes spécifiques
        ps.setNull(13, Types.VARCHAR);
        ps.setNull(14, Types.VARCHAR);
        ps.setInt(15, 3);
        ps.setNull(16, Types.VARCHAR);
        ps.setNull(17, Types.VARCHAR);
        ps.setBoolean(18, false);
        ps.setNull(19, Types.VARCHAR);
        ps.setNull(20, Types.VARCHAR);
        ps.setBoolean(21, true);

        if (tache instanceof TacheStandard std) {
            ps.setString(13, std.getDomaine());
            ps.setString(14, std.getContexteLieu());
            ps.setInt(15, std.getPointsEffort());
        } else if (tache instanceof TacheIncident inc) {
            ps.setString(16, inc.getSeverite().name());
            ps.setString(17, inc.getCauseProbable());
            ps.setBoolean(18, inc.isImpactBloquant());
        } else if (tache instanceof TacheLivrable liv) {
            ps.setString(19, liv.getTypeLivrable());
            ps.setString(20, liv.getLienRessource());
            ps.setBoolean(21, liv.isValidationRequise());
        }
    }

    private Tache versTache(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String titre = rs.getString("titre");
        String description = rs.getString("description");
        TypeTache type = TypeTache.valueOf(rs.getString("type_tache"));
        StatutTache statut = StatutTache.valueOf(rs.getString("statut"));
        Priorite priorite = Priorite.valueOf(rs.getString("priorite"));
        LocalDate dateCreation = rs.getObject("date_creation", LocalDate.class);
        LocalDate dateEcheance = rs.getObject("date_echeance", LocalDate.class);
        double dureeEstimee = rs.getDouble("duree_estimee_heures");
        double heuresPassees = rs.getDouble("heures_passees");
        Set<String> tags = Tache.parserTags(rs.getString("tags"));
        int projetId = rs.getInt("projet_id");
        int membreRaw = rs.getInt("membre_id");
        Integer membreId = rs.wasNull() ? null : membreRaw;

        return switch (type) {
            case STANDARD -> new TacheStandard(
                    id, titre, description, statut, priorite, dateCreation, dateEcheance,
                    dureeEstimee, heuresPassees, tags, projetId, membreId,
                    rs.getString("domaine"),
                    rs.getString("contexte_lieu"),
                    rs.getInt("points_effort")
            );
            case INCIDENT -> {
                String sevTxt = rs.getString("severite");
                SeveriteIncident sev = (sevTxt != null && !sevTxt.isBlank())
                        ? SeveriteIncident.valueOf(sevTxt)
                        : SeveriteIncident.MAJEURE;
                yield new TacheIncident(
                        id, titre, description, statut, priorite, dateCreation, dateEcheance,
                        dureeEstimee, heuresPassees, tags, projetId, membreId,
                        sev,
                        rs.getString("cause_probable"),
                        rs.getBoolean("impact_bloquant")
                );
            }
            case LIVRABLE -> new TacheLivrable(
                    id, titre, description, statut, priorite, dateCreation, dateEcheance,
                    dureeEstimee, heuresPassees, tags, projetId, membreId,
                    rs.getString("type_livrable"),
                    rs.getString("lien_ressource"),
                    rs.getBoolean("validation_requise")
            );
        };
    }
}
