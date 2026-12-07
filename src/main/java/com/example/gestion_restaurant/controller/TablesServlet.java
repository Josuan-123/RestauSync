package com.example.gestion_restaurant.controller;

import com.example.gestion_restaurant.config.DatabaseConnect;
import com.example.gestion_restaurant.model.*;
import com.example.gestion_restaurant.security.Csrf;
import com.example.gestion_restaurant.security.PasswordUtil;
import com.example.gestion_restaurant.util.Html;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.example.gestion_restaurant.model.RestaurantTable;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@WebServlet(name = "TablesServlet", urlPatterns = "/Tables")
public class TablesServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<RestaurantTable> tables = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id_table, numero_table, capacite, etat FROM tables_restaurant ORDER BY numero_table");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                RestaurantTable table = new RestaurantTable();
                table.setId(rows.getLong("id_table")); table.setNumber(rows.getInt("numero_table"));
                table.setCapacity(rows.getInt("capacite")); table.setStatus(rows.getString("etat"));
                tables.add(table);
            }
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger la salle", ex);
            request.setAttribute("databaseUnavailable", true);
        }
        request.setAttribute("restaurantTables", tables);
        request.setAttribute("activeNav", "tables");
        request.getRequestDispatcher("/Tables.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String action = request.getParameter("action");
        try (Connection connection = DatabaseConnect.getConnection()) {
            if ("status".equals(action)) {
                long id = parseId(request.getParameter("id"));
                String status = request.getParameter("status");
                if (!"DISPONIBLE".equals(status) && !"INDISPONIBLE".equals(status)) {
                    redirect(request, response, "/Tables?error=invalid"); return;
                }
                if ("DISPONIBLE".equals(status)) {
                    try (PreparedStatement check = connection.prepareStatement(
                            "SELECT 1 FROM commandes WHERE id_table = ? AND statut = 'OUVERTE' " +
                            "UNION ALL SELECT 1 FROM reservations WHERE id_table = ? AND date_reservation = CURRENT_DATE " +
                            "AND statut <> 'ANNULEE' AND heure BETWEEN (CURRENT_TIME - INTERVAL '2 hour') " +
                            "AND (CURRENT_TIME + INTERVAL '2 hour') LIMIT 1")) {
                        check.setLong(1, id); check.setLong(2, id);
                        try (ResultSet row = check.executeQuery()) {
                            if (row.next()) { redirect(request, response, "/Tables?error=table_in_use"); return; }
                        }
                    }
                }
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE tables_restaurant SET etat = ? WHERE id_table = ?")) {
                    update.setString(1, status); update.setLong(2, id);
                    if (update.executeUpdate() == 0) { redirect(request, response, "/Tables?error=not_found"); return; }
                }
                redirect(request, response, "/Tables?success=updated"); return;
            }
            if ("delete".equals(action)) {
                long id = parseId(request.getParameter("id"));
                try (PreparedStatement check = connection.prepareStatement(
                        "SELECT 1 FROM reservations WHERE id_table = ? UNION ALL " +
                        "SELECT 1 FROM commandes WHERE id_table = ? LIMIT 1")) {
                    check.setLong(1, id); check.setLong(2, id);
                    try (ResultSet row = check.executeQuery()) {
                        if (row.next()) { redirect(request, response, "/Tables?error=table_in_use"); return; }
                    }
                }
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM tables_restaurant WHERE id_table = ?")) {
                    delete.setLong(1, id);
                    if (delete.executeUpdate() == 0) { redirect(request, response, "/Tables?error=not_found"); return; }
                }
                redirect(request, response, "/Tables?success=deleted"); return;
            }
            int number = Integer.parseInt(request.getParameter("numero_table"));
            int capacity = Integer.parseInt(request.getParameter("capacite"));
            if (number < 1 || number > 999 || capacity < 1 || capacity > 30) {
                redirect(request, response, "/Tables?error=invalid"); return;
            }
            try (PreparedStatement check = connection.prepareStatement(
                    "SELECT 1 FROM tables_restaurant WHERE numero_table = ? LIMIT 1")) {
                check.setInt(1, number);
                try (ResultSet row = check.executeQuery()) {
                    if (row.next()) { redirect(request, response, "/Tables?error=duplicate"); return; }
                }
            }
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO tables_restaurant (numero_table, capacite, etat) VALUES (?, ?, 'DISPONIBLE')")) {
                insert.setInt(1, number); insert.setInt(2, capacity); insert.executeUpdate();
            }
            redirect(request, response, "/Tables?success=created");
        } catch (java.sql.SQLException ex) {
            getServletContext().log("Impossible de modifier la salle", ex);
            redirect(request, response, "23503".equals(ex.getSQLState()) ? "/Tables?error=table_in_use" : "/Tables?error=db_unavailable");
        } catch (Exception ex) {
            redirect(request, response, "/Tables?error=invalid");
        }
    }

    private long parseId(String value) { long id = Long.parseLong(value); if (id < 1) throw new IllegalArgumentException(); return id; }
    private void redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(request.getContextPath() + path);
    }
}
