<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.gestion_restaurant.security.Csrf" %>
<%
    if (session.getAttribute("pseudo") != null) {
        response.sendRedirect(request.getContextPath() + "/Dashboard");
        return;
    }
    String context = request.getContextPath();
    String error = request.getParameter("error");
    String message = "";
    if ("login_failed".equals(error)) message = "Identifiant ou mot de passe invalide.";
    else if ("password_mismatch".equals(error)) message = "Les deux mots de passe ne correspondent pas.";
    else if ("weak_password".equals(error)) message = "Choisissez un mot de passe d’au moins 10 caractères.";
    else if ("invalid_pseudo".equals(error)) message = "Le pseudo doit compter de 3 à 40 lettres ou chiffres.";
    else if ("account_exists".equals(error)) message = "Ce pseudo est déjà utilisé.";
    else if ("db_unavailable".equals(error)) message = "Base de données inaccessible. Vérifiez sa configuration.";
%>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#f7f7f4">
    <title>Connexion | Maison &amp; Fourchette</title>
    <link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700&family=Playfair+Display:wght@600;700&display=swap" rel="stylesheet">
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/remixicon/4.2.0/remixicon.css">
    <link rel="stylesheet" href="<%= context %>/assets/css/auth.css">
</head>
<body class="auth-page">
<main class="auth-layout">
    <section class="auth-visual">
        <img class="auth-photo" src="<%= context %>/Sary/Restaurant/patrick-tomasso-NlcCPeKNmwg-unsplash.jpg" alt="Une table dressée dans un restaurant chaleureux">
        <div class="auth-visual-shade"></div>
        <a class="auth-brand" href="<%= context %>/login.jsp"><span class="brand-mark"><i class="ri-restaurant-2-line"></i></span><span><strong>Maison <em>&amp;</em> Fourchette</strong><small>GESTION DE RESTAURANT</small></span></a>
        <div class="auth-quote"><span class="eyebrow-light">LA MAISON EST OUVERTE</span><h1>Les bons moments<br>se partagent.</h1><p>Une gestion simple pour se concentrer sur l’essentiel : bien recevoir.</p></div>
        <div class="auth-photo-credit">Maison &amp; Fourchette <span>·</span> Gestion au quotidien</div>
    </section>
    <section class="auth-content">
        <div class="auth-card">
            <span class="auth-kicker">VOTRE ESPACE DE GESTION</span>
            <div class="auth-heading"><h2 id="auth-title">Bon retour parmi nous.</h2><p id="auth-subtitle">Connectez-vous pour accéder à votre restaurant.</p></div>
            <% if (!message.isEmpty()) { %><div class="auth-alert"><i class="ri-error-warning-line"></i><span><%= message %></span></div><% } %>
            <% if ("1".equals(request.getParameter("registered"))) { %><div class="auth-success"><i class="ri-checkbox-circle-line"></i> Compte créé. Vous pouvez vous connecter.</div><% } %>
            <form class="auth-form" id="login-form" action="<%= context %>/login" method="post">
                <input type="hidden" name="_csrf" value="<%= Csrf.token(session) %>">
                <label for="login-pseudo">Pseudo</label><div class="auth-input"><i class="ri-user-3-line"></i><input id="login-pseudo" name="Pseudo" type="text" autocomplete="username" placeholder="Votre pseudo" required maxlength="40"></div>
                <label for="login-password">Mot de passe</label><div class="auth-input"><i class="ri-lock-2-line"></i><input id="login-password" name="Password" type="password" autocomplete="current-password" placeholder="Votre mot de passe" required><button class="password-toggle" type="button" data-toggle-password="login-password" aria-label="Afficher le mot de passe"><i class="ri-eye-line"></i></button></div>
                <button class="auth-submit" type="submit">Se connecter <i class="ri-arrow-right-line"></i></button>
            </form>
            <form class="auth-form" id="signup-form" action="<%= context %>/SignUp" method="post" hidden>
                <input type="hidden" name="_csrf" value="<%= Csrf.token(session) %>">
                <label for="signup-pseudo">Pseudo</label><div class="auth-input"><i class="ri-user-3-line"></i><input id="signup-pseudo" name="Pseudo" type="text" autocomplete="username" placeholder="3 à 40 caractères" required minlength="3" maxlength="40" pattern="[A-Za-zÀ-ÿ0-9._-]+"></div>
                <label for="signup-password">Mot de passe</label><div class="auth-input"><i class="ri-lock-2-line"></i><input id="signup-password" name="Password" type="password" autocomplete="new-password" placeholder="10 caractères minimum" required minlength="10"><button class="password-toggle" type="button" data-toggle-password="signup-password" aria-label="Afficher le mot de passe"><i class="ri-eye-line"></i></button></div>
                <label for="signup-confirm">Confirmer le mot de passe</label><div class="auth-input"><i class="ri-lock-2-line"></i><input id="signup-confirm" name="Conf_Pass" type="password" autocomplete="new-password" placeholder="Répétez le mot de passe" required minlength="10"></div>
                <button class="auth-submit" type="submit">Créer mon compte <i class="ri-arrow-right-line"></i></button>
            </form>
            <p class="auth-switch"><span id="switch-prompt">Nouveau dans la maison&nbsp;?</span> <button type="button" id="auth-switch">Créer un compte</button></p>
            <div class="auth-foot"><i class="ri-shield-check-line"></i> Vos accès restent privés et sécurisés.</div>
        </div>
    </section>
</main>
<script src="<%= context %>/assets/js/auth.js"></script>
</body>
</html>
