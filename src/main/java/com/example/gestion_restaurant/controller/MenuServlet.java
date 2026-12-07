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

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@WebServlet(name = "MenuServlet", urlPatterns = "/Carte")
public class MenuServlet extends HttpServlet {
    private static final List<String> IMAGES = Arrays.asList(
            "alex-haney-CAhjZmVk5H4-unsplash.jpg", "jenn-kosar-jrWoDRmhwRY-unsplash.jpg",
            "pablo-merchan-montes-Orz90t6o0e4-unsplash.jpg", "patrick-tomasso-NlcCPeKNmwg-unsplash.jpg",
            "simon-karemann-p85-MG66GRY-unsplash.jpg", "clifford-VobvKmG-StA-unsplash.jpg",
            "adrien-olichon-ZgREXhl8ER0-unsplash.jpg", "jason-leung-poI7DelFiVA-unsplash.jpg");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<MenuItem> items = new ArrayList<>();
        String category = request.getParameter("categorie");
        String search = request.getParameter("q");
        if (category == null) category = "";
        if (search == null) search = "";
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id_menu, nom, categorie, description, prix, image, disponible FROM menus " +
                     "WHERE (? = '' OR categorie = ?) AND (? = '' OR nom ILIKE ? OR description ILIKE ?) " +
                     "ORDER BY categorie, nom")) {
            String pattern = "%" + search.trim() + "%";
            statement.setString(1, category);
            statement.setString(2, category);
            statement.setString(3, search.trim());
            statement.setString(4, pattern);
            statement.setString(5, pattern);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    MenuItem item = new MenuItem();
                    item.setId(rows.getLong("id_menu"));
                    item.setName(rows.getString("nom"));
                    item.setCategory(rows.getString("categorie"));
                    item.setDescription(rows.getString("description"));
                    item.setPrice(rows.getBigDecimal("prix"));
                    item.setImage(rows.getString("image"));
                    item.setAvailable(rows.getBoolean("disponible"));
                    items.add(item);
                }
            }
            if ("edit".equals(request.getParameter("action"))) {
                try (PreparedStatement edit = connection.prepareStatement(
                        "SELECT id_menu, nom, categorie, description, prix, image, disponible FROM menus WHERE id_menu = ?")) {
                    edit.setLong(1, parseId(request.getParameter("id")));
                    try (ResultSet row = edit.executeQuery()) {
                        if (row.next()) {
                            MenuItem item = new MenuItem(); item.setId(row.getLong("id_menu"));
                            item.setName(row.getString("nom")); item.setCategory(row.getString("categorie"));
                            item.setDescription(row.getString("description")); item.setPrice(row.getBigDecimal("prix"));
                            item.setImage(row.getString("image")); item.setAvailable(row.getBoolean("disponible"));
                            request.setAttribute("editItem", item);
                        } else request.setAttribute("error", "not_found");
                    }
                }
            }
            request.setAttribute("menuItems", items);
            request.setAttribute("category", category);
            request.setAttribute("search", search.trim());
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger la carte", ex);
            request.setAttribute("databaseUnavailable", true);
        }
        request.setAttribute("activeNav", "menu");
        request.getRequestDispatcher("/Carte.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String action = request.getParameter("action");
        String id = request.getParameter("id_plat");
        try (Connection connection = DatabaseConnect.getConnection()) {
            if ("delete".equals(action)) {
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM menus WHERE id_menu = ?")) {
                    statement.setLong(1, parseId(id));
                    if (statement.executeUpdate() == 0) { redirect(request, response, "/Carte?error=not_found"); return; }
                }
                redirect(request, response, "/Carte?success=deleted");
                return;
            }
            if ("toggle".equals(action)) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE menus SET disponible = NOT disponible WHERE id_menu = ?")) {
                    statement.setLong(1, parseId(id));
                    if (statement.executeUpdate() == 0) { redirect(request, response, "/Carte?error=not_found"); return; }
                }
                redirect(request, response, "/Carte?success=updated");
                return;
            }

            String name = clean(request.getParameter("nom"));
            String category = clean(request.getParameter("categorie"));
            String description = clean(request.getParameter("description"));
            String image = request.getParameter("image");
            BigDecimal price = new BigDecimal(clean(request.getParameter("prix")));
            if (name.isEmpty() || name.length() > 120 || category.length() > 40 || category.isEmpty()
                    || description.length() > 500 || price.signum() < 0 || price.scale() > 2 || !IMAGES.contains(image)) {
                redirect(request, response, "/Carte?error=invalid"); return;
            }
            if (id == null || id.isEmpty()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO menus (nom, categorie, description, prix, image) VALUES (?, ?, ?, ?, ?)")) {
                    bind(statement, name, category, description, price, image);
                    statement.executeUpdate();
                }
                redirect(request, response, "/Carte?success=created");
            } else {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE menus SET nom = ?, categorie = ?, description = ?, prix = ?, image = ? WHERE id_menu = ?")) {
                    bind(statement, name, category, description, price, image);
                    statement.setLong(6, parseId(id));
                    if (statement.executeUpdate() == 0) { redirect(request, response, "/Carte?error=not_found"); return; }
                }
                redirect(request, response, "/Carte?success=updated");
            }
        } catch (java.sql.SQLException ex) {
            getServletContext().log("Impossible d'enregistrer ce plat", ex);
            redirect(request, response, "23505".equals(ex.getSQLState()) ? "/Carte?error=duplicate" : "/Carte?error=db_unavailable");
        } catch (Exception ex) {
            redirect(request, response, "/Carte?error=invalid");
        }
    }

    private void bind(PreparedStatement statement, String name, String category, String description,
                      BigDecimal price, String image) throws java.sql.SQLException {
        statement.setString(1, name); statement.setString(2, category); statement.setString(3, description);
        statement.setBigDecimal(4, price); statement.setString(5, image);
    }
    private long parseId(String value) { long id = Long.parseLong(value); if (id < 1) throw new IllegalArgumentException(); return id; }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    private void redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(request.getContextPath() + path);
    }
}
