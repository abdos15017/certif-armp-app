# ADR 011 — Lancement, présence et tentatives

Le candidat inscrit déclare sa présence avec la langue FR ou AR avant le lancement. L’API accepte un signal de présence émis par la connexion candidate courante dans les 30 dernières secondes. Ce délai technique permet au futur écran d’attente d’entretenir la présence sans établir une connexion permanente. Une reconnexion remplace la génération précédente. Une déconnexion explicite l’efface.

Le lancement par le Manager fixe une seule heure de début et une seule échéance serveur. Il ouvre les tentatives des candidats présents dans la même transaction. Un candidat sans tentative peut entrer après admission par le Manager, avec seulement le temps restant. Le retardataire choisit sa langue avant l’ouverture de sa tentative individuelle. La langue devient immuable à l’ouverture et les permutations persistent.

Si un décalage crée un conflit avec une tentative en cours, l’inscription incompatible est marquée à reprogrammer. La session déjà ouverte se poursuit. L’annulation pour incident collectif exige un motif. L’annulation d’une session et de ses tentatives conserve les inscriptions et permutations. Une tentative annulée ne compte pas comme passage.

P4.1 expose les métadonnées de la tentative. La restitution des questions, la sauvegarde des réponses, la clôture à échéance, le marquage automatique des absences et les écrans restent à livrer. L’échéance est déjà vérifiée à l’admission et à l’entrée. Les tests restent locaux.
