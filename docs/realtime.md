# Notifications en temps réel

## Connexion

1. Enregistrer puis activer un appareil et lui laisser son abonnement global actif (voir [devices.md](devices.md)).
2. Avec l’identité Basic du propriétaire, appeler `POST /api/v1/realtime/tickets` avec `{ "deviceId": "…" }`.
3. Ouvrir `ws://localhost:8080/ws/notifications` en envoyant les deux sous-protocoles retournés : `weather-station.v1` et `ticket.<token>`. Le ticket expire après 60 secondes et n’est consommable qu’une fois. Il est transmis dans le handshake WebSocket, jamais dans l’URL. Les origines sont limitées aux adresses configurées par `WEATHER_WEBSOCKET_ALLOWED_ORIGINS`.

Le serveur envoie `connected`, puis `measurement.created` pour les nouvelles mesures associées à un appareil actif abonné. Chaque message contient `eventId`, l’horodatage UTC de l’événement et la mesure normalisée. Une révocation ou le retrait de l’abonnement empêche toute nouvelle diffusion à l’appareil.

Les connexions acceptent au plus 30 messages `resume` par minute et un message entrant de 8 KiB maximum.

## Reconnexion et reprise

Le client conserve le dernier `eventId` reçu et envoie après reconnexion `{"type":"resume","lastEventId":"…"}`. Le serveur renvoie au plus 100 événements ordonnés puis `resume.completed` avec `nextCursor` et `moreAvailable`. Si `moreAvailable` est vrai, le client redemande la page suivante avec ce curseur.

Le même rattrapage est disponible avec `GET /api/v1/realtime/events?deviceId=…&after=…&limit=100`. Cette API vérifie que l’appareil appartient au compte (ou que le demandeur est opérateur/administrateur), qu’il est actif et abonné. Les événements incluent la mesure persistée; les clients doivent dédupliquer par `eventId`, car une panne entre l’envoi et le marquage peut produire une nouvelle livraison du même événement.

## Outbox

`MeasurementCreated` est écrit dans `outbox_event` avec la mesure dans sa transaction. Le relais ne voit donc l’événement qu’après le commit. Il réclame les événements avec `SKIP LOCKED` et un bail reprenable, notifie les observateurs, puis marque l’événement comme publié. Les erreurs du relais sont réessayées jusqu’à 10 fois; les erreurs persistantes sont visibles via `GET /api/v1/realtime/outbox-status` pour `ADMIN` et `OPERATOR`. Les envois échoués vers une session WebSocket sont journalisés, la session est fermée et le client récupère ses mesures par l’API d’historique. La fréquence de polling est réglable avec `WEATHER_OUTBOX_POLL_INTERVAL_MS` (1 000 ms par défaut).
