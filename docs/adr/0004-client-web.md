# ADR-0004 — Client web

- Statut : accepté
- Date : 2026-12-14

## Contexte

Les documents de conception demandent une console navigateur mais ne fixent pas la technologie cliente.

## Décision

Utiliser React 19.3, TypeScript et Vite 8.x pour la console web. La demande d’implémentation de WSI-WEB-001 valide cette proposition. Les clients web consomment l’API REST; SOAP reste une interface d’intégration tierce.

## Conséquences

- Les dépendances cliente sont confinées à `frontend/`; le backend demeure un monolithe modulaire.
- Le serveur Vite relaie l’API REST et le WebSocket vers le backend en développement local.
