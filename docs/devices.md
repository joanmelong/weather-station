# Appareils et abonnement global

Un `SUBSCRIBER`, `OPERATOR` ou `ADMIN` enregistre un appareil par `POST /api/v1/devices`. Le serveur attribue l’appareil au compte authentifié, crée son abonnement global (tous les paramètres pris en charge) et répond avec un identifiant externe et un jeton d’activation à usage unique. Le jeton n’est retourné qu’à l’enregistrement; seule son empreinte SHA-256 est persistée.

L’appareil passe à `ACTIVE` en appelant `POST /api/v1/devices/activate` avec `externalId` et `activationToken`. Cette opération ne demande pas de rôle administrateur; la connaissance du jeton aléatoire de 256 bits autorise l’activation. Un jeton invalide ou déjà utilisé ne permet pas d’activer l’appareil.

Un abonné peut consulter uniquement ses appareils, révoquer les siens, et activer/désactiver l’abonnement global. Un `ADMIN` ou un `OPERATOR` peut gérer tous les appareils. La contrainte unique partielle PostgreSQL interdit les doublons d’abonnement global même en cas d’appels simultanés. Une révocation conserve l’historique et empêche les notifications WebSocket; elle ne supprime pas l’appareil ni ses références.
