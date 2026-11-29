# ADR 003 — Tirage, à appliquer en P3 et P4

En transaction, vérifier le modèle actif puis sélectionner parmi les versions approuvées éligibles. Calculer les quotas proportionnels par plus forts restes, avec départage stable par code catégorie. Redistribuer les places disponibles si un quota dépasse le stock et refuser si le stock total ne couvre pas le modèle. Échantillonner sans remise et persister les identifiants de versions dès la programmation. Tester les quotas, les égalités, les stocks insuffisants et les accès concurrents.

En P4, générer et stocker les permutations individuelles à l’ouverture de la tentative et verrouiller sa langue FR ou AR. Le délai dépend de l’horloge serveur. Les DTO candidat excluent tout corrigé.

T08 vérifie une nouvelle opération de tirage. Deux tirages peuvent produire le même ensemble, notamment lorsque le stock éligible est égal au nombre demandé.

P3.2 calcule les plus forts restes à partir d’un seul instantané des questions éligibles. Quand le total demandé est inférieur ou égal au stock, le quota théorique d’une catégorie est au plus son stock entier. Le plancher plus une unité éventuelle ne dépasse donc jamais ce stock. Le départage par code et le tirage sans remise évitent respectivement l’ambiguïté des quotas et les doublons.

La programmation et la révision prennent le même verrou de modèle. La programmation verrouille aussi les comptes candidats dans un ordre stable pour vérifier le chevauchement des plages planifiées, bornes de fin exclues. Le contrôle de conflit lié à un démarrage décalé relève de P4. La révision annule les sessions SCHEDULED et RUNNING en conservant inscriptions et tirages. P4 devra rattacher les tentatives au même mécanisme transactionnel et appliquer C-03 avant d’exposer le démarrage.
