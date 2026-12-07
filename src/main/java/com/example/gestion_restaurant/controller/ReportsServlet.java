package com.example.gestion_restaurant.controller;

import com.example.gestion_restaurant.config.DatabaseConnect;
import com.example.gestion_restaurant.model.*;
import com.example.gestion_restaurant.security.Csrf;
import com.example.gestion_restaurant.security.PasswordUtil;
import com.example.gestion_restaurant.util.Html;
import com.example.gestion_restaurant.util.MoneyFormat;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.example.gestion_restaurant.model.DailyRevenue;
import com.example.gestion_restaurant.model.TopProduct;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@WebServlet(name = "ReportsServlet", urlPatterns = "/Rapports")
public class ReportsServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<DailyRevenue> daily = new ArrayList<>();
        List<TopProduct> bestSellers = new ArrayList<>();
        BigDecimal maxDaily = BigDecimal.ZERO;
        try (Connection connection = DatabaseConnect.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COALESCE(SUM(total), 0), COUNT(*), COALESCE(AVG(total), 0) " +
                    "FROM commandes WHERE statut = 'PAYEE' AND date_commande >= date_trunc('month', CURRENT_TIMESTAMP)");
                 ResultSet row = statement.executeQuery()) {
                if (row.next()) {
                    request.setAttribute("monthSales", MoneyFormat.format(row.getBigDecimal(1)));
                    request.setAttribute("paidOrders", row.getLong(2));
                    request.setAttribute("averageTicket", MoneyFormat.format(row.getBigDecimal(3)));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COUNT(*) FROM commandes WHERE statut = 'OUVERTE'");
                 ResultSet row = statement.executeQuery()) {
                if (row.next()) request.setAttribute("openOrders", row.getLong(1));
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT to_char(days.day, 'Dy DD'), COALESCE(SUM(o.total) FILTER (WHERE o.statut = 'PAYEE'), 0) AS revenue " +
                    "FROM generate_series(CURRENT_DATE - INTERVAL '6 day', CURRENT_DATE, INTERVAL '1 day') AS days(day) " +
                    "LEFT JOIN commandes o ON o.date_commande::date = days.day::date " +
                    "GROUP BY days.day ORDER BY days.day");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    BigDecimal amount = rows.getBigDecimal("revenue");
                    daily.add(new DailyRevenue(rows.getString(1), amount));
                    if (amount.compareTo(maxDaily) > 0) maxDaily = amount;
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT d.item_name, SUM(d.quantite) AS quantity, " +
                    "COALESCE(SUM(d.prix_total), 0)::numeric(12,2) AS revenue " +
                    "FROM details_commande d JOIN commandes o ON o.id_commande = d.id_commande " +
                    "WHERE o.statut = 'PAYEE' AND o.date_commande >= date_trunc('month', CURRENT_TIMESTAMP) " +
                    "GROUP BY d.item_name ORDER BY quantity DESC, revenue DESC LIMIT 5");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) bestSellers.add(new TopProduct(
                        rows.getString("item_name"), rows.getLong("quantity"), MoneyFormat.format(rows.getBigDecimal("revenue"))));
            }
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger les rapports", ex);
            request.setAttribute("databaseUnavailable", true);
        }
        request.setAttribute("dailyRevenue", daily); request.setAttribute("bestSellers", bestSellers);
        request.setAttribute("maxDailyRevenue", maxDaily); request.setAttribute("activeNav", "reports");
        request.getRequestDispatcher("/Rapports.jsp").forward(request, response);
    }
}
