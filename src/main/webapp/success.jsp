<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8">
    <title>Succès</title>
    <!-- Inclure SweetAlert2 -->
    <script src="lib/sweetalert2/dist/sweetalert2.all.min.js"></script>
</head>
<body>

<script>
    Swal.fire({
        title: 'Succès !',
        text: 'Enregistrement réussi.',
        icon: 'success',
        confirmButtonText: 'OK'
    }).then(() => {
        // Rediriger vers la page de connexion (login.jsp) après confirmation
        window.location.href = 'login.jsp';
    });
</script>

</body>
</html>
