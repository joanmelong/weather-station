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

Pour lancer le backend seul avec un JDK 25 installé : `./mvnw -pl backend spring-boot:run` (Windows : `mvnw.cmd -pl backend spring-boot:run`). Le contrôle de santé sans base est disponible sur `http://localhost:8080/actuator/health`.

## Contribution

1. Choisir un ticket prêt dans le GitHub Project et vérifier que ses dépendances sont terminées.
2. Créer une branche courte depuis `main` : `feat/WSI-...`, `fix/WSI-...` ou `docs/WSI-...`.
3. Lier la PR au ticket avec `Closes #<numéro>` et décrire le résultat ainsi que les vérifications effectuées.
4. Demander une revue au binôme; fusionner uniquement quand les contrôles CI sont verts et les critères d’acceptation satisfaits.
5. Utiliser des messages de commit lisibles, idéalement `feat(WSI-...): ...`, `fix(WSI-...): ...` ou `docs(WSI-...): ...`.

Ne poussez jamais directement sur `main`. Ne commitez pas de secrets, de fichier `.env`, de clés, ni de données personnelles. Toute modification de schéma doit inclure une migration versionnée et toute décision qui change la conception doit mettre à jour la documentation correspondante.

## Prérequis et démarrage

Installez Git, un JDK 25 avec `JAVA_HOME` configuré, et Docker Desktop (Windows/macOS) ou Docker Engine avec Docker Compose v2 (Linux). Maven n’a pas besoin d’être installé séparément : le dépôt fournit `mvnw`/`mvnw.cmd`. Installez Node.js 24 LTS et npm seulement si la proposition React/TypeScript est validée; le client web sera initialisé par `WSI-WEB-001`.

Créez le fichier local `.env` depuis le modèle. Dans PowerShell :

```powershell
Copy-Item .env.example .env
```

Dans macOS ou Linux :

```sh
cp .env.example .env
```

Sur Windows, macOS et Linux, démarrez ensuite PostGIS :

```sh
docker compose --profile local up -d db
docker compose --profile local ps
```

Le conteneur `db` doit afficher l’état `healthy`. Il utilise PostgreSQL 18.7 + PostGIS 3.7.0 et publie le port `5432` uniquement sur `127.0.0.1`. Les données locales survivent à l’arrêt grâce au volume Docker. L’image PostgreSQL 18 stocke les données sous `/var/lib/postgresql`; le volume Compose est monté à cet emplacement.

Pour lancer le backend depuis **PowerShell**, chargez les variables de `.env`, puis démarrez Spring :

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([^#=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1].Trim(), $Matches[2], 'Process')
    }
}
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$($env:POSTGRES_PORT)/$($env:POSTGRES_DB)"
$env:SPRING_DATASOURCE_USERNAME = $env:POSTGRES_USER
$env:SPRING_DATASOURCE_PASSWORD = $env:POSTGRES_PASSWORD
.\mvnw.cmd -pl backend spring-boot:run
```

Pour **macOS/Linux**, ouvrez un shell à la racine du dépôt et exécutez :

```sh
set -a
. ./.env
set +a
export SPRING_PROFILES_ACTIVE=local
export SPRING_DATASOURCE_URL="jdbc:postgresql://${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB}"
export SPRING_DATASOURCE_USERNAME="$POSTGRES_USER"
export SPRING_DATASOURCE_PASSWORD="$POSTGRES_PASSWORD"
./mvnw -pl backend spring-boot:run
```

L’API et sa santé sont accessibles sur `http://localhost:${SERVER_PORT:-8080}` et `/actuator/health`.

### Profil de test

Le profil Compose `test` démarre une base distincte sur le port local `5433`; ses fichiers résident uniquement dans la mémoire du conteneur et disparaissent à son arrêt. Le profil Spring `test` pointe par défaut vers `weather_station_test` :

```sh
docker compose --profile test up -d db-test
```

Définissez `SPRING_PROFILES_ACTIVE=test`, `SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5433/weather_station_test`, ainsi que le nom d’utilisateur et le mot de passe de test depuis `.env`, avant de lancer les vérifications Java. Le health check de la base est visible avec `docker compose --profile test ps`.

Sur macOS/Linux, chargez `.env` comme dans les étapes `local`, puis remplacez le profil et l’URL par `SPRING_PROFILES_ACTIVE=test` et `SPRING_DATASOURCE_URL="jdbc:postgresql://${POSTGRES_HOST}:${POSTGRES_TEST_PORT}/${POSTGRES_TEST_DB}"`; utilisez `POSTGRES_TEST_USER` et `POSTGRES_TEST_PASSWORD` comme identifiants. Dans PowerShell, après avoir chargé `.env` avec le bloc précédent, définissez `$env:SPRING_PROFILES_ACTIVE = 'test'`, `$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$($env:POSTGRES_TEST_PORT)/$($env:POSTGRES_TEST_DB)"`, `$env:SPRING_DATASOURCE_USERNAME = $env:POSTGRES_TEST_USER` et `$env:SPRING_DATASOURCE_PASSWORD = $env:POSTGRES_TEST_PASSWORD`, puis lancez le wrapper Maven correspondant à votre système.

### Arrêt

```sh
docker compose --profile local stop       # arrête, conserve conteneur et données
docker compose --profile local down       # retire les conteneurs, conserve le volume
docker compose --profile test down        # retire la base de test éphémère
```

N’utilisez pas `down -v` si vous voulez conserver les données de développement. Le port hôte de la base est configurable par `POSTGRES_PORT` dans `.env`; il reste lié à `127.0.0.1`.

### Backend et frontend

- Backend : `./mvnw -pl backend spring-boot:run` (Windows : `mvnw.cmd -pl backend spring-boot:run`). Le profil `local` se connecte à PostGIS; sans profil actif, le backend démarre sans base.
- Frontend : le client n’est pas encore initialisé. React/TypeScript/Vite reste une proposition à valider avant `WSI-WEB-001`; les commandes `npm ci` et `npm run dev` seront ajoutées avec son premier `package.json`.

### Mise à jour des versions Docker

L’image de base est fixée par son tag PostgreSQL/PostGIS et son digest dans `compose.yaml`. Pour la mettre à jour, vérifiez les tags et digests publiés par le projet [PostGIS Docker](https://github.com/postgis/docker-postgis), modifiez ensemble tag et digest, puis validez `docker compose --profile local config` dans une PR. Le tag `18-3.7` désigne l’image PostgreSQL 18 avec PostGIS 3.7; l’image publiée actuellement contient PostgreSQL 18.7 et PostGIS 3.7.0. Un changement majeur de PostgreSQL doit passer par sauvegarde/restauration vers un nouveau volume.

## Licence

Projet académique. Ajouter une licence explicite seulement après accord des auteurs et de l’établissement.
