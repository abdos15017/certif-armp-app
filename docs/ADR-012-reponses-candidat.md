# ADR 012 — Lecture et sauvegarde des réponses

La lecture de sa tentative active renvoie les énoncés dans la langue verrouillée et l’ordre persisté. Les codes A à D affichés correspondent aux positions des choix dans cette tentative. La sauvegarde les traduit côté serveur vers les codes canoniques de la version de question. La requête de lecture sélectionne uniquement les textes de la langue choisie et les réponses du candidat. Elle ne sélectionne aucun corrigé.

Chaque réponse commence à la révision zéro. La requête d’écriture fournit la dernière révision connue. Le serveur l’incrémente et renvoie son horodatage. Rejouer la même modification immédiatement après sa confirmation restitue l’accusé précédent. Une modification obsolète reçoit HTTP 409. La valeur nulle efface le choix tout en conservant la révision et la trace de sauvegarde.

La lecture et l’écriture vérifient le propriétaire, la génération de connexion, l’état et l’échéance sous verrou. L’annulation conserve les réponses. La session reste la source du délai à la reconnexion. La soumission, la correction, le traitement automatique de l’échéance et l’écran de passage restent à livrer.
