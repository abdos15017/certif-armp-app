# ADR 005 — Stockage des comptes

Le premier lot P1 ajoute la migration V2 sans initialiser de comptes. Le NNI est stocké dans `users.nni` en `VARCHAR(10)` et sert d’identifiant de connexion via la colonne virtuelle `users.username`. La contrainte unique de cette colonne couvre les NNI, y compris ceux avec des zéros initiaux. Le format de dix chiffres ASCII est réservé aux candidats. Une éventuelle table de profil candidat référencera l’UUID du compte sans recopier le NNI. Le téléphone facultatif est stocké sous forme de chaîne.

Un index unique sur une colonne générée garantit au plus un Admin, même lorsque deux créations concurrentes sont tentées. Le hash est stocké dans une colonne distincte. L’amorçage de l’unique Admin, le hachage côté serveur, les transactions de verrouillage et les autorisations seront livrés dans les lots P1 suivants.

La migration est interne. Le contrat métier OpenAPI reste la cible des lots suivants et le contrat opérationnel P0 décrit toujours les routes exposées.
