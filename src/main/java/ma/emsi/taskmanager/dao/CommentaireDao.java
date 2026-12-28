package ma.emsi.taskmanager.dao;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.generic.Repository;
import ma.emsi.taskmanager.model.Commentaire;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO JDBC pour l'entité Commentaire (table MySQL : commentaires).
 */
public class CommentaireDao implements Repository<Commentaire, Integer> {

    @Override
    public List<Commentaire> findAll() {
        String sql = """
            SELECT id, tache_id, auteur_nom, contenu, date_creation, genere_par_ia
            FROM commentaires
            ORDER BY date_creation DESC, id DESC
            """;
        List<Commentaire> liste = new ArrayList<>();
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                liste.add(versCommentaire(rs));
            }
            return liste;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la lecture des commentaires : " + e.getMessage(), e);
        }
    }

    public List<Commentaire> findByTacheId(int tacheId) {
        String sql = """
            SELECT id, tache_id, auteur_nom, contenu, date_creation, genere_par_ia
            FROM commentaires
            WHERE tache_id = ?
            ORDER BY date_creation ASC, id ASC
            """;
        List<Commentaire> liste = new ArrayList<>();
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, tacheId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(versCommentaire(rs));
                }
                return liste;
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la lecture des commentaires de la tâche #" + tacheId, e);
        }
    }

    @Override
    public Optional<Commentaire> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = """
            SELECT id, tache_id, auteur_nom, contenu, date_creation, genere_par_ia
            FROM commentaires
            WHERE id = ?
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(versCommentaire(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la recherche du commentaire #" + id, e);
        }
    }

    @Override
    public Commentaire sauvegarder(Commentaire commentaire) {
        String sql = """
            INSERT INTO commentaires (tache_id, auteur_nom, contenu, date_creation, genere_par_ia)
            VALUES (?, ?, ?, ?, ?)
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, commentaire.getTacheId());
            ps.setString(2, commentaire.getAuteurNom());
            ps.setString(3, commentaire.getContenu());
            ps.setTimestamp(4, Timestamp.valueOf(
                    commentaire.getDateCreation() != null ? commentaire.getDateCreation() : LocalDateTime.now()));
            ps.setBoolean(5, commentaire.isGenereParIA());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    commentaire.setId(cles.getInt(1));
                }
            }
            return commentaire;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de l'ajout du commentaire : " + e.getMessage(), e);
        }
    }

    @Override
    public boolean supprimer(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM commentaires WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la suppression du commentaire #" + id, e);
        }
    }

    private Commentaire versCommentaire(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("date_creation");
        LocalDateTime dt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();
        return new Commentaire(
                rs.getInt("id"),
                rs.getInt("tache_id"),
                rs.getString("auteur_nom"),
                rs.getString("contenu"),
                dt,
                rs.getBoolean("genere_par_ia")
        );
    }
}
