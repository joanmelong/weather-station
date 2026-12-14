# Frontières modulaires du backend

Le backend est un monolithe modulaire livré comme une seule application Spring Boot. Les modules métier possèdent les quatre packages `api`, `application`, `domain` et `infrastructure` : `source`, `measurement`, `history`, `device`, `subscription`, `notification`, `export`, `security` et `shared`.

## Règles de dépendance

- `api` dépend uniquement des contrats applicatifs et des DTO de transport nécessaires. Un contrôleur ne dépend jamais d’un repository, d’une entité de persistance ou d’un adaptateur.
- `application` orchestre les cas d’usage et dépend du domaine de son module ainsi que des ports qu’il déclare.
- `domain` reste indépendant de Spring, du transport, de la base et des autres modules métier; il ne dépend que du JDK et des contrats métier stables de `shared`.
- `infrastructure` contient les adaptateurs techniques et implémente les ports applicatifs. Les dépendances pointent vers les interfaces internes, jamais l’inverse.
- Un module métier n’accède pas aux packages `infrastructure` d’un autre module. Une collaboration entre modules passe par un contrat applicatif public, un événement ou un type métier partagé explicitement.
- `shared` ne contient que des types réellement transversaux et sans logique propre à un module. Il ne dépend d’aucun autre module métier.
- `application.facade.WeatherStationFacade` est le point d’entrée applicatif commun aux transports REST et SOAP. Les adaptateurs de transport ne dupliquent pas les règles métier.

## Organisation du code

```text
backend/src/main/java/edu/weatherstation/
├── application/              # orchestration transversale et façade
├── source/{api,application,domain,infrastructure}/
├── measurement/{api,application,domain,infrastructure}/
├── history/{api,application,domain,infrastructure}/
├── device/{api,application,domain,infrastructure}/
├── subscription/{api,application,domain,infrastructure}/
├── notification/{api,application,domain,infrastructure}/
├── export/{api,application,domain,infrastructure}/
├── security/{api,application,domain,infrastructure}/
└── shared/{api,application,domain,infrastructure}/
```

Les packages sont un découpage de code, pas des microservices. La vérification automatique des dépendances entre modules pourra être ajoutée avec le ticket de recette lorsque les modules auront des implémentations à contraindre.
