# ADR 009 — Prévisualisation et import XLSX

L’Expert peut télécharger un modèle vide, prévisualiser, confirmer et télécharger son rapport. La confirmation crée des questions en brouillon et suit ainsi la règle de séparation entre la création par l’Expert et l’approbation par le Manager. Le Manager examine les questions via le circuit d’approbation.

La prévisualisation mémorise l’identifiant du lot, son propriétaire et le SHA-256 des octets. Le classeur est renvoyé à la confirmation. Le serveur vérifie l’empreinte et revalide les lignes avec l’état courant de la banque. Les confirmations sont sérialisées et chaque lot s’exécute en transaction. Rejouer un lot confirmé rend le rapport mémorisé. Un conflit concurrent avec une création manuelle peut entraîner un rollback complet et un nouvel essai.

Le classeur peut contenir jusqu’à 1 000 lignes de données et occuper 2 Mio. Le ZIP est borné à 100 entrées et 16 Mio décompressés. Les cellules de données sont du texte et les formules sont rejetées. Les doublons sont ignorés par code ou par paire exacte des énoncés FR/AR, après retrait des espaces extérieurs dans le fichier. Le rapport indique les numéros de ligne et les motifs sans recopier les contenus. Le fichier source n’est pas conservé par l’application après la requête.

Le parseur utilise Apache POI 6.0.0 sur Java 21. [Version et prérequis](https://poi.apache.org/changes.html)

Motifs du rapport

- `FORMULA`, `EXTRA_COLUMN`, `TEXT_REQUIRED` signalent respectivement une formule, une colonne hors modèle et une cellule non textuelle.
- `MISSING_FIELD`, `FIELD_TOO_LONG`, `INVALID_LEVEL` et `INVALID_CORRECT_OPTION` signalent un champ obligatoire vide, une longueur excessive, un niveau inconnu ou un code de bonne réponse hors de A à D.
- `CATEGORY_NOT_ACTIVE` signale une catégorie absente ou archivée. `DUPLICATE` indique une ligne ignorée.
