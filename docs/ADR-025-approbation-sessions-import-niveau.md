# ADR-025 — Approbation des sessions et niveau unique des questions

Décisions explicites du propriétaire du 10 novembre 2026. Manager programme, Admin approuve, Manager démarre. Approbation indépendante de l’état temporel SCHEDULED pour préserver annulations, tirage et statistiques. Toutes les sessions encore programmées nécessitent une approbation, y compris celles existant à la migration. Les historiques en cours ou terminés ne sont pas modifiés. Approbation et démarrage verrouillent la session et sont audités.

Le niveau est obligatoire dans les requêtes de prévisualisation et de confirmation Excel. Il est incorporé dans l’empreinte du lot. Les anciens fichiers comportant level sont acceptés, leur niveau est ignoré au profit du formulaire. Le nouveau modèle exclut level. La création simple réutilise le niveau initial sans deuxième sélecteur. Une révision conserve le niveau de la version consultée.

Les résultats détaillés restent exclusivement accessibles à Admin et Manager. La présentation ajoute les quatre options dans l’ordre individuel, un résumé de durée et une recherche locale. Aucun corrigé n’est accessible au candidat.
