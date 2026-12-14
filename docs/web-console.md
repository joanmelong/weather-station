# Console météo

La console `frontend/` est un client navigateur React/TypeScript. Elle consomme l'API REST versionnée et le flux WebSocket; SOAP reste destiné aux intégrations tierces. Le serveur Vite relaie ces appels vers le backend pendant le développement.

## Démarrage local

1. Démarrer PostGIS et l'API selon les instructions du README.
2. Depuis `frontend/`, exécuter `npm ci`, puis `npm run dev`.
3. Ouvrir `http://localhost:5173` et se connecter avec un compte applicatif.

`WEATHER_API_PROXY_TARGET` permet de remplacer la cible par défaut `http://127.0.0.1:8080`. Pour une mise en production, servir la console derrière un reverse proxy qui relaie `/api`, `/ws`, `/actuator`, `/openapi.yaml` et `/soap` vers le backend.

## Rôles et données

- `ADMIN` et `OPERATOR` voient les outils opérationnels autorisés par l'API.
- `ADMIN` peut créer des comptes depuis les réglages.
- `ADMIN`, `OPERATOR` et `SUBSCRIBER` peuvent activer un appareil navigateur et recevoir les notifications temps réel.
- `API_CLIENT` est un rôle d'intégration; l'interface ne lui expose pas les actions de supervision.

Le frontend masque les commandes indisponibles pour améliorer la navigation. Les autorisations restent appliquées par le backend, qui est l'autorité de sécurité.

Les dernières mesures et les états de source proviennent du backend. Les prévisions affichées sont uniquement celles déjà enregistrées avec `dataKind=FORECAST`; la console n'invente pas de valeurs. La carte n'affiche que les mesures munies de coordonnées, et la vue liste reste disponible sinon. La température peut être présentée en Celsius ou Fahrenheit; l'API conserve les unités canoniques.

## Temps réel et confidentialité

À l'activation, le navigateur enregistre un appareil associé au compte, l'active avec son jeton à usage unique, crée un ticket WebSocket de courte durée et ouvre le flux. À la reconnexion, il demande la reprise des événements après le curseur reçu et recharge l'historique REST. L'arrêt du flux désactive le client temps réel de la session.

Les identifiants HTTP Basic restent en mémoire de l'onglet et ne sont pas stockés dans `localStorage`. Seules les préférences d'affichage (unité et intervalle d'actualisation) sont mémorisées localement.

Les tuiles cartographiques utilisent OpenStreetMap avec l'attribution visible. Elles requièrent une connexion Internet; le reste de la console continue d'afficher les informations déjà chargées sans carte.

## Vérification

```sh
npm ci
npm run build
```
