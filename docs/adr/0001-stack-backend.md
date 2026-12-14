# ADR-0001 — Stack du backend

- Statut : accepté pour le socle
- Date : 2026-12-14

## Contexte

Le système expose des interfaces REST/JSON et SOAP/XML, conserve un historique météo et doit pouvoir fonctionner dans un seul déploiement pour le projet académique.

## Décision

Le backend utilise Java 25, Spring Boot 4.2.0 et Maven avec Maven Wrapper. Le build racine est un agrégateur Maven et `backend/` contient l’application exécutable. Spring MVC fournit le serveur HTTP; Spring Boot Actuator expose la santé technique. La compilation et les démarrages locaux utilisent le wrapper du dépôt afin d’éviter une version Maven globale imposée.

La base PostgreSQL/PostGIS, les migrations Flyway, SOAP, WebSocket et les autres intégrations seront ajoutés par leurs tickets dédiés, sans être chargés dans le démarrage minimal du socle.

## Conséquences

- JDK 25 est requis pour compiler l’application.
- La vérification `/actuator/health` ne nécessite pas de base de données.
- La version de Spring Boot est centralisée dans le POM racine.
