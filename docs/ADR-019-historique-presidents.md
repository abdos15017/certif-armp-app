# ADR-019 — Historique des présidents et signatures

Demande confirmée le 22 novembre 2026 : conserver les anciens présidents et leurs signatures lors des remplacements. Les versions privées existent déjà dans certificate_signatories (V20), avec un pointeur courant et une référence figée par certificat. Le nom du signataire reste indépendant du compte de connexion Admin, conformément à ADR-024 ; aucun second compte Admin créé.

Plan : exposer une liste paginée réservée Admin et une consultation privée de chaque signature ; ajouter un historique dans le menu Président et signature ; vérifier conservation, concurrence et droits, puis actualiser l’aperçu local. Les dates affichées sont les dates d’enregistrement, pas des dates de nomination déduites. Aucune suppression ni restauration d’une ancienne version. Pas de migration nécessaire : réutilisation de toutes les versions déjà présentes. Les signatures restent en MySQL et hors Git. Aucun changement des certificats archivés.

