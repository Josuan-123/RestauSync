# Maison & Fourchette

Application web de gestion de restaurant, développée en Java 17, JSP/Servlets Jakarta et PostgreSQL. Le WAR se déploie sur JBoss EAP 8 / WildFly compatible avec Servlet 6.0.

## Fonctionnalités

- Tableau de bord avec chiffres issus de la base, réservations du jour et ventes encaissées.
- Gestion des clients et de l’équipe : ajout, recherche, modification, suppression et export CSV.
- Réservations : création, suivi du statut, notes et suppression.
- Carte : création et gestion des plats, catégories, photos locales, prix et disponibilité.
- Commandes : composition multi-plats, calcul transactionnel du montant, encaissement ou annulation.
- Rapports : ventes hebdomadaires, ticket moyen et plats les plus vendus.
- Interface responsive en français, barre de navigation commune et thème clair/sombre.
- Comptes protégés par hachage PBKDF2; les mots de passe existants en clair sont migrés au premier accès réussi.

## Première installation

1. Créer la base PostgreSQL `Gestion_de_restaurant`.
2. Exécuter le script `src/main/resources/db/schema.sql` dans cette base. Il conserve les tables clients/employés existantes et crée les tables métier manquantes. Il élargit la colonne de mot de passe pour accepter les hachages.
3. Pour cette installation IntelliJ, les paramètres locaux sont lus depuis `.idea/restaurant-db.properties`, fichier ignoré par Git. Dans un autre environnement, définir les propriétés JVM `restaurant.db.url`, `restaurant.db.user`, `restaurant.db.password` ou les variables `DB_URL`, `DB_USER`, `DB_PASSWORD`.
4. Lancer `JBoss/WildFly 29` avec `-Djboss.bind.address=0.0.0.0 -Djboss.socket.binding.port-offset=1`. Le serveur écoute alors le réseau local sur le port HTTP 8081 (le port 8080 est souvent déjà occupé). Le contexte de l’application est `/Gestion_restaurant`.

Les propriétés JVM priment sur les variables d’environnement. Dans un autre environnement, ne recopiez pas le mot de passe dans un fichier suivi par Git.

## Build Maven

```powershell
./mvnw.cmd -DskipTests package
```

Le fichier déployable est généré dans `target/Gestion_restaurant-1.0-SNAPSHOT.war`.

## Notes de sécurité

- Ne commitez jamais `DB_PASSWORD`; configurez-le localement dans IntelliJ ou dans l’environnement du serveur.
- Les mutations utilisent POST et un jeton CSRF associé à la session.
- Le driver JDBC est empaqueté dans le WAR; les identifiants de base restent fournis à l’exécution.
