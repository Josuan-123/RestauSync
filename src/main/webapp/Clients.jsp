<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.gestion_restaurant.util.Html,com.example.gestion_restaurant.security.Csrf,com.example.gestion_restaurant.model.Clients,java.util.List" %>
<%
    request.setAttribute("activeNav", "clients");
    List<Clients> clients = (List<Clients>) request.getAttribute("clients");
    Clients editClient = (Clients) request.getAttribute("editClient");
    String search = (String) request.getAttribute("search");
    if (search == null) search = "";
    String success = request.getParameter("success");
    String error = request.getParameter("error");
    String notice = "created".equals(success) ? "Le client a été ajouté." : "updated".equals(success) ? "Les informations ont été mises à jour." : "deleted".equals(success) ? "Le client a été supprimé." : null;
    String problem = "not_found".equals(error) ? "Ce client n’existe plus." : "invalid".equals(error) ? "Vérifiez les informations saisies." : "db_unavailable".equals(error) ? "La base de données n’est pas disponible." : null;
    String context = request.getContextPath();
%>
<!DOCTYPE html>
<html lang="fr">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Clients | Maison &amp; Fourchette</title>
    <link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin><link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700&family=Playfair+Display:wght@600;700&display=swap" rel="stylesheet"><link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/remixicon/4.2.0/remixicon.css"><link rel="stylesheet" href="<%= context %>/assets/css/app.css"><link rel="stylesheet" href="<%= context %>/assets/css/premium.css"><link rel="stylesheet" href="<%= context %>/lib/sweetalert2/dist/sweetalert2.min.css"></head>
<body class="app-page">
<%@ include file="/WEB-INF/jspf/navbar.jspf" %>
<main class="page-shell">
    <section class="page-heading"><div><span class="eyebrow">RELATION CLIENT</span><h1>Vos clients</h1><p>Un accueil attentionné commence par une relation bien connue.</p></div><a class="primary-button" href="<%= context %>/Ajout_Clients.jsp"><i class="ri-user-add-line"></i> Ajouter un client</a></section>
    <% if (notice != null) { %><div class="notice"><i class="ri-checkbox-circle-line"></i> <%= notice %></div><% } %>
    <% if (problem != null) { %><div class="notice notice-error"><i class="ri-error-warning-line"></i> <%= problem %></div><% } %>
    <section class="panel panel-padding">
        <div class="toolbar"><form class="search-form" action="<%= context %>/Clients" method="get"><label class="search-box"><i class="ri-search-line"></i><input type="search" name="q" value="<%= Html.escape(search) %>" placeholder="Nom, téléphone ou e-mail" aria-label="Rechercher un client"></label><button class="secondary-button" type="submit">Rechercher</button></form><a class="secondary-button" href="<%= context %>/Clients?export=csv"><i class="ri-download-2-line"></i> Exporter CSV</a></div>
        <% if (editClient != null) { %>
        <div class="inline-edit"><div class="inline-edit-heading"><div><span class="eyebrow">MISE À JOUR</span><h2>Modifier <%= Html.escape(editClient.getPrenom() + " " + editClient.getNom()) %></h2></div><a class="small-icon-button" href="<%= context %>/Clients" aria-label="Fermer"><i class="ri-close-line"></i></a></div>
            <form action="<%= context %>/Clients" method="post"><input type="hidden" name="_csrf" value="<%= Csrf.token(session) %>"><input type="hidden" name="id_client" value="<%= editClient.getId() %>"><div class="form-grid">
                <div class="field"><label for="edit-nom">Nom</label><input id="edit-nom" name="nom" value="<%= Html.escape(editClient.getNom()) %>" maxlength="80" required></div>
                <div class="field"><label for="edit-prenom">Prénom</label><input id="edit-prenom" name="prenom" value="<%= Html.escape(editClient.getPrenom()) %>" maxlength="80" required></div>
                <div class="field"><label for="edit-email">E-mail</label><input id="edit-email" name="email" type="email" value="<%= Html.escape(editClient.getEmail()) %>" maxlength="160"></div>
                <div class="field"><label for="edit-telephone">Téléphone</label><input id="edit-telephone" name="telephone" type="tel" value="<%= Html.escape(editClient.getTelephone()) %>" maxlength="30"></div>
            </div><div class="form-actions"><a class="secondary-button" href="<%= context %>/Clients">Annuler</a><button class="primary-button" type="submit"><i class="ri-save-line"></i> Enregistrer</button></div></form>
        </div>
        <% } %>
        <% if (clients == null || clients.isEmpty()) { %>
        <div class="empty-state"><i class="ri-user-search-line"></i><h3><%= search.isEmpty() ? "Votre carnet est prêt." : "Aucun résultat." %></h3><p><%= search.isEmpty() ? "Ajoutez votre premier client pour commencer à construire une relation durable." : "Essayez avec un autre nom, téléphone ou e-mail." %></p><% if (search.isEmpty()) { %><a class="primary-button" href="<%= context %>/Ajout_Clients.jsp"><i class="ri-user-add-line"></i> Ajouter un client</a><% } %></div>
        <% } else { %>
        <div class="table-wrap"><table class="data-table"><thead><tr><th>Client</th><th>Coordonnées</th><th>Téléphone</th><th class="actions-heading">Actions</th></tr></thead><tbody>
        <% for (Clients client : clients) { %><tr><td><span class="table-primary"><%= Html.escape(client.getPrenom() + " " + client.getNom()) %></span></td><td><%= client.getEmail() == null || client.getEmail().isEmpty() ? "<span class=\"table-muted\">Non renseigné</span>" : Html.escape(client.getEmail()) %></td><td><%= client.getTelephone() == null || client.getTelephone().isEmpty() ? "<span class=\"table-muted\">Non renseigné</span>" : Html.escape(client.getTelephone()) %></td><td><div class="table-actions"><a class="small-icon-button" href="<%= context %>/Clients?action=edit&amp;id=<%= client.getId() %>" title="Modifier" aria-label="Modifier <%= Html.escape(client.getPrenom() + " " + client.getNom()) %>"><i class="ri-edit-line"></i></a><form action="<%= context %>/Clients" method="post" data-confirm="Supprimer ce client ? Cette action est définitive."><input type="hidden" name="_csrf" value="<%= Csrf.token(session) %>"><input type="hidden" name="action" value="delete"><input type="hidden" name="id_client" value="<%= client.getId() %>"><button class="small-icon-button danger" type="submit" title="Supprimer" aria-label="Supprimer <%= Html.escape(client.getPrenom() + " " + client.getNom()) %>"><i class="ri-delete-bin-line"></i></button></form></div></td></tr><% } %>
        </tbody></table></div><div class="table-summary"><span><strong><%= clients.size() %></strong> client<%= clients.size() > 1 ? "s" : "" %><%= search.isEmpty() ? "" : " trouvé(s)" %></span><span>Les données sont actualisées à chaque visite.</span></div>
        <% } %>
    </section>
    <footer class="app-footer"><span>Maison &amp; Fourchette</span><span>Les belles relations se cultivent.</span></footer>
</main><script src="<%= context %>/lib/sweetalert2/dist/sweetalert2.all.min.js"></script><script src="<%= context %>/assets/js/main.js"></script></body></html>
