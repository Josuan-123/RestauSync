package com.example.gestion_restaurant.controller;

import com.example.gestion_restaurant.config.DatabaseConnect;
import com.example.gestion_restaurant.security.PasswordUtil;
import com.example.gestion_restaurant.util.Json;
import com.example.gestion_restaurant.util.MailService;
import jakarta.mail.MessagingException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Base64;

/** Public customer endpoints. Admin screens continue to use their session-protected servlets. */
@WebServlet(name = "PublicApiServlet", urlPatterns = "/api/v1/*")
public class PublicApiServlet extends HttpServlet {
    private static final int MAX_BODY_CHARS = 24_000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static volatile boolean schemaEnsured = false;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path) || "/health".equals(path)) {
                send(response, 200, data("name", "Maison & Fourchette", "status", "ok", "apiVersion", 1, "currency", "MGA"));
            } else if ("/me".equals(path)) {
                ClientAccount client = authenticatedClient(request, response);
                if (client != null) send(response, 200, profile(client));
            } else if ("/me/orders".equals(path)) {
                ClientAccount client = authenticatedClient(request, response);
                if (client != null) myOrders(client, response);
            } else if ("/me/reservations".equals(path)) {
                ClientAccount client = authenticatedClient(request, response);
                if (client != null) myReservations(client, response);
            } else if ("/menu".equals(path)) {
                menu(request, response);
            } else if ("/tables".equals(path)) {
                availableTables(request, response);
            } else if (path.startsWith("/orders/")) {
                ClientAccount client = authenticatedClient(request, response);
                if (client != null) orderStatus(path.substring("/orders/".length()), client.id(), response);
            } else if (path.startsWith("/reservations/")) {
                ClientAccount client = authenticatedClient(request, response);
                if (client != null) reservationStatus(path.substring("/reservations/".length()), client.id(), response);
            } else {
                sendError(response, 404, "not_found", "Cette adresse API n’existe pas.");
            }
        } catch (IllegalArgumentException ex) {
            sendError(response, 400, "invalid_request", ex.getMessage());
        } catch (SQLException ex) {
            getServletContext().log("Échec de lecture de l’API client", ex);
            sendError(response, 503, "database_unavailable", "Le restaurant ne peut pas répondre pour le moment.");
        } catch (Exception ex) {
            getServletContext().log("Échec de l’API client", ex);
            sendError(response, 500, "server_error", "Une erreur est survenue. Réessayez dans un instant.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (request.getContentType() == null || !request.getContentType().toLowerCase().startsWith("application/json")) {
            sendError(response, 415, "json_required", "Envoyez les données au format JSON."); return;
        }
        String path = request.getPathInfo();
        try {
            Map<String, Object> body = Json.object(Json.parse(readBody(request)));
            if ("/auth/register".equals(path)) register(body, response);
            else if ("/auth/login".equals(path)) login(body, response);
            else if ("/auth/forgot-password".equals(path)) forgotPassword(body, response);
            else if ("/auth/reset-password".equals(path)) resetPassword(body, response);
            else if ("/auth/logout".equals(path)) logout(request, response);
            else if ("/orders".equals(path)) createOrder(request, body, response);
            else if ("/reservations".equals(path)) createReservation(request, body, response);
            else sendError(response, 404, "not_found", "Cette adresse API n’existe pas.");
        } catch (IllegalArgumentException ex) {
            sendError(response, 400, "invalid_request", ex.getMessage());
        } catch (SQLException ex) {
            if ("23505".equals(ex.getSQLState())) {
                sendError(response, 409, "account_exists", "Un compte utilise déjà cette adresse e-mail."); return;
            }
            getServletContext().log("Échec d’écriture de l’API client", ex);
            sendError(response, 503, "database_unavailable", "Le restaurant ne peut pas confirmer votre demande pour le moment.");
        } catch (Exception ex) {
            getServletContext().log("Échec de l’API client", ex);
            sendError(response, 500, "server_error", "Une erreur est survenue. Réessayez dans un instant.");
        }
    }

    private void register(Map<String, Object> body, HttpServletResponse response) throws SQLException, IOException {
        String firstName = required(body, "firstName", 80);
        String lastName = required(body, "lastName", 80);
        String email = required(body, "email", 160).toLowerCase(java.util.Locale.ROOT);
        String phone = required(body, "phone", 30);
        Object rawPassword = body.get("password");
        if (!(rawPassword instanceof String password) || password.length() < 8 || password.length() > 128 || password.chars().anyMatch(Character::isWhitespace))
            throw new IllegalArgumentException("Le mot de passe doit contenir 8 à 128 caractères sans espace.");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw new IllegalArgumentException("Saisissez une adresse e-mail valide.");
        if (!phone.matches("^[+0-9() .-]{6,30}$")) throw new IllegalArgumentException("Vérifiez le numéro de téléphone.");

        String[] names = splitName(firstName, lastName);
        try (Connection connection = DatabaseConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement insertClient = connection.prepareStatement(
                        "INSERT INTO clients (nom, prenom, email, telephone) VALUES (?, ?, ?, ?) RETURNING id_client")) {
                    insertClient.setString(1, names[1]); insertClient.setString(2, names[0]);
                    insertClient.setString(3, email); insertClient.setString(4, phone);
                    long clientId;
                    try (ResultSet row = insertClient.executeQuery()) { row.next(); clientId = row.getLong(1); }
                    try (PreparedStatement insertAccount = connection.prepareStatement(
                            "INSERT INTO client_accounts (id_client, email_normalized, password_hash) VALUES (?, ?, ?)")) {
                        insertAccount.setLong(1, clientId); insertAccount.setString(2, email); insertAccount.setString(3, PasswordUtil.hash(password)); insertAccount.executeUpdate();
                    }
                    String accessToken = createSession(connection, clientId);
                    connection.commit();
                    ClientAccount client = new ClientAccount(clientId, names[0], names[1], email, phone);
                    send(response, 201, data("token", accessToken, "profile", profile(client)));
                }
            } catch (Exception ex) {
                connection.rollback(); throw ex;
            } finally { connection.setAutoCommit(true); }
        }
    }

    private void login(Map<String, Object> body, HttpServletResponse response) throws SQLException, IOException {
        String email = required(body, "email", 160).toLowerCase(java.util.Locale.ROOT);
        Object rawPassword = body.get("password");
        if (!(rawPassword instanceof String password) || password.isEmpty() || password.length() > 128)
            throw new IllegalArgumentException("Saisissez votre mot de passe.");
        long clientId; String hash;
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT a.id_client, a.password_hash FROM client_accounts a WHERE a.email_normalized = ?")) {
            query.setString(1, email);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) { sendError(response, 401, "invalid_credentials", "E-mail ou mot de passe incorrect."); return; }
                clientId = row.getLong("id_client"); hash = row.getString("password_hash");
            }
        }
        if (!PasswordUtil.verify(password, hash)) { sendError(response, 401, "invalid_credentials", "E-mail ou mot de passe incorrect."); return; }
        try (Connection connection = DatabaseConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String accessToken = createSession(connection, clientId);
                ClientAccount client = findClient(connection, clientId);
                connection.commit();
                send(response, 200, data("token", accessToken, "profile", profile(client)));
            } catch (Exception ex) { connection.rollback(); throw ex; }
            finally { connection.setAutoCommit(true); }
        }
    }

    private void logout(HttpServletRequest request, HttpServletResponse response) throws SQLException, IOException {
        String token = bearer(request);
        if (token != null) try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement delete = connection.prepareStatement("DELETE FROM client_sessions WHERE token_hash = ?")) {
            delete.setString(1, hashToken(token)); delete.executeUpdate();
        }
        send(response, 200, data("status", "signed_out"));
    }

    private void forgotPassword(Map<String, Object> body, HttpServletResponse response) throws SQLException, IOException {
        String email = required(body, "email", 160).toLowerCase(java.util.Locale.ROOT);
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Saisissez une adresse e-mail valide.");
        }
        Long clientId = null;
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        try (Connection connection = DatabaseConnect.getConnection()) {
            ensurePasswordResetTable(connection);
            try (PreparedStatement query = connection.prepareStatement("SELECT id_client FROM client_accounts WHERE email_normalized = ?")) {
                query.setString(1, email);
                try (ResultSet row = query.executeQuery()) {
                    if (row.next()) clientId = row.getLong("id_client");
                }
            }
            if (clientId != null) {
                try (PreparedStatement upsert = connection.prepareStatement(
                        "INSERT INTO client_password_resets (id_client, code_hash, attempts, expires_at, created_at) " +
                        "VALUES (?, ?, 0, CURRENT_TIMESTAMP + INTERVAL '15 minutes', CURRENT_TIMESTAMP) " +
                        "ON CONFLICT (id_client) DO UPDATE SET code_hash = EXCLUDED.code_hash, attempts = 0, " +
                        "expires_at = EXCLUDED.expires_at, created_at = CURRENT_TIMESTAMP")) {
                    upsert.setLong(1, clientId);
                    upsert.setString(2, hashToken(code));
                    upsert.executeUpdate();
                }
            }
        }
        if (clientId != null) {
            try {
                MailService.sendPasswordResetCode(email, code);
            } catch (MessagingException ex) {
                getServletContext().log("Échec d’envoi du code de réinitialisation par e-mail", ex);
                sendError(response, 503, "mail_unavailable", "Impossible d’envoyer l’e-mail pour le moment. Vérifiez la connexion internet du serveur.");
                return;
            }
        }
        send(response, 200, data("status", "sent", "message", "Si un compte existe avec cet e-mail, un code à 6 chiffres vient d’être envoyé."));
    }

    private void resetPassword(Map<String, Object> body, HttpServletResponse response) throws SQLException, IOException {
        String email = required(body, "email", 160).toLowerCase(java.util.Locale.ROOT);
        String code = required(body, "code", 12).replaceAll("\\s+", "");
        Object rawPassword = body.get("newPassword");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Saisissez une adresse e-mail valide.");
        }
        if (!code.matches("^\\d{6}$")) {
            throw new IllegalArgumentException("Saisissez le code à 6 chiffres reçu par e-mail.");
        }
        if (!(rawPassword instanceof String newPassword) || newPassword.length() < 8 || newPassword.length() > 128 || newPassword.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit contenir 8 à 128 caractères sans espace.");
        }

        try (Connection connection = DatabaseConnect.getConnection()) {
            ensurePasswordResetTable(connection);
            connection.setAutoCommit(false);
            try {
                Long clientId = null;
                String storedHash = null;
                int attempts = 0;
                boolean expired = true;
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT a.id_client, r.code_hash, r.attempts, (r.expires_at <= CURRENT_TIMESTAMP) AS expired " +
                        "FROM client_accounts a JOIN client_password_resets r ON r.id_client = a.id_client " +
                        "WHERE a.email_normalized = ?")) {
                    query.setString(1, email);
                    try (ResultSet row = query.executeQuery()) {
                        if (row.next()) {
                            clientId = row.getLong("id_client");
                            storedHash = row.getString("code_hash");
                            attempts = row.getInt("attempts");
                            expired = row.getBoolean("expired");
                        }
                    }
                }
                if (clientId == null || storedHash == null || expired || attempts >= 5) {
                    connection.rollback();
                    sendError(response, 400, "invalid_or_expired_code", "Code invalide ou expiré. Demandez un nouveau code.");
                    return;
                }
                boolean matches = MessageDigest.isEqual(
                        hashToken(code).getBytes(StandardCharsets.UTF_8),
                        storedHash.getBytes(StandardCharsets.UTF_8));
                if (!matches) {
                    try (PreparedStatement bump = connection.prepareStatement(
                            "UPDATE client_password_resets SET attempts = attempts + 1 WHERE id_client = ?")) {
                        bump.setLong(1, clientId);
                        bump.executeUpdate();
                    }
                    connection.commit();
                    sendError(response, 400, "invalid_or_expired_code", "Code incorrect. Vérifiez l’e-mail reçu ou demandez un nouveau code.");
                    return;
                }
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE client_accounts SET password_hash = ? WHERE id_client = ?")) {
                    update.setString(1, PasswordUtil.hash(newPassword));
                    update.setLong(2, clientId);
                    update.executeUpdate();
                }
                try (PreparedStatement clearReset = connection.prepareStatement(
                        "DELETE FROM client_password_resets WHERE id_client = ?")) {
                    clearReset.setLong(1, clientId);
                    clearReset.executeUpdate();
                }
                try (PreparedStatement clearSessions = connection.prepareStatement(
                        "DELETE FROM client_sessions WHERE id_client = ?")) {
                    clearSessions.setLong(1, clientId);
                    clearSessions.executeUpdate();
                }
                connection.commit();
                send(response, 200, data("status", "password_reset"));
            } catch (Exception ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private static void ensureMobileSchema(Connection connection) throws SQLException {
        if (schemaEnsured) return;
        String[] ddl = {
                "ALTER TABLE commandes ADD COLUMN IF NOT EXISTS customer_phone VARCHAR(30) NOT NULL DEFAULT ''",
                "ALTER TABLE commandes ADD COLUMN IF NOT EXISTS service_type VARCHAR(20) NOT NULL DEFAULT 'SUR_PLACE'",
                "ALTER TABLE commandes ADD COLUMN IF NOT EXISTS tracking_code UUID",
                "CREATE UNIQUE INDEX IF NOT EXISTS ux_commandes_tracking_code ON commandes (tracking_code) WHERE tracking_code IS NOT NULL",
                "ALTER TABLE reservations ADD COLUMN IF NOT EXISTS tracking_code UUID",
                "CREATE UNIQUE INDEX IF NOT EXISTS ux_reservations_tracking_code ON reservations (tracking_code) WHERE tracking_code IS NOT NULL"
        };
        try (java.sql.Statement st = connection.createStatement()) {
            for (String sql : ddl) st.execute(sql);
        }
        schemaEnsured = true;
    }

    private static void ensurePasswordResetTable(Connection connection) throws SQLException {
        try (PreparedStatement create = connection.prepareStatement(
                "CREATE TABLE IF NOT EXISTS client_password_resets (" +
                "id_client BIGINT PRIMARY KEY REFERENCES clients(id_client) ON DELETE CASCADE, " +
                "code_hash CHAR(64) NOT NULL, " +
                "attempts INTEGER NOT NULL DEFAULT 0, " +
                "expires_at TIMESTAMPTZ NOT NULL, " +
                "created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)")) {
            create.execute();
        }
    }

    private String createSession(Connection connection, long clientId) throws SQLException {
        byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        try (PreparedStatement deleteExpired = connection.prepareStatement("DELETE FROM client_sessions WHERE expires_at <= CURRENT_TIMESTAMP")) {
            deleteExpired.executeUpdate();
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO client_sessions (token_hash, id_client, expires_at) VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL '30 days')")) {
            insert.setString(1, hashToken(token)); insert.setLong(2, clientId); insert.executeUpdate();
        }
        return token;
    }

    private ClientAccount authenticatedClient(HttpServletRequest request, HttpServletResponse response) throws SQLException, IOException {
        String token = bearer(request);
        if (token == null) { sendError(response, 401, "authentication_required", "Connectez-vous pour continuer."); return null; }
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT c.id_client, c.prenom, c.nom, c.email, c.telephone FROM client_sessions s " +
                     "JOIN clients c ON c.id_client = s.id_client WHERE s.token_hash = ? AND s.expires_at > CURRENT_TIMESTAMP")) {
            query.setString(1, hashToken(token));
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) { sendError(response, 401, "session_expired", "Votre session a expiré. Reconnectez-vous."); return null; }
                return new ClientAccount(row.getLong("id_client"), row.getString("prenom"), row.getString("nom"), row.getString("email"), row.getString("telephone"));
            }
        }
    }

    private ClientAccount findClient(Connection connection, long clientId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT id_client, prenom, nom, email, telephone FROM clients WHERE id_client = ?")) {
            query.setLong(1, clientId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new SQLException("Compte client absent après authentification.");
                return new ClientAccount(row.getLong("id_client"), row.getString("prenom"), row.getString("nom"), row.getString("email"), row.getString("telephone"));
            }
        }
    }

    private Map<String, Object> profile(ClientAccount client) {
        return data("id", client.id(), "firstName", client.firstName(), "lastName", client.lastName(),
                "name", (client.firstName() + " " + client.lastName()).trim(), "email", client.email(), "phone", client.phone());
    }

    private void myOrders(ClientAccount client, HttpServletResponse response) throws SQLException, IOException {
        List<Map<String, Object>> orders = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT tracking_code, statut, total, service_type, date_commande FROM commandes WHERE id_client = ? AND tracking_code IS NOT NULL ORDER BY date_commande DESC LIMIT 100")) {
            query.setLong(1, client.id());
            try (ResultSet rows = query.executeQuery()) { while (rows.next()) orders.add(data(
                    "trackingCode", rows.getString("tracking_code"), "status", rows.getString("statut"), "total", rows.getBigDecimal("total"),
                    "serviceType", rows.getString("service_type"), "createdAt", rows.getTimestamp("date_commande").toInstant().toString())); }
        }
        send(response, 200, data("orders", orders));
    }

    private void myReservations(ClientAccount client, HttpServletResponse response) throws SQLException, IOException {
        List<Map<String, Object>> reservations = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT r.tracking_code, r.statut, r.date_reservation, r.heure, r.nombre_personnes, t.numero_table " +
                     "FROM reservations r LEFT JOIN tables_restaurant t ON t.id_table = r.id_table " +
                     "WHERE r.id_client = ? AND r.tracking_code IS NOT NULL ORDER BY r.date_reservation DESC, r.heure DESC LIMIT 100")) {
            query.setLong(1, client.id());
            try (ResultSet rows = query.executeQuery()) { while (rows.next()) reservations.add(data(
                    "trackingCode", rows.getString("tracking_code"), "status", rows.getString("statut"),
                    "date", rows.getDate("date_reservation").toString(), "time", rows.getTime("heure").toString(),
                    "guests", rows.getInt("nombre_personnes"), "tableNumber", rows.getInt("numero_table"))); }
        }
        send(response, 200, data("reservations", reservations));
    }

    private static String bearer(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7) ? header.substring(7).trim() : null;
    }

    private static String hashToken(String token) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 is unavailable", ex); }
    }

    private static String[] splitName(String firstName, String lastName) {
        return new String[]{firstName.trim(), lastName.trim()};
    }

    private record ClientAccount(long id, String firstName, String lastName, String email, String phone) { }

    private void menu(HttpServletRequest request, HttpServletResponse response) throws SQLException, IOException {
        String category = clean(request.getParameter("category"));
        String search = clean(request.getParameter("q"));
        if (category.length() > 40 || search.length() > 100) throw new IllegalArgumentException("Recherche trop longue.");
        List<Map<String, Object>> items = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT id_menu, nom, categorie, description, prix, image FROM menus " +
                     "WHERE disponible = TRUE AND (? = '' OR categorie = ?) " +
                     "AND (? = '' OR nom ILIKE ? OR description ILIKE ?) ORDER BY categorie, nom LIMIT 200")) {
            String pattern = "%" + search + "%";
            query.setString(1, category); query.setString(2, category); query.setString(3, search);
            query.setString(4, pattern); query.setString(5, pattern);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    String image = rows.getString("image");
                    String imageUrl = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort()
                            + request.getContextPath() + "/Sary/Restaurant/" + java.net.URLEncoder.encode(
                            image == null ? "" : image, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
                    items.add(data("id", rows.getLong("id_menu"), "name", rows.getString("nom"),
                            "category", rows.getString("categorie"), "description", rows.getString("description"),
                            "price", rows.getBigDecimal("prix"), "currency", "MGA", "image", image,
                            "imageUrl", imageUrl));
                }
            }
        }
        send(response, 200, data("items", items, "currency", "MGA"));
    }

    private void availableTables(HttpServletRequest request, HttpServletResponse response) throws SQLException, IOException {
        LocalDate date = date(request.getParameter("date"));
        LocalTime time = time(request.getParameter("time"));
        int guests = queryInt(request.getParameter("guests"), "guests", 1, 30);
        List<Map<String, Object>> tables = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT t.id_table, t.numero_table, t.capacite FROM tables_restaurant t " +
                     "WHERE t.etat = 'DISPONIBLE' AND t.capacite >= ? " +
                     "AND NOT EXISTS (SELECT 1 FROM commandes o WHERE o.id_table = t.id_table AND o.statut = 'OUVERTE') " +
                     "AND NOT EXISTS (SELECT 1 FROM reservations r WHERE r.id_table = t.id_table " +
                     "AND r.date_reservation = ? AND r.statut <> 'ANNULEE' " +
                     "AND r.heure BETWEEN (?::time - INTERVAL '2 hour') AND (?::time + INTERVAL '2 hour')) " +
                     "ORDER BY t.numero_table")) {
            query.setInt(1, guests); query.setObject(2, date); query.setObject(3, time); query.setObject(4, time);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) tables.add(data("id", rows.getLong("id_table"), "number", rows.getInt("numero_table"), "capacity", rows.getInt("capacite")));
            }
        }
        send(response, 200, data("date", date.toString(), "time", time.toString(), "tables", tables));
    }

    private void createOrder(HttpServletRequest request, Map<String, Object> body, HttpServletResponse response) throws SQLException, IOException {
        ClientAccount client = authenticatedClient(request, response);
        if (client == null) return;
        String defaultName = (client.firstName() + " " + client.lastName()).trim();
        String name = optional(body, "guestName", defaultName);
        if (name.isEmpty()) name = defaultName;
        if (name.length() > 160) throw new IllegalArgumentException("Le nom est trop long.");
        String phone = optional(body, "phone", client.phone());
        if (phone.length() > 30) throw new IllegalArgumentException("Le numéro de téléphone est trop long.");
        String serviceType = optional(body, "serviceType", "A_EMPORTER");
        if (!"A_EMPORTER".equals(serviceType) && !"SUR_PLACE".equals(serviceType)) throw new IllegalArgumentException("Choisissez un mode de commande valide.");
        int guests = integer(body.getOrDefault("guests", BigDecimal.ONE), "guests", 1, 30);
        Long tableId = body.get("tableId") == null ? null : longValue(body.get("tableId"), "tableId", 1, Long.MAX_VALUE);
        if ("SUR_PLACE".equals(serviceType) && tableId == null) throw new IllegalArgumentException("Choisissez une table pour manger sur place.");
        if ("A_EMPORTER".equals(serviceType)) tableId = null;
        List<Object> lines = Json.array(body.get("items"));
        if (lines.isEmpty() || lines.size() > 20) throw new IllegalArgumentException("Ajoutez entre un et vingt plats.");

        UUID token = UUID.randomUUID();
        try (Connection connection = DatabaseConnect.getConnection()) {
            ensureMobileSchema(connection);
            connection.setAutoCommit(false);
            try {
                if (tableId != null) lockTableForNow(connection, tableId, guests);
                long orderId;
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO commandes (id_client, id_table, client_name, customer_phone, service_type, tracking_code, statut, date_commande, total) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'OUVERTE', CURRENT_TIMESTAMP, 0) RETURNING id_commande")) {
                    insert.setLong(1, client.id());
                    if (tableId == null) insert.setNull(2, Types.BIGINT); else insert.setLong(2, tableId);
                    insert.setString(3, name); insert.setString(4, phone); insert.setString(5, serviceType); insert.setObject(6, token);
                    try (ResultSet result = insert.executeQuery()) { result.next(); orderId = result.getLong(1); }
                }
                BigDecimal total = BigDecimal.ZERO;
                for (Object value : lines) {
                    Map<String, Object> line = Json.object(value);
                    long menuId = longValue(line.get("menuId"), "menuId", 1, Long.MAX_VALUE);
                    int quantity = integer(line.get("quantity"), "quantity", 1, 99);
                    String itemName; BigDecimal unitPrice;
                    try (PreparedStatement find = connection.prepareStatement(
                            "SELECT nom, prix FROM menus WHERE id_menu = ? AND disponible = TRUE FOR SHARE")) {
                        find.setLong(1, menuId);
                        try (ResultSet result = find.executeQuery()) {
                            if (!result.next()) throw new IllegalArgumentException("Un plat de votre panier n’est plus disponible.");
                            itemName = result.getString("nom"); unitPrice = result.getBigDecimal("prix");
                        }
                    }
                    BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO details_commande (id_commande, id_menu, item_name, quantite, unit_price, prix_total) VALUES (?, ?, ?, ?, ?, ?)")) {
                        insert.setLong(1, orderId); insert.setLong(2, menuId); insert.setString(3, itemName);
                        insert.setInt(4, quantity); insert.setBigDecimal(5, unitPrice); insert.setBigDecimal(6, lineTotal); insert.executeUpdate();
                    }
                    total = total.add(lineTotal);
                }
                try (PreparedStatement update = connection.prepareStatement("UPDATE commandes SET total = ? WHERE id_commande = ?")) {
                    update.setBigDecimal(1, total); update.setLong(2, orderId); update.executeUpdate();
                }
                if (tableId != null) {
                    try (PreparedStatement occupy = connection.prepareStatement("UPDATE tables_restaurant SET etat = 'OCCUPEE' WHERE id_table = ?")) {
                        occupy.setLong(1, tableId); occupy.executeUpdate();
                    }
                }
                connection.commit();
                send(response, 201, data("orderId", orderId, "trackingCode", token.toString(), "status", "OUVERTE", "total", total, "currency", "MGA"));
            } catch (Exception ex) {
                connection.rollback(); throw ex;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private void createReservation(HttpServletRequest request, Map<String, Object> body, HttpServletResponse response) throws SQLException, IOException {
        ClientAccount client = authenticatedClient(request, response);
        if (client == null) return;
        String defaultName = (client.firstName() + " " + client.lastName()).trim();
        String name = optional(body, "guestName", defaultName);
        if (name.isEmpty()) name = defaultName;
        if (name.length() > 160) throw new IllegalArgumentException("Le nom des convives est trop long.");
        String phone = optional(body, "phone", client.phone());
        if (phone.length() > 30) throw new IllegalArgumentException("Le numéro de téléphone est trop long.");
        LocalDate date = date(required(body, "date", 10)); LocalTime time = time(required(body, "time", 5));
        int guests = integer(body.get("guests"), "guests", 1, 30);
        long tableId = longValue(body.get("tableId"), "tableId", 1, Long.MAX_VALUE);
        String notes = optional(body, "notes", ""); if (notes.length() > 500) throw new IllegalArgumentException("La note est trop longue.");
        if (date.isBefore(LocalDate.now()) || (date.equals(LocalDate.now()) && time.isBefore(LocalTime.now().minusMinutes(5))))
            throw new IllegalArgumentException("Choisissez un horaire à venir.");
        UUID token = UUID.randomUUID(); long reservationId;
        try (Connection connection = DatabaseConnect.getConnection()) {
            ensureMobileSchema(connection);
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement available = connection.prepareStatement(
                        "SELECT id_table FROM tables_restaurant t WHERE id_table = ? AND etat = 'DISPONIBLE' AND capacite >= ? " +
                        "AND NOT EXISTS (SELECT 1 FROM commandes o WHERE o.id_table = t.id_table AND o.statut = 'OUVERTE') " +
                        "AND NOT EXISTS (SELECT 1 FROM reservations r WHERE r.id_table = t.id_table AND r.date_reservation = ? " +
                        "AND r.statut <> 'ANNULEE' AND r.heure BETWEEN (?::time - INTERVAL '2 hour') AND (?::time + INTERVAL '2 hour')) FOR UPDATE")) {
                    available.setLong(1, tableId); available.setInt(2, guests); available.setObject(3, date);
                    available.setObject(4, time); available.setObject(5, time);
                    try (ResultSet result = available.executeQuery()) {
                        if (!result.next()) throw new IllegalArgumentException("Cette table n’est plus disponible pour cet horaire.");
                    }
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO reservations (id_client, id_table, client_name, telephone, date_reservation, heure, nombre_personnes, statut, notes, tracking_code) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 'EN_ATTENTE', ?, ?) RETURNING id_reservation")) {
                    insert.setLong(1, client.id()); insert.setLong(2, tableId); insert.setString(3, name); insert.setString(4, phone);
                    insert.setObject(5, date); insert.setObject(6, time); insert.setInt(7, guests);
                    insert.setString(8, notes); insert.setObject(9, token);
                    try (ResultSet result = insert.executeQuery()) { result.next(); reservationId = result.getLong(1); }
                }
                connection.commit();
            } catch (Exception ex) { connection.rollback(); throw ex; }
            finally { connection.setAutoCommit(true); }
        }
        send(response, 201, data("reservationId", reservationId, "trackingCode", token.toString(), "status", "EN_ATTENTE"));
    }

    private void lockTableForNow(Connection connection, long tableId, int guests) throws SQLException {
        try (PreparedStatement check = connection.prepareStatement(
                "SELECT id_table FROM tables_restaurant t WHERE id_table = ? AND etat = 'DISPONIBLE' AND capacite >= ? " +
                "AND NOT EXISTS (SELECT 1 FROM commandes o WHERE o.id_table = t.id_table AND o.statut = 'OUVERTE') " +
                "AND NOT EXISTS (SELECT 1 FROM reservations r WHERE r.id_table = t.id_table AND r.date_reservation = CURRENT_DATE " +
                "AND r.statut <> 'ANNULEE' AND r.heure BETWEEN (CURRENT_TIME - INTERVAL '2 hour') AND (CURRENT_TIME + INTERVAL '2 hour')) FOR UPDATE")) {
            check.setLong(1, tableId); check.setInt(2, guests);
            try (ResultSet result = check.executeQuery()) { if (!result.next()) throw new IllegalArgumentException("Cette table n’est plus disponible."); }
        }
    }

    private void orderStatus(String rawToken, long clientId, HttpServletResponse response) throws SQLException, IOException {
        UUID token = token(rawToken);
        Map<String, Object> order;
        List<Map<String, Object>> items = new ArrayList<>();
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT id_commande, client_name, customer_phone, service_type, statut, total, date_commande " +
                     "FROM commandes WHERE tracking_code = ? AND id_client = ?")) {
            query.setObject(1, token); query.setLong(2, clientId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) { sendError(response, 404, "not_found", "Commande introuvable."); return; }
                order = data("orderId", row.getLong("id_commande"), "name", row.getString("client_name"),
                        "phone", row.getString("customer_phone"), "serviceType", row.getString("service_type"),
                        "status", row.getString("statut"), "total", row.getBigDecimal("total"),
                        "currency", "MGA", "createdAt", row.getTimestamp("date_commande").toInstant().toString());
            }
            try (PreparedStatement queryItems = connection.prepareStatement(
                    "SELECT item_name, quantite, unit_price, prix_total FROM details_commande " +
                    "WHERE id_commande = (SELECT id_commande FROM commandes WHERE tracking_code = ? AND id_client = ?) ORDER BY id_detail")) {
                queryItems.setObject(1, token); queryItems.setLong(2, clientId);
                try (ResultSet rows = queryItems.executeQuery()) {
                    while (rows.next()) items.add(data("name", rows.getString("item_name"), "quantity", rows.getInt("quantite"),
                            "unitPrice", rows.getBigDecimal("unit_price"), "lineTotal", rows.getBigDecimal("prix_total")));
                }
            }
        }
        order.put("items", items); send(response, 200, order);
    }

    private void reservationStatus(String rawToken, long clientId, HttpServletResponse response) throws SQLException, IOException {
        UUID token = token(rawToken);
        try (Connection connection = DatabaseConnect.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT r.client_name, r.date_reservation, r.heure, r.nombre_personnes, r.statut, t.numero_table " +
                     "FROM reservations r LEFT JOIN tables_restaurant t ON t.id_table = r.id_table WHERE r.tracking_code = ? AND r.id_client = ?")) {
            query.setObject(1, token); query.setLong(2, clientId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) { sendError(response, 404, "not_found", "Réservation introuvable."); return; }
                send(response, 200, data("name", row.getString("client_name"), "date", row.getDate("date_reservation").toString(),
                        "time", row.getTime("heure").toString(), "guests", row.getInt("nombre_personnes"),
                        "status", row.getString("statut"), "tableNumber", row.getInt("numero_table")));
            }
        }
    }

    private String readBody(HttpServletRequest request) throws IOException {
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            char[] buffer = new char[2048]; int read;
            while ((read = reader.read(buffer)) != -1) {
                body.append(buffer, 0, read);
                if (body.length() > MAX_BODY_CHARS) throw new IllegalArgumentException("La demande est trop volumineuse.");
            }
        }
        return body.toString();
    }

    private static String required(Map<String, Object> body, String key, int max) {
        Object value = body.get(key);
        if (!(value instanceof String text)) throw new IllegalArgumentException("Le champ « " + key + " » est obligatoire.");
        text = text.trim(); if (text.isEmpty() || text.length() > max) throw new IllegalArgumentException("Le champ « " + key + " » est invalide.");
        return text;
    }
    private static String optional(Map<String, Object> body, String key, String fallback) {
        Object value = body.get(key); return value == null ? fallback : value instanceof String text ? text.trim() : fallback;
    }
    private static int queryInt(String raw, String field, int min, int max) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("Le champ « " + field + " » est obligatoire.");
        try {
            int result = Integer.parseInt(raw.trim());
            if (result < min || result > max) throw new IllegalArgumentException("Le champ « " + field + " » est hors limites.");
            return result;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Le champ « " + field + " » est invalide.");
        }
    }
    private static int integer(Object value, String field, int min, int max) {
        long number = longValue(value, field, min, max); return Math.toIntExact(number);
    }
    private static long longValue(Object value, String field, long min, long max) {
        if (!(value instanceof Number number)) throw new IllegalArgumentException("Le champ « " + field + " » est obligatoire.");
        try {
            long result = new BigDecimal(number.toString()).longValueExact();
            if (result < min || result > max) throw new IllegalArgumentException("Le champ « " + field + " » est hors limites.");
            return result;
        } catch (ArithmeticException | NumberFormatException ex) { throw new IllegalArgumentException("Le champ « " + field + " » est invalide."); }
    }
    private static LocalDate date(String value) { try { return LocalDate.parse(value); } catch (DateTimeParseException ex) { throw new IllegalArgumentException("Choisissez une date valide."); } }
    private static LocalTime time(String value) { try { return LocalTime.parse(value); } catch (DateTimeParseException ex) { throw new IllegalArgumentException("Choisissez une heure valide."); } }
    private static UUID token(String raw) { try { return UUID.fromString(raw); } catch (RuntimeException ex) { throw new IllegalArgumentException("Code de suivi invalide."); } }
    private static String clean(String value) { return value == null ? "" : value.trim(); }

    private void sendError(HttpServletResponse response, int status, String code, String message) throws IOException {
        send(response, status, data("error", data("code", code, "message", message)));
    }
    private void send(HttpServletResponse response, int status, Object payload) throws IOException {
        byte[] content = Json.stringify(payload).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        response.setStatus(status); response.setContentType("application/json;charset=UTF-8");
        response.setContentLength(content.length); response.getOutputStream().write(content);
    }
    private static Map<String, Object> data(Object... keyValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) result.put((String) keyValues[i], keyValues[i + 1]);
        return result;
    }
}
