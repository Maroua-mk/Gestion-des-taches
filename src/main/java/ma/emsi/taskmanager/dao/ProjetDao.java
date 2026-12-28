package ma.emsi.taskmanager.dao;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.generic.Repository;
import ma.emsi.taskmanager.model.Projet;
import ma.emsi.taskmanager.model.StatutProjet;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO JDBC pour l'entité Projet (table MySQL : projets).
 * Utilise exclusivement PreparedStatement et try-with-resources.
 */
public class ProjetDao implements Repository<Projet, Integer> {

    @Override
    public List<Projet> findAll() {
        String sql = """
            SELECT id, code, nom, description, date_debut, date_echeance,
                   budget_heures, statut, jalons_texte
            FROM projets
            ORDER BY id
            """;
        List<Projet> projets = new ArrayList<>();
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                projets.add(versProjet(rs));
            }
            return projets;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la lecture des projets : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Projet> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = """
            SELECT id, code, nom, description, date_debut, date_echeance,
                   budget_heures, statut, jalons_texte
            FROM projets
            WHERE id = ?
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(versProjet(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la recherche du projet #" + id + " : " + e.getMessage(), e);
        }
    }

    public Optional<Projet> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String sql = """
            SELECT id, code, nom, description, date_debut, date_echeance,
                   budget_heures, statut, jalons_texte
            FROM projets
            WHERE UPPER(code) = UPPER(?)
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, code.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(versProjet(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la recherche du projet par code : " + e.getMessage(), e);
        }
    }

    @Override
    public Projet sauvegarder(Projet projet) {
        if (projet.getId() == null) {
            return inserer(projet);
        }
        mettreAJour(projet);
        return projet;
    }

    private Projet inserer(Projet projet) {
        String sql = """
            INSERT INTO projets (code, nom, description, date_debut, date_echeance,
                                 budget_heures, statut, jalons_texte)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            remplirParametres(ps, projet);
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    projet.setId(cles.getInt(1));
                }
            }
            return projet;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de l'ajout du projet : " + e.getMessage(), e);
        }
    }

    public boolean mettreAJour(Projet projet) {
        String sql = """
            UPDATE projets
            SET code = ?, nom = ?, description = ?, date_debut = ?, date_echeance = ?,
                budget_heures = ?, statut = ?, jalons_texte = ?
            WHERE id = ?
            """;
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            remplirParametres(ps, projet);
            ps.setInt(9, projet.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la modification du projet : " + e.getMessage(), e);
        }
    }

    @Override
    public boolean supprimer(Integer id) {
        if (id == null) {
            return false;
        }
        String sql = "DELETE FROM projets WHERE id = ?";
        try (Connection cnx = DatabaseConnection.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesDonneesException("Erreur lors de la suppression du projet #" + id + " : " + e.getMessage(), e);
        }
    }

    private void remplirParametres(PreparedStatement ps, Projet projet) throws SQLException {
        ps.setString(1, projet.getCode());
        ps.setString(2, projet.getNom());
        ps.setString(3, projet.getDescription() != null ? projet.getDescription() : "");
        ps.setDate(4, Date.valueOf(projet.getDateDebut()));
        ps.setDate(5, Date.valueOf(projet.getDateEcheance()));
        ps.setDouble(6, projet.getBudgetHeures());
        ps.setString(7, projet.getStatut().name());
        ps.setString(8, projet.encoderJalons());
    }

    private Projet versProjet(ResultSet rs) throws SQLException {
        LocalDate debut = rs.getObject("date_debut", LocalDate.class);
        LocalDate echeance = rs.getObject("date_echeance", LocalDate.class);
        StatutProjet statut = StatutProjet.valueOf(rs.getString("statut"));
        return new Projet.Builder(rs.getString("code"), rs.getString("nom"))
                .id(rs.getInt("id"))
                .description(rs.getString("description"))
                .dates(debut, echeance)
                .budgetHeures(rs.getDouble("budget_heures"))
                .statut(statut)
                .jalonsDepuisTexte(rs.getString("jalons_texte"))
                .build();
    }
}
