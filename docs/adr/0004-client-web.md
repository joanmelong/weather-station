# ADR-0004 — Client web proposé

- Statut : proposé, validation du binôme requise avant WSI-WEB-001
- Date : 2026-12-14

## Contexte

Les documents de conception demandent une console navigateur mais ne fixent pas la technologie cliente.

## Décision proposée

Utiliser React 19.3, TypeScript et Vite 8.x pour la console web. La proposition sera confirmée ou remplacée entre les membres du binôme avant le ticket WSI-WEB-001. Les clients web consomment l’API REST; SOAP reste une interface d’intégration tierce.

## Conséquences

- Aucun outil ou dépendance frontend n’est introduit dans ce ticket backend.
- La décision reste modifiable avant la création de la console.
