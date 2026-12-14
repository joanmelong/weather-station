# Exports de mesures

L’API fournit les exports via `GET /api/v1/measurements/export?format=csv` ou `format=xls`. Elle accepte les mêmes critères que l’historique : `source`, `parameter`, `dataKind`, `quality`, `from`, `to`, `sortBy`, `direction` et les quatre limites WGS84 `minLatitude`, `minLongitude`, `maxLatitude`, `maxLongitude`.

Chaque fichier contient un en-tête stable et les colonnes identifiant, source, paramètre, valeur, unité, date UTC, nature, qualité, fournisseur et coordonnées. CSV est encodé en UTF-8 avec BOM et échappe les guillemets, virgules et retours de ligne; les textes provenant d’un fournisseur sont protégés contre l’interprétation comme formule par les tableurs. XLS est un classeur BIFF `.xls` lisible par Excel et LibreOffice; sa ligne d’en-tête est mise en forme et gelée.

La taille est bornée : `limit` vaut 1–5 000 lignes, 1 000 par défaut. Si les filtres correspondent à plus de lignes, l’API retourne `413 PAYLOAD_TOO_LARGE`; réduisez la période, filtrez par source/paramètre ou définissez un `limit` plus élevé dans la borne autorisée. Un format autre que `csv` ou `xls` retourne `400 INVALID_REQUEST`. Un résultat vide génère quand même un fichier valide contenant l’en-tête seulement.

Ces routes héritent des mêmes rôles de lecture et du même contrôle d’accès que l’historique des mesures. Elles ne renvoient ni identifiants de comptes ni données d’authentification.
