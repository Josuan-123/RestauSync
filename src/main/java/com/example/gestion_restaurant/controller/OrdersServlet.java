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
import com.example.gestion_restaurant.model.MenuItem;
import com.example.gestion_restaurant.model.RestaurantOrder;
import com.example.gestion_restaurant.model.RestaurantTable;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@WebServlet(name = "OrdersServlet", urlPatterns = "/Commandes")
public class OrdersServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<RestaurantOrder> orders = new ArrayList<>();
        List<MenuItem> items = new ArrayList<>();
        List<RestaurantTable> tables = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                     "SELECT o.id_commande, o.client_name, o.customer_phone, o.service_type, o.statut AS status, COALESCE(t.numero_table, 0) AS numero_table, " +
                     "COALESCE(o.total, COALESCE(SUM(d.prix_total), 0)) AS total, " +
                     "to_char(COALESCE(o.date_commande, CURRENT_TIMESTAMP), 'DD/MM/YYYY HH24:MI') AS created_at, " +
                     "COALESCE(string_agg(d.quantite || ' × ' || COALESCE(NULLIF(d.item_name, ''), m.nom, 'Article'), ', ' ORDER BY d.id_detail), '') AS items " +
                     "FROM commandes o LEFT JOIN details_commande d ON d.id_commande = o.id_commande " +
                     "LEFT JOIN menus m ON m.id_menu = d.id_menu LEFT JOIN tables_restaurant t ON t.id_table = o.id_table " +
                     "GROUP BY o.id_commande, o.client_name, o.customer_phone, o.service_type, o.statut, o.total, o.date_commande, t.numero_table " +
                     "ORDER BY o.date_commande DESC NULLS LAST LIMIT 100")) {
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        RestaurantOrder order = new RestaurantOrder();
                        order.setId(rows.getLong("id_commande")); order.setClientName(rows.getString("client_name"));
                        order.setStatus(rows.getString("status")); order.setTotal(rows.getBigDecimal("total"));
                        order.setCustomerPhone(rows.getString("customer_phone")); order.setServiceType(rows.getString("service_type"));
                        order.setCreatedAt(rows.getString("created_at")); order.setItems(rows.getString("items"));
                        order.setTableNumber(rows.getInt("numero_table"));
                        orders.add(order);
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id_menu, nom, categorie, prix FROM menus WHERE disponible = TRUE ORDER BY categorie, nom");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    MenuItem item = new MenuItem(); item.setId(rows.getLong("id_menu"));
                    item.setName(rows.getString("nom")); item.setCategory(rows.getString("categorie"));
                    item.setPrice(rows.getBigDecimal("prix")); items.add(item);
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id_table, numero_table, capacite FROM tables_restaurant WHERE etat = 'DISPONIBLE' ORDER BY numero_table");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    RestaurantTable table = new RestaurantTable(); table.setId(rows.getLong("id_table"));
                    table.setNumber(rows.getInt("numero_table")); table.setCapacity(rows.getInt("capacite"));
                    table.setStatus("DISPONIBLE"); tables.add(table);
                }
            }
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger les commandes", ex);
            request.setAttribute("databaseUnavailable", true);
        }
        request.setAttribute("orders", orders); request.setAttribute("availableItems", items);
        request.setAttribute("availableTables", tables);
        request.setAttribute("activeNav", "orders");
        request.getRequestDispatcher("/Commandes.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String action = request.getParameter("action");
        if ("status".equals(action)) {
            updateStatus(request, response); return;
        }
        String clientName = request.getParameter("client_name");
        if (clientName == null || clientName.trim().isEmpty()) clientName = "Client de passage";
        clientName = clientName.trim();
        String[] itemIds = request.getParameterValues("item_id");
        String[] quantities = request.getParameterValues("quantity");
        String tableValue = request.getParameter("table_id");
        long tableId = 0;
        try { if (tableValue != null && !tableValue.trim().isEmpty()) tableId = Long.parseLong(tableValue); }
        catch (NumberFormatException ex) { redirect(request, response, "/Commandes?error=invalid"); return; }
        if (clientName.length() > 160 || itemIds == null || quantities == null || itemIds.length == 0
                || itemIds.length != quantities.length || itemIds.length > 15) {
            redirect(request, response, "/Commandes?error=invalid"); return;
        }

        try (Connection connection = DatabaseConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (tableId > 0) {
                    try (PreparedStatement checkTable = connection.prepareStatement(
                            "SELECT id_table FROM tables_restaurant t WHERE id_table = ? AND etat = 'DISPONIBLE' " +
                            "AND NOT EXISTS (SELECT 1 FROM commandes o WHERE o.id_table = t.id_table AND o.statut = 'OUVERTE') " +
                            "AND NOT EXISTS (SELECT 1 FROM reservations r WHERE r.id_table = t.id_table " +
                            "AND r.date_reservation = CURRENT_DATE AND r.statut <> 'ANNULEE' " +
                            "AND r.heure BETWEEN (CURRENT_TIME - INTERVAL '2 hour') AND (CURRENT_TIME + INTERVAL '2 hour')) FOR UPDATE")) {
                        checkTable.setLong(1, tableId);
                        try (ResultSet table = checkTable.executeQuery()) {
                            if (!table.next()) throw new IllegalArgumentException("Cette table n'est pas disponible");
                        }
                    }
                }
                long orderId;
                try (PreparedStatement insertOrder = connection.prepareStatement(
                        "INSERT INTO commandes (id_table, client_name, statut, date_commande, total) " +
                        "VALUES (?, ?, 'OUVERTE', CURRENT_TIMESTAMP, 0) RETURNING id_commande")) {
                    if (tableId == 0) insertOrder.setNull(1, java.sql.Types.INTEGER); else insertOrder.setLong(1, tableId);
                    insertOrder.setString(2, clientName);
                    try (ResultSet row = insertOrder.executeQuery()) { row.next(); orderId = row.getLong(1); }
                }
                BigDecimal total = BigDecimal.ZERO;
                for (int i = 0; i < itemIds.length; i++) {
                    long itemId = Long.parseLong(itemIds[i]);
                    int quantity = Integer.parseInt(quantities[i]);
                    if (itemId < 1 || quantity < 1 || quantity > 99) throw new IllegalArgumentException("Ligne invalide");
                    String name; BigDecimal price;
                    try (PreparedStatement findItem = connection.prepareStatement(
                            "SELECT nom, prix FROM menus WHERE id_menu = ? AND disponible = TRUE FOR SHARE")) {
                        findItem.setLong(1, itemId);
                        try (ResultSet row = findItem.executeQuery()) {
                            if (!row.next()) throw new IllegalArgumentException("Ce plat n'est plus disponible");
                            name = row.getString("nom"); price = row.getBigDecimal("prix");
                        }
                    }
                    try (PreparedStatement insertLine = connection.prepareStatement(
                            "INSERT INTO details_commande (id_commande, id_menu, item_name, quantite, unit_price, prix_total) " +
                            "VALUES (?, ?, ?, ?, ?, ?)")) {
                        insertLine.setLong(1, orderId); insertLine.setLong(2, itemId); insertLine.setString(3, name);
                        insertLine.setInt(4, quantity); insertLine.setBigDecimal(5, price);
                        insertLine.setBigDecimal(6, price.multiply(BigDecimal.valueOf(quantity))); insertLine.executeUpdate();
                    }
                    total = total.add(price.multiply(BigDecimal.valueOf(quantity)));
                }
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE commandes SET total = ? WHERE id_commande = ?")) {
                    update.setBigDecimal(1, total); update.setLong(2, orderId); update.executeUpdate();
                }
                if (tableId > 0) {
                    try (PreparedStatement occupy = connection.prepareStatement(
                            "UPDATE tables_restaurant SET etat = 'OCCUPEE' WHERE id_table = ?")) {
                        occupy.setLong(1, tableId); occupy.executeUpdate();
                    }
                }
                connection.commit();
                redirect(request, response, "/Commandes?success=created");
            } catch (Exception ex) {
                connection.rollback();
                if (!(ex instanceof IllegalArgumentException)) getServletContext().log("Échec de création de commande", ex);
                redirect(request, response, "/Commandes?error=" + (ex instanceof IllegalArgumentException ? "invalid" : "db_unavailable"));
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception ex) {
            getServletContext().log("Base de données indisponible pour les commandes", ex);
            redirect(request, response, "/Commandes?error=db_unavailable");
        }
    }

    private void updateStatus(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String status = request.getParameter("status");
        if (!"PAYEE".equals(status) && !"ANNULEE".equals(status)) {
            redirect(request, response, "/Commandes?error=invalid"); return;
        }
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement find = connection.prepareStatement(
                     "SELECT id_table FROM commandes WHERE id_commande = ? AND statut = 'OUVERTE'")) {
            long id = Long.parseLong(request.getParameter("id"));
            find.setLong(1, id);
            Long tableId = null;
            boolean found = false;
            try (ResultSet row = find.executeQuery()) {
                if (row.next()) { found = true; long value = row.getLong(1); if (!row.wasNull()) tableId = value; }
            }
            if (!found) { redirect(request, response, "/Commandes?error=not_found"); return; }
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE commandes SET statut = ? WHERE id_commande = ? AND statut = 'OUVERTE'")) {
                update.setString(1, status); update.setLong(2, id);
                if (update.executeUpdate() == 0) { redirect(request, response, "/Commandes?error=not_found"); return; }
            }
            if (tableId != null) {
                try (PreparedStatement release = connection.prepareStatement(
                        "UPDATE tables_restaurant SET etat = 'DISPONIBLE' WHERE id_table = ? AND etat = 'OCCUPEE' " +
                        "AND NOT EXISTS (SELECT 1 FROM commandes WHERE id_table = ? AND statut = 'OUVERTE') " +
                        "AND NOT EXISTS (SELECT 1 FROM reservations r WHERE r.id_table = ? " +
                        "AND r.date_reservation = CURRENT_DATE AND r.statut <> 'ANNULEE' " +
                        "AND r.heure BETWEEN (CURRENT_TIME - INTERVAL '2 hour') AND (CURRENT_TIME + INTERVAL '2 hour'))")) {
                    release.setLong(1, tableId); release.setLong(2, tableId); release.setLong(3, tableId); release.executeUpdate();
                }
            }
            redirect(request, response, "/Commandes?success=updated");
        } catch (Exception ex) {
            getServletContext().log("Impossible de modifier l'état de la commande", ex);
            redirect(request, response, "/Commandes?error=db_unavailable");
        }
    }

    private void redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(request.getContextPath() + path);
    }
}
