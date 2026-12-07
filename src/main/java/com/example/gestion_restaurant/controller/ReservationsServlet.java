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
import com.example.gestion_restaurant.model.Reservation;
import com.example.gestion_restaurant.model.RestaurantTable;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@WebServlet(name = "ReservationsServlet", urlPatterns = "/Reservations")
public class ReservationsServlet extends HttpServlet {
    private static final List<String> STATUSES = java.util.Arrays.asList("EN_ATTENTE", "CONFIRMEE", "HONOREE", "ANNULEE");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<Reservation> reservations = new ArrayList<>();
        List<RestaurantTable> availableTables = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT r.id_reservation, r.client_name, r.telephone, r.date_reservation, r.heure, r.nombre_personnes, r.statut, r.notes, " +
                     "r.id_table, COALESCE(t.numero_table, 0) AS numero_table " +
                     "FROM reservations r LEFT JOIN tables_restaurant t ON t.id_table = r.id_table " +
                     "ORDER BY r.date_reservation DESC, r.heure DESC LIMIT 500");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                Reservation reservation = new Reservation();
                reservation.setId(rows.getLong("id_reservation"));
                reservation.setClientName(rows.getString("client_name"));
                reservation.setTelephone(rows.getString("telephone"));
                reservation.setDate(rows.getDate("date_reservation").toLocalDate().toString());
                reservation.setTime(rows.getTime("heure").toLocalTime().toString());
                reservation.setGuests(rows.getInt("nombre_personnes"));
                reservation.setStatus(rows.getString("statut"));
                reservation.setNotes(rows.getString("notes"));
                reservation.setTableId(rows.getLong("id_table"));
                reservation.setTableNumber(rows.getInt("numero_table"));
                reservations.add(reservation);
            }
            try (PreparedStatement tableQuery = connection.prepareStatement(
                    "SELECT id_table, numero_table, capacite, etat FROM tables_restaurant " +
                    "WHERE etat = 'DISPONIBLE' ORDER BY numero_table");
                 ResultSet tableRows = tableQuery.executeQuery()) {
                while (tableRows.next()) {
                    RestaurantTable table = new RestaurantTable();
                    table.setId(tableRows.getLong("id_table")); table.setNumber(tableRows.getInt("numero_table"));
                    table.setCapacity(tableRows.getInt("capacite")); table.setStatus(tableRows.getString("etat"));
                    availableTables.add(table);
                }
            }
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger les réservations", ex);
            request.setAttribute("databaseUnavailable", true);
        }
        request.setAttribute("reservations", reservations);
        request.setAttribute("availableTables", availableTables);
        request.setAttribute("activeNav", "reservations");
        request.getRequestDispatcher("/Reservations.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String action = request.getParameter("action");
        try (Connection connection = DatabaseConnect.getConnection()) {
            if ("status".equals(action)) {
                String status = request.getParameter("status");
                if (!STATUSES.contains(status)) { redirect(request, response, "/Reservations?error=invalid"); return; }
                long reservationId = parseId(request.getParameter("id"));
                connection.setAutoCommit(false);
                try {
                    Long tableId = null;
                    try (PreparedStatement find = connection.prepareStatement(
                            "SELECT id_table FROM reservations WHERE id_reservation = ? FOR UPDATE")) {
                        find.setLong(1, reservationId);
                        try (ResultSet row = find.executeQuery()) {
                            if (!row.next()) { connection.rollback(); redirect(request, response, "/Reservations?error=not_found"); return; }
                            long val = row.getLong(1);
                            if (!row.wasNull() && val > 0) tableId = val;
                        }
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE reservations SET statut = ? WHERE id_reservation = ?")) {
                        statement.setString(1, status); statement.setLong(2, reservationId);
                        statement.executeUpdate();
                    }
                    if (tableId != null) {
                        if ("CONFIRMEE".equals(status)) {
                            try (PreparedStatement lockTable = connection.prepareStatement(
                                    "UPDATE tables_restaurant SET etat = 'INDISPONIBLE' WHERE id_table = ?")) {
                                lockTable.setLong(1, tableId); lockTable.executeUpdate();
                            }
                        } else if ("HONOREE".equals(status) || "ANNULEE".equals(status)) {
                            releaseTableIfIdle(connection, tableId);
                        }
                    }
                    connection.commit();
                } catch (Exception ex) {
                    connection.rollback();
                    throw ex;
                } finally {
                    connection.setAutoCommit(true);
                }
                redirect(request, response, "/Reservations?success=updated"); return;
            }
            if ("delete".equals(action)) {
                long reservationId = parseId(request.getParameter("id"));
                connection.setAutoCommit(false);
                try {
                    Long tableId = null;
                    try (PreparedStatement find = connection.prepareStatement(
                            "SELECT id_table FROM reservations WHERE id_reservation = ? FOR UPDATE")) {
                        find.setLong(1, reservationId);
                        try (ResultSet row = find.executeQuery()) {
                            if (!row.next()) { connection.rollback(); redirect(request, response, "/Reservations?error=not_found"); return; }
                            long val = row.getLong(1);
                            if (!row.wasNull() && val > 0) tableId = val;
                        }
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM reservations WHERE id_reservation = ?")) {
                        statement.setLong(1, reservationId);
                        statement.executeUpdate();
                    }
                    if (tableId != null) releaseTableIfIdle(connection, tableId);
                    connection.commit();
                } catch (Exception ex) {
                    connection.rollback();
                    throw ex;
                } finally {
                    connection.setAutoCommit(true);
                }
                redirect(request, response, "/Reservations?success=deleted"); return;
            }

            String name = clean(request.getParameter("client_name"));
            String phone = clean(request.getParameter("telephone"));
            String notes = clean(request.getParameter("notes"));
            LocalDate date = LocalDate.parse(clean(request.getParameter("reservation_date")));
            LocalTime time = LocalTime.parse(clean(request.getParameter("reservation_time")));
            int guests = Integer.parseInt(clean(request.getParameter("guests")));
            long tableId = parseId(request.getParameter("table_id"));
            if (name.isEmpty() || name.length() > 160 || phone.length() > 30 || notes.length() > 500
                    || date.isBefore(LocalDate.now()) || guests < 1 || guests > 30) {
                redirect(request, response, "/Reservations?error=invalid"); return;
            }
            connection.setAutoCommit(false);
            try {
            try (PreparedStatement tableQuery = connection.prepareStatement(
                    "SELECT capacite FROM tables_restaurant WHERE id_table = ? AND etat = 'DISPONIBLE' " +
                    "AND NOT EXISTS (SELECT 1 FROM commandes o WHERE o.id_table = tables_restaurant.id_table AND o.statut = 'OUVERTE') " +
                    "AND capacite >= ? AND NOT EXISTS (SELECT 1 FROM reservations r WHERE r.id_table = tables_restaurant.id_table " +
                    "AND r.date_reservation = ? AND r.statut <> 'ANNULEE' " +
                    "AND r.heure BETWEEN (?::time - INTERVAL '2 hour') AND (?::time + INTERVAL '2 hour')) FOR UPDATE")) {
                tableQuery.setLong(1, tableId); tableQuery.setInt(2, guests); tableQuery.setObject(3, date);
                tableQuery.setTime(4, java.sql.Time.valueOf(time)); tableQuery.setTime(5, java.sql.Time.valueOf(time));
                try (ResultSet row = tableQuery.executeQuery()) {
                    if (!row.next()) throw new IllegalArgumentException("Cette table n'est plus disponible");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO reservations (id_table, client_name, telephone, date_reservation, heure, nombre_personnes, statut, notes) " +
                    "VALUES (?, ?, ?, ?, ?, ?, 'CONFIRMEE', ?)")) {
                statement.setLong(1, tableId); statement.setString(2, name); statement.setString(3, phone);
                statement.setObject(4, date); statement.setObject(5, time);
                statement.setInt(6, guests); statement.setString(7, notes);
                statement.executeUpdate();
            }
            try (PreparedStatement lockTable = connection.prepareStatement(
                    "UPDATE tables_restaurant SET etat = 'INDISPONIBLE' WHERE id_table = ?")) {
                lockTable.setLong(1, tableId); lockTable.executeUpdate();
            }
            connection.commit();
            redirect(request, response, "/Reservations?success=created");
            } catch (Exception ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception ex) {
            getServletContext().log("Impossible d'enregistrer la réservation", ex);
            redirect(request, response, "/Reservations?error=invalid");
        }
    }

    private static void releaseTableIfIdle(Connection connection, long tableId) throws java.sql.SQLException {
        try (PreparedStatement release = connection.prepareStatement(
                "UPDATE tables_restaurant SET etat = 'DISPONIBLE' WHERE id_table = ? " +
                "AND NOT EXISTS (SELECT 1 FROM commandes WHERE id_table = ? AND statut = 'OUVERTE') " +
                "AND NOT EXISTS (SELECT 1 FROM reservations WHERE id_table = ? AND statut = 'CONFIRMEE')")) {
            release.setLong(1, tableId); release.setLong(2, tableId); release.setLong(3, tableId);
            release.executeUpdate();
        }
    }

    private long parseId(String value) { long id = Long.parseLong(value); if (id < 1) throw new IllegalArgumentException(); return id; }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    private void redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(request.getContextPath() + path);
    }
}
