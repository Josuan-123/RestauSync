# Maison & Fourchette — application client

Application mobile React Native (Expo) dédiée aux clients : inscription et connexion, consultation de la même carte disponible dans l’administration, favoris, panier, commande à emporter ou sur place, réservation de table et historique synchronisé. Les prix restent en MGA et le paiement se fait auprès de l’équipe du restaurant.

## Lancer sur Android

Prérequis : Node.js 22.13 ou plus récent, Android Studio avec Android SDK et un téléphone Android en mode développeur (ou un émulateur).

```powershell
cd client-mobile
npm install
npx expo prebuild
npm run android
```

Metro démarre sur le port **8082** en mode réseau local ; WildFly garde le port **8081**. Ces deux serveurs doivent garder des ports distincts. Pour lancer Metro directement, utilisez `npm start` avec une build native ou `npm run start:expo-go` avec Expo Go. Le manifeste Expo annonce alors l’adresse du PC sur le réseau local, et non `127.0.0.1`.

L’application découvre l’API WildFly en arrière-plan. Une build de développement utilise Bonjour/mDNS ; Expo Go et les appareils sans Bonjour natif recherchent automatiquement le serveur sur le réseau local. Le client n’a jamais à saisir une adresse réseau.

## Connexion automatique au serveur du PC

1. Dans IntelliJ, redémarrez le profil WildFly du projet (Run ou Debug). Il doit écouter tout le réseau local (`-Djboss.bind.address=0.0.0.0`) sur le port HTTP `8081` (`port-offset=1`, car le port `8080` est souvent déjà pris). L’admin est alors sur `http://localhost:8081/Gestion_restaurant/`.
2. Connectez le téléphone et le PC au même Wi‑Fi ou au même partage de connexion. Android peut demander une autorisation de réseau local/Wi‑Fi.
3. Autorisez Java/WildFly dans le pare-feu Windows pour le réseau privé, port TCP `8081` et multicast mDNS UDP `5353`.
4. Ouvrez l’application. Elle recherche `_restaurant._tcp` puis, si Bonjour n’est pas disponible, détecte le réseau local et vérifie automatiquement les adresses usuelles de WildFly. Elle recommence au retour de l’app et après un changement de réseau, sans afficher d’adresse technique au client.

Le serveur publie le contexte web effectif, le port et l’adresse IPv4 de chaque interface active. Si l’adresse du PC change, Bonjour ou la recherche sur le sous-réseau retrouve le serveur. Les deux appareils doivent être sur le même réseau local et le Wi‑Fi doit autoriser les échanges entre appareils.

## Côté serveur

- La migration `src/main/resources/db/schema.sql` ajoute les comptes mobiles, les sessions, le lien client des commandes, les coordonnées client et les codes de suivi. Exécutez le schéma mis à jour dans PostgreSQL avant le premier déploiement de cette version.
- L’inscription crée un client dans la même table que l’administration ; son nom, son e-mail et son téléphone apparaissent alors dans `/Clients`. Les commandes et réservations de ce compte conservent le lien vers ce client.
- L’API publique mobile est servie sous `/api/v1` ; les pages d’administration restent sous leur filtre de session.
- Le serveur WildFly a besoin de la dépendance Maven JmDNS ajoutée dans le `pom.xml` pour annoncer son service sur le réseau.

## iOS

La configuration Bonjour iOS est incluse. Une compilation et signature iOS nécessitent macOS et Xcode.
