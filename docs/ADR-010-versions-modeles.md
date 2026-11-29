# ADR 010 — Versions et activation des modèles

Le Manager crée un modèle et soumet son brouillon. L’Admin peut approuver ou rejeter la version soumise, puis activer une version approuvée. Les valeurs par défaut sont 80 questions, 60 minutes et un seuil de 75 %. Le seuil est stocké en décimal à deux chiffres après la virgule. Une liste de catégories vide signifie toutes les catégories actives. Une liste explicite est enregistrée avec la version.

La modification vise l’identifiant de la version courante. Un verrou sur le modèle sérialise les transitions et les révisions. Une demande fondée sur une version obsolète est refusée. La révision remplace les paramètres, crée un brouillon et retire immédiatement l’état actif de la version précédente dans la même transaction.

P3.2 utilise la version active au moment de la programmation. La révision annule les sessions programmées et en cours dans la même transaction. Les tentatives seront introduites en P4, qui devra appliquer C-03 dans ce même mécanisme avant d’exposer le démarrage.
