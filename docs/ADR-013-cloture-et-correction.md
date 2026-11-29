# ADR 013 — Clôture et correction des tentatives

Le candidat peut confirmer une soumission avant l’échéance. La tâche serveur examine les sessions échues toutes les cinq secondes par défaut, traite les tentatives en cours puis marque les inscrits sans tentative absents. Chaque session se clôture dans sa propre transaction. Une relance ne recalcule pas une session terminée. La sauvegarde, la soumission, l’expiration et l’annulation partagent le verrou de session. L’échéance bloque les nouvelles écritures même si la tâche n’a pas encore traité la session.

La correction compte un point par choix canonique correct. Les réponses vides ou incorrectes valent zéro. Le calcul compare le nombre correct multiplié par cent au seuil multiplié par le nombre de questions. La décision est donc indépendante d’un éventuel arrondi d’affichage. Les compteurs et la décision sont conservés côté serveur. Le candidat reçoit un accusé de clôture sans détail de correction.

La clôture désactive le compte candidat et invalide la session de passage. Une annulation ultérieure d’une session encore ouverte annule aussi les tentatives déjà corrigées et conserve leurs traces techniques. Une tentative annulée ne compte pas comme passage. La réactivation reste une action du Manager avec nouveau mot de passe. Le compte n’est pas réactivé automatiquement lors d’une annulation.

La consultation limitée du score et du statut relève de P5. Le cas d’un certificat déjà délivré reste soumis à l’ADR 004. L’écran candidat et la confirmation interactive restent à livrer.
