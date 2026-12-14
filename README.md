# Weather Station

Système météo pédagogique destiné aux travaux pratiques de la filière Météorologie. Le projet centralise des mesures historisées provenant d’un générateur de démonstration et d’un fournisseur externe, puis les expose à une console et à des applications tierces.

## Périmètre technique

- Backend Java / Spring Boot organisé en monolithe modulaire.
- Base PostgreSQL avec extension PostGIS.
- Intégrations REST/JSON, SOAP/XML et WebSocket.
- Sources simulées et Open-Meteo; aucune sonde physique n’est intégrée au périmètre initial.
- Historique des mesures et exports CSV/XLS.

Les décisions détaillées, le diagramme des dépendances et les tickets se trouvent dans [docs/ROADMAP.md](docs/ROADMAP.md). Les documents de conception et les diagrammes sont dans `docs/`.

## État du dépôt

Le squelette Spring Boot et les frontières modulaires du backend sont en place. `frontend/` et `infra/` seront complétés par leurs tickets de la roadmap. Les choix de stack et les décisions d’architecture sont résumés dans [docs/adr/](docs/adr/); le client React/TypeScript reste une proposition à valider entre les membres du binôme. Les règles de dépendance des modules sont décrites dans [docs/architecture/module-boundaries.md](docs/architecture/module-boundaries.md).

Pour lancer le backend seul avec un JDK 25 installé : `./mvnw -pl backend spring-boot:run` (Windows : `mvnw.cmd -pl backend spring-boot:run`). Le contrôle de santé sans base est disponible sur `http://localhost:8080/actuator/health`. Docker Compose et les consignes d’installation complètes seront ajoutés par `WSI-ENV-001`.

## Contribution

1. Choisir un ticket prêt dans le GitHub Project et vérifier que ses dépendances sont terminées.
2. Créer une branche courte depuis `main` : `feat/WSI-...`, `fix/WSI-...` ou `docs/WSI-...`.
3. Lier la PR au ticket avec `Closes #<numéro>` et décrire le résultat ainsi que les vérifications effectuées.
4. Demander une revue au binôme; fusionner uniquement quand les contrôles CI sont verts et les critères d’acceptation satisfaits.
5. Utiliser des messages de commit lisibles, idéalement `feat(WSI-...): ...`, `fix(WSI-...): ...` ou `docs(WSI-...): ...`.

Ne poussez jamais directement sur `main`. Ne commitez pas de secrets, de fichier `.env`, de clés, ni de données personnelles. Toute modification de schéma doit inclure une migration versionnée et toute décision qui change la conception doit mettre à jour la documentation correspondante.

## Prérequis et démarrage

Les prérequis et commandes de lancement seront ajoutés avec `WSI-ENV-001`. La configuration locale sera fournie par Docker Compose; utilisez `.env.example` comme référence et gardez votre `.env` local hors Git.

## Licence

Projet académique. Ajouter une licence explicite seulement après accord des auteurs et de l’établissement.
