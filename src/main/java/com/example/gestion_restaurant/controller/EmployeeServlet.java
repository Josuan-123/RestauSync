package com.example.gestion_restaurant.controller;

import com.example.gestion_restaurant.dao.EmployeeDao;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.example.gestion_restaurant.model.Employees;

import java.io.IOException;
import java.util.List;

@WebServlet(name = "EmployeeServlet", urlPatterns = "/Employees")
public class EmployeeServlet extends HttpServlet {
    private final EmployeeDao employeeDao = new EmployeeDao();
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String search = request.getParameter("q");
        if (search == null) search = "";
        search = search.trim();
        if ("edit".equals(request.getParameter("action"))) {
            try {
                Employees employee = employeeDao.findById(parseId(request.getParameter("id")));
                if (employee != null) request.setAttribute("editEmployee", employee);
                else request.setAttribute("error", "not_found");
            } catch (Exception ex) {
                request.setAttribute("error", "db_unavailable");
            }
        }
        try {
            List<Employees> employees = employeeDao.findAll(search);
            if ("csv".equalsIgnoreCase(request.getParameter("export"))) {
                response.setContentType("text/csv; charset=UTF-8");
                response.setHeader("Content-Disposition", "attachment; filename=equipe.csv");
                java.io.PrintWriter csv = response.getWriter();
                csv.write('\uFEFF');
                csv.println("Prénom,Nom,Rôle,E-mail");
                for (Employees employee : employees) {
                    csv.println(csv(employee.getPrenom()) + "," + csv(employee.getNom()) + ","
                            + csv(employee.getRole()) + "," + csv(employee.getEmail()));
                }
                return;
            }
            request.setAttribute("employees", employees);
            request.setAttribute("search", search);
            request.getRequestDispatcher("/Employee.jsp").forward(request, response);
        } catch (Exception ex) {
            getServletContext().log("Impossible de charger l'équipe", ex);
            response.sendRedirect(request.getContextPath() + "/Employee.jsp?error=db_unavailable");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String action = request.getParameter("action");
        String idValue = request.getParameter("id_employe");
        try {
            if ("delete".equals(action)) {
                int id = parseId(idValue);
                if (!employeeDao.delete(id)) {
                    redirect(request, response, "/Employees?error=not_found"); return;
                }
                redirect(request, response, "/Employees?success=deleted");
                return;
            }

            String nom = clean(request.getParameter("nom"));
            String prenom = clean(request.getParameter("prenom"));
            String role = clean(request.getParameter("role"));
            String email = clean(request.getParameter("email"));
            if (nom.isEmpty() || prenom.isEmpty() || role.isEmpty() || nom.length() > 80
                    || prenom.length() > 80 || role.length() > 80 || email.length() > 160
                    || (!email.isEmpty() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
                redirect(request, response, idValue == null || idValue.isEmpty()
                        ? "/Ajout_Employee.jsp?error=invalid" : "/Employees?error=invalid");
                return;
            }
            Employees employee = new Employees(); employee.setNom(nom); employee.setPrenom(prenom); employee.setRole(role); employee.setEmail(email);
            boolean create = idValue == null || idValue.isEmpty();
            if (!create) employee.setId(parseId(idValue));
            if (!employeeDao.save(employee)) { redirect(request, response, "/Employees?error=not_found"); return; }
            redirect(request, response, create ? "/Employees?success=created" : "/Employees?success=updated");
        } catch (Exception ex) {
            getServletContext().log("Impossible d'enregistrer le membre de l'équipe", ex);
            redirect(request, response, idValue == null || idValue.isEmpty()
                    ? "/Ajout_Employee.jsp?error=db_unavailable" : "/Employees?error=db_unavailable");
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
