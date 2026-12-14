# ADR-0002 — Monolithe modulaire et couches

- Statut : accepté
- Date : 2026-12-14

## Contexte

REST et SOAP doivent partager les mêmes cas d’usage. Une séparation claire est nécessaire sans ajouter la complexité opérationnelle de microservices.

## Décision

Le backend est une application Spring Boot unique découpée en modules métier et couches `api`, `application`, `domain` et `infrastructure`. La façade applicative `WeatherStationFacade` est le contrat commun aux transports. Les règles détaillées figurent dans [module-boundaries.md](../architecture/module-boundaries.md).

## Conséquences

- Les contrôleurs ne réalisent ni accès direct aux repositories ni logique métier.
- Les ports de persistance sont déclarés côté application; leurs implémentations appartiennent à l’infrastructure.
- Les modules peuvent être extraits plus tard si un besoin réel le justifie, mais ils sont compilés et déployés ensemble aujourd’hui.
