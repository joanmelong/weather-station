# Roadmap d’implémentation — Weather Station

Roadmap issue des documents de conception du projet de station météorologique. Elle transforme le périmètre confirmé en étapes, tickets GitHub et critères de livraison. Les tickets sont rédigés pour être copiés comme issues GitHub; ils ne sont pas encore publiés dans un dépôt distant.

## 1. Périmètre de référence

Les décisions suivantes viennent des documents de conception et constituent la base des tickets :

- Le projet académique ne raccorde pas de capteurs physiques. Il combine des données simulées et une source météo externe Open-Meteo.
- Le backend est un monolithe modulaire Java/Spring Boot, organisé en couches et livré comme une seule application.
- La persistance est PostgreSQL avec PostGIS. Les mesures sont historisées, et les emplacements sont représentés sans limiter le modèle aux trois paramètres initiaux.
- Les deux interfaces d’intégration sont requises : REST/JSON et SOAP/XML. WebSocket sert à la mise à jour en temps réel.
- Les appareils enregistrés reçoivent les mises à jour selon le modèle d’abonnement global retenu dans la conception.
- Les exports CSV et XLS sont proposés. Les rôles retenus sont ADMIN, OPERATOR, SUBSCRIBER et API_CLIENT.
- Les mesures externes, simulées, observations et prévisions doivent rester identifiables par leur provenance et leur nature.
- Les patterns à matérialiser sont Factory Method, Adapter, Strategy, Observer, Repository et Facade. Repository est un pattern d’accès aux données, pas un pattern GoF.

Le choix du client web n’est pas spécifié dans les documents. La roadmap propose React + TypeScript + Vite pour le tableau de bord navigateur; remplacez ce choix par la technologie convenue entre vous avant le ticket WSI-WEB-001. Les applications mobile natives et les notifications push sont hors MVP, sauf décision contraire.

## 2. Choix d’implémentation proposés

Versions repérées le 9 décembre 2026; épinglez les versions exactes dans les fichiers de build et les images Docker au moment de créer le dépôt, puis mettez-les à jour par PR.

| Élément | Proposition | Usage |
| --- | --- | --- |
| Backend | OpenJDK 25 LTS, Spring Boot 4.2.x, Maven Wrapper | API, logique métier, SOAP, WebSocket et tâche d’ingestion |
| Base | PostgreSQL 18.x + PostGIS 3.7.x | Historique, données d’application, index géospatiaux et outbox |
| Client web | React 19.3, TypeScript, Vite 8.x, Node 24 LTS | Console météo et affichage navigateur |
| Environnement local | Docker Compose | Base PostGIS et exécution locale reproductible |
| Gestion de schéma | Flyway | Migrations versionnées et rejouables |
| CI | GitHub Actions | Compilation, tests, contrôles de format et de contrat |
| Contrats | OpenAPI pour REST, WSDL/XSD pour SOAP | Documentation et vérification des interfaces |

