# ADR-020 — Libellés du détail PDF des résultats

Demande du 22 novembre 2026 : dans l’export PDF individuel réservé Admin, afficher [Réponse choisie] et [Bonne réponse] en gras, et [Bonne réponse] en vert. Le texte des options reste inchangé. Les attributs typographiques sont appliqués aux libellés ajoutés uniquement ; retours à la ligne et pagination conservés.

Plan : adapter le rendu TextLayout existant ; générer un export fictif, inspecter son rendu et exécuter les tests d’export ; actualiser l’aperçu local. Aucun changement métier, de droits, API ou schéma de données.
