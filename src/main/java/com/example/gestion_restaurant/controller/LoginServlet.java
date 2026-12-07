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
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@WebServlet(name = "LoginServlet", urlPatterns = "/login")
public class LoginServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String pseudo = clean(request.getParameter("Pseudo"));
        String password = request.getParameter("Password");
        if (pseudo.isEmpty() || password == null || password.isEmpty()) {
            response.sendRedirect(request.getContextPath() + "/login.jsp?error=login_failed");
            return;
        }

        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT \"Password\" FROM login WHERE \"Pseudo\" = ? ORDER BY \"Password\"")) {
            statement.setString(1, pseudo);
            String matchedPassword = null;
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String stored = result.getString(1);
                    if (PasswordUtil.verify(password, stored)) {
                        matchedPassword = stored;
                        break;
                    }
                }
                if (matchedPassword == null) {
                    response.sendRedirect(request.getContextPath() + "/login.jsp?error=login_failed");
                    return;
                }
                if (!PasswordUtil.isEncoded(matchedPassword)) {
                    try (PreparedStatement upgrade = connection.prepareStatement(
                            "UPDATE login SET \"Password\" = ? WHERE \"Pseudo\" = ? AND \"Password\" = ?")) {
                        upgrade.setString(1, PasswordUtil.hash(password));
                        upgrade.setString(2, pseudo);
                        upgrade.setString(3, matchedPassword);
                        upgrade.executeUpdate();
                    }
                }
            }
            HttpSession oldSession = request.getSession(false);
            if (oldSession != null) oldSession.invalidate();
            HttpSession session = request.getSession(true);
            session.setAttribute("pseudo", pseudo);
            Csrf.token(session);
            response.sendRedirect(request.getContextPath() + "/Menu.jsp");
        } catch (SQLException ex) {
            getServletContext().log("Échec de connexion à PostgreSQL", ex);
            response.sendRedirect(request.getContextPath() + "/login.jsp?error=db_unavailable");
        }
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
