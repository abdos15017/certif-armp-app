# ADR 022 — Exports Excel et PDF des résultats

L’export réutilise les filtres, le tri, la pagination et les autorisations de la liste des résultats. Il livre une page de cent tentatives au maximum, avec la date UTC, le rôle et les filtres. Les lignes contiennent les UUID de tentative, session et candidat, le niveau, l’état, le score et la décision. Les noms, NNI, énoncés et corrigés sont exclus. Une annulation laisse le score et la décision vides.

Le fichier XLSX contient des chaînes et des scores numériques. Aucune formule n’est produite. Le PDF répète ses en-têtes sur chaque page. Les fichiers sont générés à la demande et restent hors du dépôt et du stockage applicatif. Les formats sont produits dans le backend par Apache POI et PDFBox. Les compétences de fichier servent à la vérification des exemplaires fictifs, sans introduire de dépendance au runtime Codex dans l’application.

Les graphiques, les exports d’autres jeux d’indicateurs et les écrans restent à livrer. Le parcours de recette reste local.
