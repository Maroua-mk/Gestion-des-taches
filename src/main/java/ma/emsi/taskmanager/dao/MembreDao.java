package ma.emsi.taskmanager.dao;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.generic.Repository;
import ma.emsi.taskmanager.model.Membre;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO JDBC pour l'entité Membre (table MySQL : membres).
 */
public class MembreDao implements Repository<Membre, Integer> {

    @Override
    public List<Membre> findAll() {
        String sql = "SELECT id, nom, email, role, capacite_hebdo, competences FROM membres ORDER BY id";
        List<Membre> membres = new ArrayList<>();
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                membres.add(versMembre(rs));
            }
            return membres;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la lecture des membres : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Membre> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT id, nom, email, role, capacite_hebdo, competences FROM membres WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(versMembre(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la recherche du membre #" + id + " : " + e.getMessage(), e);
        }
    }

    @Override
    public Membre sauvegarder(Membre membre) {
        if (membre.getId() == null) {
            return inserer(membre);
        }
        mettreAJour(membre);
        return membre;
    }

    private Membre inserer(Membre membre) {
        String sql = """
            INSERT INTO membres (nom, email, role, capacite_hebdo, competences)
            VALUES (?, ?, ?, ?, ?)
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, membre.getNom());
            ps.setString(2, membre.getEmail());
            ps.setString(3, membre.getRole());
            ps.setDouble(4, membre.getCapaciteHebdoHeures());
            ps.setString(5, membre.getCompetencesCsv());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    membre.setId(cles.getInt(1));
                }
            }
            return membre;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de l'ajout du membre : " + e.getMessage(), e);
        }
    }

    public boolean mettreAJour(Membre membre) {
        String sql = """
            UPDATE membres
            SET nom = ?, email = ?, role = ?, capacite_hebdo = ?, competences = ?
            WHERE id = ?
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, membre.getNom());
            ps.setString(2, membre.getEmail());
            ps.setString(3, membre.getRole());
            ps.setDouble(4, membre.getCapaciteHebdoHeures());
            ps.setString(5, membre.getCompetencesCsv());
            ps.setInt(6, membre.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la mise à jour du membre : " + e.getMessage(), e);
        }
    }

    @Override
    public boolean supprimer(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM membres WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la suppression du membre #" + id + " : " + e.getMessage(), e);
        }
    }

    private Membre versMembre(ResultSet rs) throws SQLException {
        return new Membre(
                rs.getInt("id"),
                rs.getString("nom"),
                rs.getString("email"),
                rs.getString("role"),
                rs.getDouble("capacite_hebdo"),
                Membre.parserCompetences(rs.getString("competences"))
        );
    }
}
