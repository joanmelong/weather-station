# ADR-0005 — Environnement local et test

- Statut : accepté
- Date : 2026-12-14

## Contexte

Les deux postes doivent utiliser un environnement PostgreSQL/PostGIS identique, avec une base de test jetable. La base ne doit pas être accessible depuis le réseau public.

## Décision

Docker Compose utilise l’image officielle `postgis/postgis:18-3.7`, actuellement PostgreSQL 18.7 et PostGIS 3.7.0, épinglée par son digest pour que chaque poste télécharge la même image. Les services `db` et `db-test` sont activés respectivement par les profils Compose `local` et `test`.

La base locale conserve ses données dans un volume Docker. La base de test utilise un système de fichiers temporaire. Les ports hôte 5432 et 5433 sont liés à `127.0.0.1`; le réseau Compose est interne. Le profil Spring `local` ou `test` crée la connexion PostgreSQL depuis les variables `SPRING_DATASOURCE_*`. Sans ces profils, le démarrage Spring Boot et son health check ne requièrent aucune base.

## Conséquences

- JDK 25 et Docker avec Docker Compose v2 sont requis pour le développement local documenté.
- Le digest doit être revérifié et mis à jour en même temps que le tag lors d’une actualisation d’image.
- Un changement majeur de PostgreSQL ou de chemin de données nécessite une sauvegarde/restauration et une PR dédiée; ne supprimez pas le volume local pour contourner une incompatibilité.
- Le backend se connecte au service publié sur la boucle locale du poste. Aucun port PostgreSQL n’est exposé sur une interface réseau externe.
