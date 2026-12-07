# Architecture de l'application

L'application suit une architecture MVC adaptée à Jakarta Servlet et JSP :

- **Model** (`com.example.gestion_restaurant.model`) : objets métier transmis entre les couches.
- **View** : pages JSP de `src/main/webapp`, qui affichent les attributs préparés par les contrôleurs.
- **Controller** (`com.example.gestion_restaurant.controller`) : servlets qui traitent les requêtes, valident les entrées et choisissent la vue ou la redirection.
- **DAO** (`com.example.gestion_restaurant.dao`) : accès JDBC et requêtes SQL. Les modules Clients et Employés utilisent `ClientDao` et `EmployeeDao`.
- **Config / Security / Util** : configuration de connexion, sécurité HTTP et fonctions partagées.

Pour les nouveaux écrans, conserver cette séparation : aucune requête JDBC dans une JSP; placer les requêtes dans un DAO, appeler le DAO depuis une servlet, puis transmettre les données à la JSP avec `request.setAttribute`.

> Migration en cours : les servlets Clients et Employés sont déjà reliées à leurs DAO. Les modules existants (commandes, réservations, tables, menu, rapports et comptes) contiennent encore des requêtes JDBC dans leurs servlets et devront être déplacés progressivement vers des DAO dédiés pour que toute l'application respecte uniformément cette règle.
