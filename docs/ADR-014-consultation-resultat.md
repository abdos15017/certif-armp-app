# ADR 014 — Consultation limitée après clôture

P5.1 conserve la génération candidate courante pour la seule consultation. La clôture désactive le compte et positionne sa version de session sur l’identifiant de la tentative finalisée. Le filtre d’authentification ordinaire continue de refuser tout compte désactivé. La route de résultat exige le cookie de la connexion d’origine, la génération conservée et l’identifiant de cette seule tentative. La réactivation ou la réinitialisation change la version de session et retire l’accès. L’annulation rend immédiatement le résultat inaccessible.

La fenêtre est fixée à quinze minutes à partir de la clôture serveur, sous réserve que la session Servlet d’origine existe encore. Elle ne se prolonge pas à chaque lecture et ne permet pas de se reconnecter avec le compte désactivé. Si la session avait expiré ou si le candidat s’était déjà déconnecté avant la clôture automatique, aucun accès de consultation n’est accordé. Les tentatives clôturées avant ce lot ne reçoivent pas de droit rétroactif.

La réponse contient le pourcentage arrondi à deux décimales pour l’affichage et la décision déjà calculée sans arrondi. Le téléchargement du certificat et l’écran de consultation restent à livrer.
