package com.example.gestion_restaurant.controller;

import com.example.gestion_restaurant.dao.ClientDao;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.example.gestion_restaurant.model.Clients;

import java.io.IOException;
import java.util.List;

@WebServlet(name = "ClientsServlet", urlPatterns = "/Clients")
public class ClientsServlet extends HttpServlet {
    private final ClientDao clientDao = new ClientDao();
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String search = request.getParameter("q");
        if (search == null) search = "";
        search = search.trim();
        if ("edit".equals(request.getParameter("action"))) {
            try {
                Clients client = clientDao.findById(parseId(request.getParameter("id")));
                if (client != null) request.setAttribute("editClient", client);
                else request.setAttribute("error", "not_found");
            } catch (Exception ex) {
                request.setAttribute("error", "db_unavailable");
            }
        }
        try {
            List<Clients> clients = clientDao.findAll(search);
            if ("csv".equalsIgnoreCase(request.getParameter("export"))) {
                response.setContentType("text/csv; charset=UTF-8");
                response.setHeader("Content-Disposition", "attachment; filename=clients.csv");
                java.io.PrintWriter csv = response.getWriter();
                csv.write('\uFEFF');
                csv.println("Prénom,Nom,E-mail,Téléphone");
                for (Clients client : clients) {
                    csv.println(csv(client.getPrenom()) + "," + csv(client.getNom()) + ","
                            + csv(client.getEmail()) + "," + csv(client.getTelephone()));
                }
                return;
            }
            request.setAttribute("clients", clients);
            request.setAttribute("search", search);
            request.getRequestDispatcher("/Clients.jsp").forward(request, response);
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger les clients", ex);
            response.sendRedirect(request.getContextPath() + "/Clients.jsp?error=db_unavailable");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String action = request.getParameter("action");
        String idValue = request.getParameter("id_client");
        try {
            if ("delete".equals(action)) {
                int id = parseId(idValue);
                if (!clientDao.delete(id)) {
                    redirect(request, response, "/Clients?error=not_found"); return;
                }
                redirect(request, response, "/Clients?success=deleted");
                return;
            }

            String nom = clean(request.getParameter("nom"));
            String prenom = clean(request.getParameter("prenom"));
            String email = clean(request.getParameter("email"));
            String telephone = clean(request.getParameter("telephone"));
            if (nom.isEmpty() || prenom.isEmpty() || nom.length() > 80 || prenom.length() > 80
                    || email.length() > 160 || telephone.length() > 30
                    || (!email.isEmpty() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
                redirect(request, response, idValue == null || idValue.isEmpty()
                        ? "/Ajout_Clients.jsp?error=invalid" : "/Clients?error=invalid");
                return;
            }
            Clients client = new Clients(); client.setNom(nom); client.setPrenom(prenom); client.setEmail(email); client.setTelephone(telephone);
            boolean create = idValue == null || idValue.isEmpty();
            if (!create) client.setId(parseId(idValue));
            if (!clientDao.save(client)) { redirect(request, response, "/Clients?error=not_found"); return; }
            redirect(request, response, create ? "/Clients?success=created" : "/Clients?success=updated");
        } catch (Exception ex) {
            getServletContext().log("Impossible d'enregistrer le client", ex);
            redirect(request, response, idValue == null || idValue.isEmpty()
                    ? "/Ajout_Clients.jsp?error=db_unavailable" : "/Clients?error=db_unavailable");
        }
    }

    private int parseId(String value) {
        int id = Integer.parseInt(value);
        if (id < 1) throw new IllegalArgumentException("Identifiant invalide");
        return id;
    }

    private String clean(String value) { return value == null ? "" : value.trim(); }

    private String csv(String value) {
        return "\"" + (value == null ? "" : value.replace("\"", "\"\"")) + "\"";
    }

    private void redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(request.getContextPath() + path);
    }
}
