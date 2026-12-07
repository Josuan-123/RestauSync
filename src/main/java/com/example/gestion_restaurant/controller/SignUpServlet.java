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
import java.sql.SQLException;

@WebServlet(name = "SignUpServlet", urlPatterns = "/SignUp")
public class SignUpServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String pseudo = request.getParameter("Pseudo") == null ? "" : request.getParameter("Pseudo").trim();
        String password = request.getParameter("Password");
        String confirmation = request.getParameter("Conf_Pass");

        if (!pseudo.matches("[\\p{L}\\p{N}._-]{3,40}")) {
            redirectError(request, response, "invalid_pseudo");
            return;
        }
        if (password == null || password.length() < 10 || !password.equals(confirmation)) {
            redirectError(request, response, password != null && password.length() < 10
                    ? "weak_password" : "password_mismatch");
            return;
        }

        try (Connection connection = DatabaseConnect.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement lock = connection.prepareStatement("LOCK TABLE login IN SHARE ROW EXCLUSIVE MODE")) {
                lock.execute();
            }
            try (PreparedStatement check = connection.prepareStatement(
                    "SELECT 1 FROM login WHERE \"Pseudo\" = ? LIMIT 1")) {
                check.setString(1, pseudo);
                try (java.sql.ResultSet row = check.executeQuery()) {
                    if (row.next()) {
                        connection.rollback();
                        redirectError(request, response, "account_exists");
                        return;
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO login (\"Pseudo\", \"Password\") VALUES (?, ?)")) {
                statement.setString(1, pseudo);
                statement.setString(2, PasswordUtil.hash(password));
                statement.executeUpdate();
            }
            connection.commit();
            response.sendRedirect(request.getContextPath() + "/login.jsp?registered=1");
        } catch (SQLException ex) {
            if ("23505".equals(ex.getSQLState())) {
                redirectError(request, response, "account_exists");
            } else {
                getServletContext().log("Échec de création du compte", ex);
                redirectError(request, response, "db_unavailable");
            }
        }
    }

    private void redirectError(HttpServletRequest request, HttpServletResponse response, String code)
            throws IOException {
        response.sendRedirect(request.getContextPath() + "/login.jsp?error=" + code);
    }
}
