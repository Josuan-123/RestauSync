<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.gestion_restaurant.util.Html,com.example.gestion_restaurant.util.MoneyFormat" %>
<%
    request.setAttribute("activeNav", "dashboard");
    String pseudo = (String) session.getAttribute("pseudo");
    long clients = request.getAttribute("clientCount") instanceof Number ? ((Number) request.getAttribute("clientCount")).longValue() : 0;
    long employees = request.getAttribute("employeeCount") instanceof Number ? ((Number) request.getAttribute("employeeCount")).longValue() : 0;
    long reservations = request.getAttribute("reservationCount") instanceof Number ? ((Number) request.getAttribute("reservationCount")).longValue() : 0;
    java.math.BigDecimal revenue = request.getAttribute("monthRevenue") instanceof java.math.BigDecimal ? (java.math.BigDecimal) request.getAttribute("monthRevenue") : java.math.BigDecimal.ZERO;
    String context = request.getContextPath();
%>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Tableau de bord | Maison &amp; Fourchette</title>
    <link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700&family=Playfair+Display:wght@600;700&display=swap" rel="stylesheet">
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/remixicon/4.2.0/remixicon.css">
    <link rel="stylesheet" href="<%= context %>/assets/css/app.css"><link rel="stylesheet" href="<%= context %>/assets/css/styles.css"><link rel="stylesheet" href="<%= context %>/assets/css/premium.css">
<link rel="stylesheet" href="<%= context %>/lib/sweetalert2/dist/sweetalert2.min.css"></head>
<body class="app-page dashboard-page">
<%@ include file="/WEB-INF/jspf/navbar.jspf" %>
<main class="page-shell dashboard-shell">
    <section class="dashboard-hero">
        <div class="dashboard-hero-copy"><span class="eyebrow"><i class="ri-sun-line"></i> VOTRE MAISON, VOTRE RYTHME</span><h1>Bonjour, <%= Html.escape(pseudo) %>.</h1><p>Votre restaurant en un coup d’œil. Que souhaitez-vous organiser aujourd’hui&nbsp;?</p><a class="primary-button" href="<%= context %>/Reservations?new=1"><i class="ri-calendar-check-line"></i> Créer une réservation</a></div>
        <div class="dashboard-hero-image"><img src="<%= context %>/Sary/Restaurant/adrien-olichon-ZgREXhl8ER0-unsplash.jpg" alt="Un restaurant chaleureux prêt à accueillir ses convives"><span class="image-caption"><i class="ri-heart-3-line"></i> L’art de recevoir, chaque jour.</span></div>
    </section>
    <% if (Boolean.TRUE.equals(request.getAttribute("databaseUnavailable"))) { %><div class="notice notice-error"><i class="ri-database-2-line"></i> La base de données n’est pas joignable. Configurez DB_PASSWORD et appliquez le schéma avant de consulter les chiffres.</div><% } %>
    <section class="stats-grid dashboard-stats" aria-label="Indicateurs du restaurant">
        <article class="stat-card panel"><div class="stat-top">Clients enregistrés <span class="stat-icon"><i class="ri-user-heart-line"></i></span></div><div class="stat-value"><%= clients %></div><div class="stat-note">Votre carnet d’habitués</div></article>
        <article class="stat-card panel"><div class="stat-top">Membres de l’équipe <span class="stat-icon"><i class="ri-team-line"></i></span></div><div class="stat-value"><%= employees %></div><div class="stat-note">Les personnes qui font la maison</div></article>
        <article class="stat-card panel"><div class="stat-top">Réservations du jour <span class="stat-icon"><i class="ri-calendar-event-line"></i></span></div><div class="stat-value"><%= reservations %></div><div class="stat-note">Hors réservations annulées</div></article>
        <article class="stat-card panel"><div class="stat-top">Ventes encaissées ce mois <span class="stat-icon"><i class="ri-funds-line"></i></span></div><div class="stat-value stat-value-money"><%= Html.escape(MoneyFormat.format(revenue)) %></div><div class="stat-note">Commandes marquées comme payées</div></article>
    </section>
    <section class="dashboard-section-heading"><div><span class="eyebrow">AU QUOTIDIEN</span><h2>Tout ce qu’il vous faut, à portée de main.</h2></div><span class="dashboard-date" id="current-date"></span></section>
    <section class="dashboard-cards">
        <a class="dashboard-feature feature-green" href="<%= context %>/Clients"><span class="dashboard-feature-icon"><i class="ri-user-heart-line"></i></span><span class="dashboard-feature-arrow"><i class="ri-arrow-up-right-line"></i></span><span class="eyebrow">VOTRE CLIENTÈLE</span><h3>Chaque visite<br>compte.</h3><p>Retrouvez les coordonnées et les préférences de vos clients.</p><strong>Gérer les clients <i class="ri-arrow-right-line"></i></strong></a>
        <a class="dashboard-feature feature-amber" href="<%= context %>/Carte"><span class="dashboard-feature-icon"><i class="ri-book-open-line"></i></span><span class="dashboard-feature-arrow"><i class="ri-arrow-up-right-line"></i></span><span class="eyebrow">LA CARTE DU RESTAURANT</span><h3>De bons plats,<br>bien présentés.</h3><p>Actualisez les plats, les catégories et les prix.</p><strong>Découvrir la carte <i class="ri-arrow-right-line"></i></strong></a>
        <a class="dashboard-feature feature-sage" href="<%= context %>/Commandes"><span class="dashboard-feature-icon"><i class="ri-receipt-line"></i></span><span class="dashboard-feature-arrow"><i class="ri-arrow-up-right-line"></i></span><span class="eyebrow">LE SERVICE</span><h3>Les commandes<br>en toute clarté.</h3><p>Préparez, suivez et encaissez les commandes de vos tables.</p><strong>Ouvrir les commandes <i class="ri-arrow-right-line"></i></strong></a>
    </section>
    <footer class="app-footer"><span><i class="ri-restaurant-2-line"></i> Maison &amp; Fourchette</span><span>Une gestion simple, à votre image.</span></footer>
</main>
<script src="<%= context %>/lib/sweetalert2/dist/sweetalert2.all.min.js"></script><script src="<%= context %>/assets/js/main.js"></script>
</body>
</html>
