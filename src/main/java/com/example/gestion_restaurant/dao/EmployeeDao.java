package com.example.gestion_restaurant.dao;

import com.example.gestion_restaurant.config.DatabaseConnect;
import com.example.gestion_restaurant.model.Employees;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Persistance JDBC de l'equipe. */
public class EmployeeDao {
    public List<Employees> findAll(String search) throws SQLException {
        List<Employees> result = new ArrayList<>(); String pattern = "%" + search + "%";
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement(
                "SELECT id_employe, nom, prenom, role, email FROM employes WHERE ? = '' OR nom ILIKE ? OR prenom ILIKE ? OR role ILIKE ? OR email ILIKE ? ORDER BY nom, prenom LIMIT 500")) {
            s.setString(1, search); for (int i = 2; i <= 5; i++) s.setString(i, pattern);
            try (ResultSet r = s.executeQuery()) { while (r.next()) result.add(map(r)); }
        } return result;
    }
    public Employees findById(int id) throws SQLException {
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement("SELECT id_employe, nom, prenom, role, email FROM employes WHERE id_employe = ?")) {
            s.setInt(1, id); try (ResultSet r = s.executeQuery()) { return r.next() ? map(r) : null; }
        }
    }
    public boolean delete(int id) throws SQLException {
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement("DELETE FROM employes WHERE id_employe = ?")) { s.setInt(1, id); return s.executeUpdate() > 0; }
    }
    public boolean save(Employees e) throws SQLException {
        boolean create = e.getId() < 1;
        String sql = create ? "INSERT INTO employes (nom, prenom, role, email) VALUES (?, ?, ?, ?)" : "UPDATE employes SET nom = ?, prenom = ?, role = ?, email = ? WHERE id_employe = ?";
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, e.getNom()); s.setString(2, e.getPrenom()); s.setString(3, e.getRole()); s.setString(4, e.getEmail()); if (!create) s.setInt(5, e.getId()); return s.executeUpdate() > 0;
        }
    }
    private Employees map(ResultSet r) throws SQLException {
        Employees e = new Employees(); e.setId(r.getInt("id_employe")); e.setNom(r.getString("nom")); e.setPrenom(r.getString("prenom")); e.setRole(r.getString("role")); e.setEmail(r.getString("email")); return e;
    }
}
