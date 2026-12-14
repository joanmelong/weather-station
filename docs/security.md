# Authentification et rôles

Les endpoints REST et SOAP utilisent HTTP Basic sans session. En production, ils doivent être servis derrière HTTPS. Les secrets restent dans l’environnement et ne sont jamais journalisés; les mots de passe sont stockés sous forme BCrypt. L’endpoint de santé `/actuator/health` et le contrat `/openapi.yaml` sont publics. Le WSDL est accessible publiquement, mais les opérations SOAP requièrent une identité.

Pour créer le premier administrateur en profil local, définir `WEATHER_ADMIN_USERNAME` et `WEATHER_ADMIN_PASSWORD` (au moins 12 caractères et au plus 72 octets UTF-8) dans l’environnement du processus avant son démarrage. La création est effectuée une seule fois si le nom n’existe pas. Aucun identifiant par défaut n’est installé. Un administrateur peut ensuite créer les utilisateurs par `POST /api/v1/security/users`.

| Rôle | Accès |
| --- | --- |
| `ADMIN` | Lecture, ingestion, gestion des sources et création des comptes; opérations SOAP et WebSocket autorisées selon les droits de l’appareil. |
| `OPERATOR` | Lecture, ingestion et gestion du catalogue de sources. |
| `SUBSCRIBER` | Lecture REST/SOAP et gestion de ses propres appareils et abonnements. |
| `API_CLIENT` | Lecture des sources, paramètres et mesures, et soumission des mesures; aucun accès aux comptes, aux sources d’administration ou aux appareils. |

Les routes de gestion des sources historiques `/api/sources/**` sont réservées à `ADMIN` et `OPERATOR`. Les accès aux autres routes sont refusés par défaut. Les opérations WebSocket exigent un ticket aléatoire à usage unique de 60 secondes, délivré après vérification du propriétaire et de l’état de l’appareil; le handshake valide le ticket et l’origine avant d’accepter la connexion.

Les requêtes `POST`, `PUT` et `PATCH` sont limitées à 256 KiB. Une limite par adresse IP de 120 requêtes par minute s’applique aux interfaces applicatives et SOAP; le seuil est configurable avec `weather.security.rate-limit-per-minute`. Les dépassements retournent `413 REQUEST_TOO_LARGE` ou `429 RATE_LIMITED`. Les réponses REST d’authentification utilisent `401 UNAUTHORIZED` et `403 FORBIDDEN` au format JSON.
