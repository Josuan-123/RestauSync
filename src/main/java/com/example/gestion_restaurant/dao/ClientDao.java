package com.example.gestion_restaurant.dao;

import com.example.gestion_restaurant.config.DatabaseConnect;
import com.example.gestion_restaurant.model.Clients;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Persistance JDBC des clients (couche Model de l'architecture MVC). */
public class ClientDao {
    public List<Clients> findAll(String search) throws SQLException {
        List<Clients> result = new ArrayList<>();
        String pattern = "%" + search + "%";
        try (Connection c = DatabaseConnect.getConnection();
             PreparedStatement s = c.prepareStatement("SELECT id_client, nom, prenom, email, telephone FROM clients " +
                     "WHERE ? = '' OR nom ILIKE ? OR prenom ILIKE ? OR email ILIKE ? OR telephone ILIKE ? ORDER BY nom, prenom LIMIT 500")) {
            s.setString(1, search); for (int i = 2; i <= 5; i++) s.setString(i, pattern);
            try (ResultSet r = s.executeQuery()) { while (r.next()) result.add(map(r)); }
        }
        return result;
    }
    public Clients findById(int id) throws SQLException {
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement(
                "SELECT id_client, nom, prenom, email, telephone FROM clients WHERE id_client = ?")) {
            s.setInt(1, id); try (ResultSet r = s.executeQuery()) { return r.next() ? map(r) : null; }
        }
    }
    public boolean delete(int id) throws SQLException {
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement("DELETE FROM clients WHERE id_client = ?")) {
            s.setInt(1, id); return s.executeUpdate() > 0;
        }
    }
    public boolean save(Clients client) throws SQLException {
        boolean create = client.getId() < 1;
        String sql = create ? "INSERT INTO clients (nom, prenom, email, telephone) VALUES (?, ?, ?, ?)" :
                "UPDATE clients SET nom = ?, prenom = ?, email = ?, telephone = ? WHERE id_client = ?";
        try (Connection c = DatabaseConnect.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, client.getNom()); s.setString(2, client.getPrenom()); s.setString(3, client.getEmail()); s.setString(4, client.getTelephone());
            if (!create) s.setInt(5, client.getId());
            return s.executeUpdate() > 0;
        }
    }
    private Clients map(ResultSet r) throws SQLException {
        Clients x = new Clients(); x.setId(r.getInt("id_client")); x.setNom(r.getString("nom")); x.setPrenom(r.getString("prenom"));
        x.setEmail(r.getString("email")); x.setTelephone(r.getString("telephone")); return x;
    }
}
