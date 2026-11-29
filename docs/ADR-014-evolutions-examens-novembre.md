# Évolutions des examens — 14 novembre 2026

Décision : demande et précisions explicites du propriétaire, A-92 à A-99.

Plan local : (1) modèles/codes/import, (2) résultats et exports, (3) sessions et tirages individuels, (4) alertes et références, (5) tests backend/frontend et recette locale.

Implémentation : tirages indépendants figés à la programmation pour chaque inscrit ; union dans session_questions pour préserver les clés étrangères et historiques. Un tirage indépendant peut fortuitement coïncider avec celui d’un autre candidat. Les sessions existantes conservent leurs tirages et chronomètres. Les nouvelles sessions ouvertes nécessitent approbation Admin et ouverture Manager, puis chaque candidat démarre sa durée personnelle. La clôture manuelle normale est autorisée quand aucun examen n’est en cours ; l’annulation pour incident reste distincte.

Les alertes sont des notifications internes persistantes réservées à Admin (aucun email externe demandé). Au plafond annuel de certificats, le résultat reste acquis et une alerte Admin signale l’impossibilité d’émettre ; aucun numéro hors plage n’est créé. Les certificats existants ne sont pas renumérotés.

Aucun déploiement OVHcloud ; validation locale avant publication.
