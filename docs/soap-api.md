# Contrat SOAP Weather Station

Le WSDL est servi à `http://localhost:8080/soap/weatherStation.wsdl`. Les requêtes SOAP sont envoyées à `http://localhost:8080/soap`. Le schéma XSD est dans `backend/src/main/resources/soap/weather-station.xsd` et intégré au WSDL généré.

Les opérations SOAP 1.1 et SOAP 1.2 disponibles sont :

- `GetMeasurements` : filtres `source`, `parameter`, période UTC (`from`, `to`) et pagination (`page`, `size`). Les mesures sont stables et triées par horodatage décroissant puis identifiant.
- `RecordObservation` : soumet une observation au même cas d’usage d’ingestion que REST; la clé `(sourceId, sourceObservationId)` assure l’idempotence.

Les dates doivent être des valeurs XML Schema `dateTime` en UTC. Les réponses comprennent la valeur, l’unité canonique, la provenance, la nature et la qualité des données.

Les fautes sont stables : `CLIENT / INVALID_REQUEST` pour une entrée invalide, `CLIENT / NOT_FOUND` pour une mesure ou source absente, `CLIENT / FORBIDDEN` pour un rôle insuffisant, et `SERVER / INTERNAL_ERROR` pour les erreurs inattendues. La consultation est permise aux quatre rôles; l’enregistrement est réservé à `ADMIN`, `OPERATOR` et `API_CLIENT`.
