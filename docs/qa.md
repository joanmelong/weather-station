# Recette automatisée et manuelle

## Couverture automatisée

`WeatherStationAcceptanceTest` démarre le vrai backend sur un port éphémère et se connecte à PostgreSQL/PostGIS. Il vérifie les migrations Flyway, l'extension PostGIS et l'enregistrement d'un point SRID 4326, puis déroule le flux REST → mesure → outbox → WebSocket → reprise → export. Il contrôle également les contrats OpenAPI/WSDL, l'authentification, le rôle SUBSCRIBER, l'idempotence REST/SOAP et les limites de format/export.

`CsvMeasurementExportStrategyTest` vérifie l'en-tête et le format CSV vide, l'échappement des formules de tableur et la génération d'un vrai classeur XLS avec données numériques.

La CI utilise Java 25, un service PostGIS dédié, exécute Maven `verify`, construit la console web et publie `backend/target/surefire-reports/` comme artefact du workflow.

## Exécuter localement

1. Démarrer la base de test isolée :

   ```sh
   docker compose --profile test up -d --wait db-test
   ```

2. Depuis la racine, définir le profil et les identifiants de la base. Les valeurs par défaut de `application-test.properties` correspondent à Compose : `jdbc:postgresql://localhost:5433/weather_station_test`, `weather_station_test` / `weather_station_test_only`.
3. Lancer les tests avec JDK 25 :

   ```sh
   ./mvnw --batch-mode --no-transfer-progress -pl backend verify
   ```

   Sous Windows, utiliser `mvnw.cmd` dans PowerShell. Pour le profil Compose, la configuration par défaut suffit; si les variables existent déjà, fournir `SPRING_PROFILES_ACTIVE=test`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` et `SPRING_DATASOURCE_PASSWORD`.
4. Construire l'interface :

   ```sh
   cd frontend
   npm ci
   npm run build
   ```

5. Arrêter la base de test : `docker compose --profile test down`. Son système de fichiers temporaire est supprimé avec le conteneur.

## Vérifications manuelles

À effectuer sur un environnement de test local avec un compte ADMIN et un compte SUBSCRIBER. Ne pas utiliser de données réelles; les mesures créées doivent porter un identifiant `qa-` unique.

| Cas | Étapes | Résultat attendu |
| --- | --- | --- |
| Auth REST | Lire `/api/v1/status` sans identifiants, puis `/api/v1/session` avec un compte valide. | `401` sans identité; le compte authentifié et ses rôles sont renvoyés. |
| Permissions | Tenter `POST /api/v1/measurements` avec SUBSCRIBER, puis ADMIN. | `403` pour SUBSCRIBER; `201` pour ADMIN. |
| Idempotence REST | Répéter à l'identique le POST mesure avec la même paire source / `sourceObservationId`. | Le second appel renvoie `200`, le même `measurementId` et `duplicate=true`; une seule ligne de mesure et un événement outbox existent. |
| PostGIS / historique | Enregistrer une mesure avec latitude et longitude, puis filtrer `/api/v1/measurements` par source, paramètre et période. | La mesure apparaît une fois avec ses coordonnées; le point SQL est au SRID 4326. |
| SOAP | Consulter `/soap/weatherStation.wsdl`, appeler `GetMeasurements`, puis soumettre deux fois `RecordObservation` avec le même identifiant. | WSDL accessible; la première écriture SOAP est nouvelle, la seconde signale un doublon; SUBSCRIBER reçoit une faute d'autorisation s'il tente une écriture. |
| Temps réel et reprise | Enregistrer une mesure avant la connexion, activer un appareil et sa souscription, obtenir un ticket, ouvrir le WebSocket puis envoyer un message `resume` après le dernier curseur connu. | La trame `connected` arrive puis les événements manqués et `resume.completed`; les nouvelles mesures arrivent comme `measurement.created`. |
| Exports | Télécharger le même filtre en `format=csv` et `format=xls`, puis demander un format inconnu et `limit=5001`. | CSV UTF-8 avec BOM et en-têtes UTC; XLS ouvrable avec valeur numérique; formats/limites invalides renvoient `400`. Un résultat vide garde ses en-têtes. |
| Console web | Se connecter, consulter météo / historique, activer les notifications et utiliser les filtres et boutons d'export. | Les données correspondent à l'API; les vues s'actualisent, le rôle limite les commandes et les préférences d'unité restent après rechargement. |

Les contrats publiés sont `GET /openapi.yaml` et `GET /soap/weatherStation.wsdl`. Après une évolution de route ou de schéma SOAP, mettre à jour leur description/XSD et les assertions avant fusion.
