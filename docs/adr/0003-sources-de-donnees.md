# ADR-0003 — Sources de données météo

- Statut : accepté
- Date : 2026-12-14

## Contexte

Le projet doit être utilisable en travaux pratiques même sans capteur physique, et intégrer une source météo externe.

## Décision

Le périmètre initial utilise un générateur simulé et Open-Meteo. Aucune sonde physique n’est incluse. Les deux sources sont adaptées au contrat commun `WeatherSource` et produisent des observations normalisées `WeatherObservation`. La provenance et la nature des données doivent rester visibles dans les modèles et interfaces futurs.

## Conséquences

- Le domaine ne dépend pas du format JSON d’un fournisseur.
- Les adaptateurs Open-Meteo et simulé seront implémentés par les tickets acquisition dédiés.
- Les fréquences, l’attribution et les conditions d’utilisation du fournisseur doivent être vérifiées avant l’intégration réelle.