Références de versions : [système requis Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html), [feuille de route Java](https://www.oracle.com/java/technologies/java-se-support-roadmap.html), [versions PostgreSQL supportées](https://www.postgresql.org/support/versioning/), [notes PostGIS 3.7](https://www.postgis.net/docs/release_notes.html), [versions Node.js](https://nodejs.org/en/about/previous-releases), [React 19.3](https://react.dev/blog/2026/09/09/react-19-3), [guide Vite](https://vite.dev/guide/). Vérifiez les compatibilités exactes des bibliothèques SOAP, PostGIS/JPA et du pilote PostgreSQL avant de figer le premier build.

## 3. Création du dépôt GitHub et configuration initiale

### Créer le dépôt

1. Créer un dépôt GitHub nommé `weather-station` (ou le nom convenu), sans générer un second README si le dépôt local est initialisé depuis ce document.
2. Choisir la visibilité selon les règles de l’établissement; inviter le binôme et l’enseignant si nécessaire avec les droits minimums utiles.
3. Créer les branches `main` et `develop` uniquement si vous choisissez explicitement un flux GitFlow. Recommandation pour deux personnes : `main` protégée et branches courtes `feat/WSI-...`, `fix/WSI-...`, `docs/WSI-...`, fusionnées par Pull Request.
4. Protéger `main` : PR obligatoire, au moins une approbation de l’autre membre, vérifications CI obligatoires, interdiction de pousser directement et de forcer le push.
5. Ajouter les labels : `type:feature`, `type:bug`, `type:docs`, `priority:high`, `priority:medium`, `priority:low`, `status:blocked`, `area:backend`, `area:frontend`, `area:infra`, `area:qa`.
6. Créer un GitHub Project avec les colonnes `Backlog`, `Ready`, `In progress`, `Review`, `Done`; ajouter priorité, phase, estimation, responsable et dépendances.
7. Activer Issues et Pull Requests. Ajouter un modèle d’issue reprenant les rubriques ci-dessous et un modèle de PR comprenant ticket lié, résumé, preuve de validation et migrations éventuelles.

### Structure du monorepo

```text
weather-station/
├── backend/                 # application Spring Boot
├── frontend/                # console web React (choix proposé)
├── infra/                   # Docker Compose et configuration locale
├── docs/                    # ADR, contrats, diagrammes et guide d’exploitation
├── .github/
│   ├── ISSUE_TEMPLATE/
│   ├── workflows/           # CI
│   └── pull_request_template.md
├── .editorconfig
├── .gitignore
├── .env.example
├── README.md
└── ROADMAP.md
```

Ne versionnez jamais `.env`, mots de passe, jetons, clés d’API ou données personnelles. `.env.example` contient des noms de variables et des valeurs factices seulement. Les builds reproductibles passent par `./mvnw` ou `mvnw.cmd`, `npm ci` et des versions d’images explicitement fixées.

### Logiciels à installer sur les deux postes

- Git et un IDE Java (IntelliJ IDEA ou VS Code avec extensions Java/Spring); un client Git graphique est facultatif.
- JDK 25. Le wrapper Maven du dépôt évite d’imposer une installation globale de Maven.
- Docker Desktop (Windows/macOS) ou Docker Engine + Compose (Linux), avec virtualisation activée si nécessaire.
- Node.js 24 LTS et npm si le choix React/Vite est retenu.
- Navigateur moderne et client API comme Bruno ou Postman, facultatifs mais pratiques.
- Aucun PostgreSQL local n’est nécessaire : le service PostGIS de Docker Compose sert en développement.

À la fin du ticket socle, les deux postes doivent pouvoir cloner le dépôt, lancer la stack locale avec une commande décrite dans README, exécuter les vérifications et arrêter les conteneurs sans perdre le volume de développement.

## 4. Ordre de livraison

| Phase | Résultat attendu | Tickets |
| --- | --- | --- |
| P0 — Socle | Dépôt, architecture, environnement reproductible et modèle de données migré | WSI-FOUND-001 à WSI-DATA-001 |
| P1 — Acquisition | Sources, simulateur, adaptateurs et ingestion historisée | WSI-SOURCE-001 à WSI-INGEST-001 |
| P2 — Services métier | Historique, API REST/SOAP, sécurité, appareils et notifications | WSI-HISTORY-001 à WSI-REALTIME-001 |
| P3 — Expérience et exports | Console, carte/état des sources, données live et CSV/XLS | WSI-EXPORT-001, WSI-WEB-001 |
| P4 — Qualité et livraison | Tests transverses, documentation et démonstration reproductible | WSI-QA-001, WSI-RELEASE-001 |

Les estimations sont des jours-personnes de travail concentré, pas des jours calendaires. Elles restent indicatives avant découpage en sous-tâches et peuvent être parallélisées quand le graphe le permet.

## 5. Diagramme des dépendances

Une flèche signifie « doit être terminé avant de démarrer ce ticket ».

```mermaid
flowchart LR
  subgraph P0["P0 — Socle"]
    F["WSI-FOUND-001\nDépôt, règles GitHub et CI"] --> A["WSI-ARCH-001\nSquelette et frontières modulaires"]
    F --> E["WSI-ENV-001\nDocker Compose et postes"]
    A --> D["WSI-DATA-001\nModèle et migrations PostGIS"]
    E --> D
  end
  subgraph P1["P1 — Acquisition"]
    D --> S["WSI-SOURCE-001\nCatalogue et sources"]
    S --> AD["WSI-ADAPTER-001\nOpen-Meteo et normalisation"]
    S --> SIM["WSI-SIM-001\nGénérateur simulé"]
    AD --> IN["WSI-INGEST-001\nValidation, déduplication, stockage"]
    SIM --> IN
    D --> IN
  end
  subgraph P2["P2 — Services métier"]
    IN --> H["WSI-HISTORY-001\nConsultation et historique"]
    IN --> R["WSI-REST-001\nAPI REST et Facade"]
    R --> SO["WSI-SOAP-001\nContrat SOAP"]
    D --> SEC["WSI-SEC-001\nRôles et autorisations"]
    R --> SEC
    SEC --> DEV["WSI-DEVICE-001\nAppareils et abonnements"]
    IN --> OUT["WSI-REALTIME-001\nOutbox, Observer et WebSocket"]
    DEV --> OUT
  end
  subgraph P3["P3 — Expérience et exports"]
    H --> EX["WSI-EXPORT-001\nStratégies CSV et XLS"]
    R --> WEB["WSI-WEB-001\nConsole météo"]
    SEC --> WEB
    H --> WEB
    OUT --> WEB
    EX --> WEB
    SO --> WEB
  end
  subgraph P4["P4 — Livraison"]
    WEB --> QA["WSI-QA-001\nRecette REST/SOAP et bout en bout"]
    SO --> QA
    EX --> QA
    OUT --> QA
    F --> REL["WSI-RELEASE-001\nDocumentation et démonstration"]
    QA --> REL
  end
```

## 6. Tickets GitHub prêts à créer

### WSI-FOUND-001 — Dépôt, règles GitHub et CI

## Priorité
HIGH

## Estimation
2 j

## Dépendances
- Aucune

## Objectif
En tant que binôme, nous voulons un dépôt collaboratif et contrôlé afin de travailler sans perdre les décisions, la qualité ni l’historique du projet.

## Tâches
- Créer le dépôt et inviter le binôme; choisir visibilité, branche par défaut et politique de fusion.
- Ajouter README initial, `.gitignore`, `.editorconfig`, `ROADMAP.md`, modèles d’issues et de PR.
- Protéger `main`, imposer une PR et les contrôles CI; définir labels et GitHub Project.
- Ajouter une GitHub Action initiale qui vérifie la structure et sera complétée par les tickets backend/frontend.
- Documenter la convention de branches et les messages de commit liés aux IDs de tickets.

## Critères d’acceptation
- Les deux membres peuvent cloner, créer une branche et ouvrir une PR.
- Un push direct sur `main` est bloqué et une PR demande une validation du binôme.
- Aucun secret ni fichier d’environnement réel n’est présent dans le dépôt.
- Un README indique les règles de contribution et où trouver le backlog.

## Références
Backlog : WSI-ARCH-001, WSI-ENV-001

### WSI-ARCH-001 — Squelette et frontières modulaires

## Priorité
HIGH

## Estimation
3 j

## Dépendances
- WSI-FOUND-001

## Objectif
En tant que développeur, je veux un squelette Spring Boot organisé en modules métier afin que les interfaces REST/SOAP partagent les mêmes cas d’usage sans coupler transport, domaine et stockage.

## Tâches
- Initialiser le backend Spring Boot avec Maven Wrapper, Java 25 et la configuration de build retenue.
- Définir les packages/modules `source`, `measurement`, `history`, `device`, `subscription`, `notification`, `export`, `security` et `shared`.
- Créer les couches `api`, `application`, `domain` et `infrastructure` avec règles de dépendance documentées.
- Ajouter les ADR de stack, modularité, source de données et client web proposé.
- Préparer les interfaces `WeatherSource`, `WeatherObservation`, `MeasurementRepository` et `WeatherStationFacade` sans implémenter tous les cas d’usage.

## Critères d’acceptation
- L’application démarre sans dépendance à la base et un endpoint de santé répond.
- Les contrôleurs n’accèdent pas directement aux repositories.
- Les décisions d’architecture sont résumées dans `docs/adr/`.

## Références
Conception : Architecture §2.2–2.6; UML §1, §7, §9. Backlog : WSI-DATA-001, WSI-REST-001

### WSI-ENV-001 — Environnement local et installation

## Priorité
HIGH

## Estimation
3 j

## Dépendances
- WSI-FOUND-001

## Objectif
En tant que membre du binôme, je veux lancer l’application et PostGIS localement avec une configuration reproductible afin que les deux postes donnent les mêmes résultats.

## Tâches
- Ajouter Docker Compose avec PostgreSQL + PostGIS et volume de données local.
- Définir profils `local` et `test`, healthcheck DB, ports documentés et réseau privé Compose.
- Ajouter `.env.example`, sans secret, ainsi que les commandes Windows/macOS/Linux pour démarrer et arrêter l’environnement.
- Ajouter scripts `backend` et `frontend` dans le README et préciser les installations JDK, Docker, Git et Node si React est retenu.
- Fixer les versions de base (proposition : PostgreSQL 18.x + PostGIS 3.7.x) et documenter la procédure d’actualisation.

## Critères d’acceptation
- Un membre qui clone le dépôt peut démarrer PostGIS avec les seules étapes du README.
- Le healthcheck passe et l’application se connecte via variables d’environnement.
- Le dépôt ne contient ni secrets, ni port de base exposé au réseau public.

## Références
Conception : Architecture §2.11; UML §8.1. Backlog : WSI-DATA-001, WSI-RELEASE-001

### WSI-DATA-001 — Modèle de données et migrations PostGIS

## Priorité
HIGH

## Estimation
5 j

## Dépendances
- WSI-ARCH-001
- WSI-ENV-001

## Objectif
En tant que développeur, je veux un schéma relationnel extensible et migré afin de conserver les sources, paramètres, mesures, appareils et événements de manière cohérente.

## Tâches
- Définir migrations Flyway pour `WeatherSource`, `Parameter`, l’association source/type-paramètre, `Measurement`, `User`, `Device`, `Subscription`, `IngestionState` et `OutboxEvent`.
- Conserver provenance, nature de la donnée (simulée, observation ou prévision), unité canonique, horodatage, identifiant d’observation externe et statut qualité.
- Ajouter géométrie PostGIS SRID 4326 pour position de station/source lorsqu’elle est disponible; ne pas inventer de coordonnées pour une donnée sans localisation connue.
- Ajouter contraintes, index d’historique, unicité d’idempotence, index spatial et données de référence des paramètres initiaux.
- Créer un accès Repository avec implémentation JPA et profil de test.

## Critères d’acceptation
- Une base vide se met à niveau avec les migrations et l’extension PostGIS installées.
- Les paramètres ne sont pas codés en colonnes fixes; l’ajout d’un nouveau paramètre ne demande pas de migration de table de mesures.
- La répétition d’une même observation source ne peut pas créer de doublon.
- Les migrations sont testées sur PostgreSQL/PostGIS réel en environnement de test.

## Références
Conception : Architecture §2.8, §2.12; UML §2–4. Backlog : WSI-SOURCE-001, WSI-INGEST-001

### WSI-SOURCE-001 — Catalogue des sources et paramètres

## Priorité
HIGH

## Estimation
3 j

## Dépendances
- WSI-DATA-001

## Objectif
En tant qu’opérateur, je veux connaître les sources et paramètres pris en charge afin de distinguer et configurer les données météo intégrées.

## Tâches
- Implémenter consultation et administration des sources, types de sources et paramètres.
- Enregistrer l’association des sources aux paramètres et unités acceptées.
- Créer les implémentations du pattern Factory Method pour sélectionner une source activée.
- Ajouter les valeurs de référence initiales : température, pression et humidité.
- Conserver fournisseur, attribution, coordonnées configurées et état d’activation lorsqu’ils sont disponibles.

## Critères d’acceptation
- Une source désactivée ne peut pas alimenter l’ingestion.
- Un paramètre inconnu ou incompatible est refusé avec une erreur explicite.
- Une nouvelle source peut être ajoutée derrière l’interface commune sans modifier le service métier de mesure.

## Références
Conception : Architecture §2.4, §2.6; UML §2, §9.1. Backlog : WSI-ADAPTER-001, WSI-SIM-001

### WSI-ADAPTER-001 — Adaptateur Open-Meteo

## Priorité
HIGH

## Estimation
4 j

## Dépendances
- WSI-SOURCE-001
- WSI-DATA-001

## Objectif
En tant qu’opérateur, je veux importer des données Open-Meteo normalisées afin de disposer d’une source externe pour les démonstrations.

## Tâches
- Implémenter le client HTTP avec délai maximal, erreurs explicites et configuration de localisation/variables.
- Implémenter l’Adapter qui transforme la réponse du fournisseur en `WeatherObservation` interne.
- Mapper les unités, horodatages, fuseaux et champs manquants sans confondre prévision et observation mesurée.
- Ajouter timeout, retries bornés avec backoff exponentiel et journalisation sans secret.
- Documenter la fréquence de requête, l’attribution, les conditions d’utilisation et le comportement sans réseau.

## Critères d’acceptation
- Une réponse valide est convertie en unités canoniques et conserve fournisseur, date et nature de donnée.
- Une réponse indisponible n’est pas enregistrée comme mesure fraîche; le dernier état de succès/échec est observable.
- Les tests couvrent réponse correcte, champ manquant, timeout, erreur HTTP et unités.

## Références
Conception : UML §1–3, §6, §11–12. [Open-Meteo documentation](https://open-meteo.com/en/docs). Backlog : WSI-INGEST-001

### WSI-SIM-001 — Générateur de données simulées

## Priorité
MEDIUM

## Estimation
3 j

## Dépendances
- WSI-SOURCE-001

## Objectif
En tant qu’étudiant, je veux générer des mesures météo de démonstration lorsque l’API externe est indisponible afin de présenter le cycle complet d’ingestion.

## Tâches
- Créer un générateur aléatoire configurable qui implémente la même abstraction de source que l’adaptateur externe.
- Paramétrer cadence, plage plausible, unité et emplacement de démonstration.
- Marquer chaque enregistrement `SIMULATED` et permettre un arrêt/démarrage sans redéploiement.
- Éviter de présenter des données synthétiques comme des observations réelles.

## Critères d’acceptation
- Le générateur soumet les objets normalisés au même pipeline d’ingestion.
- Une mesure générée est clairement identifiée comme simulée dans l’API et le stockage.
- La cadence et l’activation sont configurables et désactivées par défaut hors profil de démonstration.

## Références
Conception : UML §1, §3, §7, §8.1. Backlog : WSI-INGEST-001

### WSI-INGEST-001 — Validation, déduplication et stockage des mesures

## Priorité
HIGH

## Estimation
5 j

## Dépendances
- WSI-DATA-001
- WSI-ADAPTER-001
- WSI-SIM-001

## Objectif
En tant que système, je veux valider et historiser toute donnée d’une source connue afin de fournir des mesures fiables et traçables.

## Tâches
- Implémenter le cas d’usage d’ingestion partagé par les sources, REST et SOAP.
- Valider source, paramètre, unité, horodatage, coordonnées optionnelles et plausibilité configurable.
- Normaliser les unités, préserver la provenance et la qualité, puis enregistrer dans une transaction.
- Appliquer l’idempotence par source et identifiant d’observation.
- Écrire l’événement d’outbox dans la même transaction que la mesure.

## Critères d’acceptation
- Les valeurs invalides, unités non supportées et dates incohérentes sont refusées avec motifs lisibles.
- Une répétition d’observation retourne un résultat idempotent et laisse un seul enregistrement.
- Une mesure n’est jamais annoncée aux abonnés avant commit de la transaction.
- L’historique existant n’est pas remplacé par la nouvelle mesure.

## Références
Conception : Architecture §2.7–2.10; UML §3–5, §9.4–9.5. Backlog : WSI-HISTORY-001, WSI-REALTIME-001

### WSI-HISTORY-001 — Consultation des mesures et historique

## Priorité
HIGH

## Estimation
4 j

## Dépendances
- WSI-INGEST-001

## Objectif
En tant qu’abonné, je veux consulter les dernières mesures et filtrer l’historique afin d’analyser les conditions météo par source, paramètre et période.

## Tâches
- Implémenter les critères de recherche par source, paramètre, nature, période et qualité.
- Ajouter pagination, tri stable et limites de requête.
- Exposer la dernière mesure par paramètre et le statut de fraîcheur de la source.
- Préparer les requêtes spatiales utiles à la carte si les coordonnées existent.

## Critères d’acceptation
- Les résultats indiquent valeur, unité, date UTC, provenance, nature de donnée et qualité.
- Les bornes temporelles, pagination et filtres sont validés et indexés.
- Une absence de donnée et une source périmée sont distinguables d’une valeur nulle.

## Références
Conception : Architecture §2.8–2.9. Backlog : WSI-REST-001, WSI-EXPORT-001, WSI-WEB-001

### WSI-REST-001 — API REST/JSON et Facade applicative

## Priorité
HIGH

## Estimation
5 j

## Dépendances
- WSI-ARCH-001
- WSI-INGEST-001
- WSI-HISTORY-001

## Objectif
En tant que développeur tiers, je veux interroger la station et soumettre une observation par REST afin d’intégrer mes applications via un contrat standard.

## Tâches
- Implémenter les routes versionnées de lecture des sources, paramètres et mesures, l’ingestion et l’état courant.
- Placer la logique d’application dans `WeatherStationFacade`/cas d’usage partagé, pas dans les contrôleurs.
- Documenter OpenAPI, erreurs, pagination, dates, unités et règles d’idempotence.
- Ajouter validation d’entrée et gestion cohérente des erreurs HTTP.

## Critères d’acceptation
- Le contrat OpenAPI correspond aux réponses réelles et est consultable localement.
- Les cas valide, invalide, absent et non autorisé ont des réponses documentées.
- Un appel REST utilise le même domaine et les mêmes règles que l’ingestion interne.

## Références
Conception : Architecture §2.5, §2.9; UML §7, §9.6. Backlog : WSI-SEC-001, WSI-SOAP-001

### WSI-SOAP-001 — Service SOAP/XML

## Priorité
HIGH

## Estimation
4 j

## Dépendances
- WSI-REST-001

## Objectif
En tant qu’application tierce compatible SOAP, je veux accéder aux mêmes cas d’usage via SOAP/XML afin de satisfaire l’interopérabilité requise.

## Tâches
- Définir WSDL/XSD et opérations minimales de consultation, enregistrement si requis, et export si exposé.
- Implémenter l’adaptateur SOAP en déléguant à la Facade et aux cas d’usage partagés.
- Mapper validation et autorisation vers des SOAP Fault stables et documentés.
- Ajouter tests de contrat WSDL/XSD et tests d’intégration SOAP.

## Critères d’acceptation
- Le WSDL est accessible et les requêtes valides retournent une réponse conforme.
- Les mêmes règles métier, sécurité et idempotence s’appliquent à REST et SOAP.
- Les tests couvrent succès, erreurs, autorisation et absence de doublon.

## Références
Conception : Architecture §2.5, §2.9; UML §1, §7, §9.6, §10. Backlog : WSI-SEC-001, WSI-QA-001

### WSI-SEC-001 — Authentification et rôles

## Priorité
HIGH

## Estimation
5 j

## Dépendances
- WSI-DATA-001
- WSI-REST-001

## Objectif
En tant qu’administrateur, je veux contrôler l’accès par rôle afin que les opérations d’administration, d’intégration et de consultation respectent le moindre privilège.

## Tâches
- Définir authentification pour les utilisateurs et identifiants dédiés aux API clients/appareils.
- Implémenter ADMIN, OPERATOR, SUBSCRIBER et API_CLIENT et une matrice de permissions documentée.
- Protéger les routes REST, opérations SOAP et connexions WebSocket côté serveur.
- Stocker les secrets hors du dépôt; protéger les mots de passe et réduire les informations sensibles des logs.
- Ajouter limites de débit et taille de requête aux interfaces accessibles.

## Critères d’acceptation
- Les routes renvoient 401 sans identité valide et 403 pour un rôle insuffisant.
- L’API_CLIENT ne peut appeler que les opérations explicitement accordées.
- Les contrôles s’appliquent aussi aux endpoints SOAP et WebSocket, pas seulement à l’interface web.

## Références
Conception : UML §1, §6; Architecture §2.10. Backlog : WSI-DEVICE-001, WSI-REALTIME-001, WSI-WEB-001

### WSI-DEVICE-001 — Enregistrement des appareils et abonnements

## Priorité
MEDIUM

## Estimation
4 j

## Dépendances
- WSI-SEC-001
- WSI-DATA-001

## Objectif
En tant qu’utilisateur, je veux enregistrer un appareil et gérer son abonnement global afin qu’il puisse recevoir les mises à jour météo.

## Tâches
- Implémenter l’enregistrement, l’activation, la révocation et le statut des appareils.
- Implémenter l’abonnement global à tous les paramètres pris en charge conformément au périmètre confirmé.
- Appliquer permissions distinctes pour navigateur abonné, écran/kiosque et client tiers.
- Prévoir une activation sécurisée de kiosque sans droits d’administration.

## Critères d’acceptation
- Un appareil révoqué ne reçoit plus d’événements.
- Un même appareil ne crée pas des abonnements globaux en double.
- L’appareil voit ses propres informations et ne peut administrer celles d’un autre utilisateur.

## Références
Conception : Architecture §2.6, §2.8; UML §1, §6–8. Backlog : WSI-REALTIME-001, WSI-WEB-001

### WSI-REALTIME-001 — Outbox, Observer et notifications WebSocket

## Priorité
HIGH

## Estimation
5 j

## Dépendances
- WSI-INGEST-001
- WSI-DEVICE-001

## Objectif
En tant qu’appareil abonné, je veux recevoir une notification après chaque nouvelle mesure validée afin d’actualiser l’affichage sans rechargement manuel.

## Tâches
- Publier les événements d’outbox après commit et traiter les événements en attente de façon reprenable.
- Implémenter Observer/dispatcher et acheminer `MeasurementCreated` vers les appareils actifs.
- Fournir le canal WebSocket et vérifier les permissions lors de la connexion.
- Gérer reconnexion, reprise via dernier identifiant connu et récupération de mesures manquées par API.
- Rendre les échecs de livraison observables et bornés.

## Critères d’acceptation
- Une mesure persistée entraîne un événement live; aucune notification de mesure non persistée n’est émise.
- Une reconnexion peut récupérer les mises à jour manquées sans créer de nouvelle mesure.
- Les tests vérifient abonnements, appareils révoqués, reconnexion et doublons d’événement.

## Références
Conception : Architecture §2.7, §2.10; UML §3, §7–9.4. Backlog : WSI-WEB-001, WSI-QA-001

### WSI-EXPORT-001 — Exports CSV et XLS

## Priorité
MEDIUM

## Estimation
4 j

## Dépendances
- WSI-HISTORY-001
- WSI-SEC-001

## Objectif
En tant qu’utilisateur autorisé, je veux exporter les résultats filtrés en CSV ou XLS afin de les exploiter dans des outils d’analyse.

## Tâches
- Implémenter `ExportStrategy` et stratégies CSV et XLS sélectionnées selon le format.
- Réutiliser les mêmes filtres de période, source, paramètre et provenance que l’historique.
- Générer les bons types de contenu, noms de fichiers et en-têtes avec unités et dates UTC.
- Limiter la taille ou proposer pagination/limite explicite aux exports volumineux.

## Critères d’acceptation
- Un même filtre produit des colonnes cohérentes et le format choisi est effectivement respecté.
- Les exports respectent les rôles et ne divulguent pas de données internes/secrets.
- Les cas format inconnu, résultat vide et volume maximal sont documentés.

## Références
Conception : Architecture §2.6, §2.9, §2.12; UML §9.3, §10. Backlog : WSI-WEB-001, WSI-QA-001

### WSI-WEB-001 — Console météo et affichage temps réel

## Priorité
HIGH

## Estimation
8 j

## Dépendances
- WSI-REST-001
- WSI-SEC-001
- WSI-HISTORY-001
- WSI-REALTIME-001
- WSI-EXPORT-001

## Objectif
En tant que météorologue ou abonné, je veux voir l’état des sources, la météo actuelle et l’historique afin de suivre les données et lancer les exports.

## Tâches
- Créer l’application navigateur React/TypeScript/Vite si cette option est validée.
- Afficher dernières mesures, date, unité, provenance/nature, fraîcheur et erreurs de source.
- Afficher sur carte les sources disposant de coordonnées et leur état; prévoir une vue liste sans géolocalisation.
- Connecter le flux WebSocket avec reconnexion et resynchronisation par REST.
- Ajouter recherche temporelle et choix CSV/XLS; différencier les vues OPERATOR/ADMIN de SUBSCRIBER.
- Documenter le rôle du client web; SOAP reste une interface d’intégration, distincte de l’API utilisée par le navigateur.

## Critères d’acceptation
- Les nouvelles mesures s’affichent automatiquement et la vue retrouve l’état courant après reconnexion.
- Les données simulées et prévisions externes sont visuellement identifiées.
- Les actions non autorisées ne sont pas proposées et restent interdites par le backend.
- La console fonctionne sur écran ordinateur et format kiosque/tablette courant.

## Références
Conception : Projet initial, Architecture §2.3, §2.5, §2.12; UML §7–8. Backlog : WSI-QA-001, WSI-RELEASE-001

### WSI-QA-001 — Recette automatisée REST/SOAP et bout en bout

## Priorité
HIGH

## Estimation
5 j

## Dépendances
- WSI-SOAP-001
- WSI-REALTIME-001
- WSI-EXPORT-001
- WSI-WEB-001

## Objectif
En tant que binôme, nous voulons vérifier les contrats et parcours essentiels afin de livrer une démonstration qui reste correcte après les changements.

## Tâches
- Couvrir unitaires métier, migrations/repositories PostGIS et tests d’intégration.
- Couvrir mêmes cas de succès/erreur, auth, rôles et idempotence dans REST et SOAP.
- Vérifier livraison WebSocket, reprise d’événements, génération d’export CSV/XLS et contrat OpenAPI/WSDL.
- Ajouter un parcours de démonstration automatisable : source -> ingestion -> historique -> notification -> export.
- Publier les résultats de tests dans GitHub Actions et documenter les cas de recette manuels.

## Critères d’acceptation
- CI échoue sur régression métier, migration invalide ou contrat modifié sans mise à jour.
- Les parcours critiques passent sur PostGIS, pas seulement sur une base mémoire différente.
- Un scénario de recette REST et un scénario SOAP sont reproductibles avec les étapes documentées.

## Références
Conception : UML §10–11. Backlog : WSI-RELEASE-001

### WSI-RELEASE-001 — Documentation, déploiement et démonstration

## Priorité
HIGH

## Estimation
4 j

## Dépendances
- WSI-FOUND-001
- WSI-ENV-001
- WSI-QA-001

## Objectif
En tant qu’enseignant ou évaluateur, je veux cloner et lancer le système en suivant une procédure unique afin d’évaluer une démonstration cohérente avec la conception.

## Tâches
- Finaliser README : prérequis, démarrage, arrêt, reset de données de démo, profils et dépannage.
- Documenter diagrammes composants/déploiement actualisés, choix de patterns, API, variables d’environnement et limites connues.
- Préparer un profil de démonstration alimenté en données simulées et un mode externe Open-Meteo.
- Ajouter Dockerfile du backend/client si nécessaire et configuration de déploiement de démonstration sans secrets versionnés.
- Définir tag de version de démonstration et procédure de sauvegarde/restauration de la base.

## Critères d’acceptation
- Une personne tierce peut suivre le README sur un poste propre et atteindre l’écran de démonstration.
- Les versions/données de simulation sont distinguées des données externes et les sources sont attribuées.
- Les diagrammes et contrats livrés correspondent à l’implémentation.

## Références
Conception : Architecture §2.11–2.13; UML §7–12. Backlog : WSI-QA-001

## 7. Règles de travail du binôme

- Ne démarrez un ticket que lorsque ses dépendances sont terminées et que les critères sont compris.
- Gardez les PR petites, associez-les à un ticket (`Closes #...`) et demandez la revue de l’autre membre.
- Faites évoluer le modèle et les contrats avant de coder simultanément des clients dépendants.
- Chaque PR backend doit inclure les tests adaptés et une migration Flyway si le schéma change.
- À chaque décision qui modifie les documents de conception, mettez à jour l’ADR et le diagramme concernés.
- Priorité de démonstration : acquisition simulée -> mesure historisée -> REST/SOAP -> notification WebSocket -> console -> export.
- Gardez mobile natif, push, webhooks, MQTT, microservices et déploiement cloud comme extensions tant qu’ils ne sont pas explicitement requis.

## 8. Points à confirmer avant le premier sprint

1. **Client web :** validez React/TypeScript/Vite ou remplacez-le par la technologie souhaitée. Cette décision modifie l’environnement et WSI-WEB-001.
2. **Portée du tableau de bord :** confirmez qu’une console navigateur responsive remplit le besoin initial de console, mobile navigateur et écran/kiosque; les applications mobiles natives ne sont pas détaillées dans la roadmap MVP.
3. **Hébergement de démonstration :** confirmez si une URL publique est attendue ou si Docker Compose en local suffit pour la soutenance.
4. **Durée disponible :** les estimations sont des jours-personnes; fixez la date de soutenance pour convertir les phases en calendrier et réduire le périmètre si nécessaire.

