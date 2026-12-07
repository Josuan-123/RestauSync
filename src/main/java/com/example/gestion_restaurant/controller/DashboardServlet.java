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

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

@WebServlet(name = "DashboardServlet", urlPatterns = "/Dashboard")
public class DashboardServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT (SELECT COUNT(*) FROM clients), " +
                     "(SELECT COUNT(*) FROM employes), " +
                     "(SELECT COUNT(*) FROM reservations WHERE date_reservation = CURRENT_DATE AND statut <> 'ANNULEE'), " +
                     "(SELECT COALESCE(SUM(total), 0) FROM commandes " +
                     "WHERE date_commande >= date_trunc('month', CURRENT_TIMESTAMP) AND statut = 'PAYEE')")) {
            try (ResultSet row = statement.executeQuery()) {
                if (row.next()) {
                    request.setAttribute("clientCount", row.getLong(1));
                    request.setAttribute("employeeCount", row.getLong(2));
                    request.setAttribute("reservationCount", row.getLong(3));
                    request.setAttribute("monthRevenue", row.getBigDecimal(4));
                }
            }
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger le tableau de bord", ex);
            request.setAttribute("databaseUnavailable", true);
        }
        request.setAttribute("activeNav", "dashboard");
        request.getRequestDispatcher("/Menu.jsp").forward(request, response);
    }
}
