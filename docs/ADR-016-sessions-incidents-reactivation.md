# ADR-016 — Sessions, incidents individuels et réactivation (15 novembre 2026)

Décisions explicites du propriétaire : session ouverte créée à chaque activation d’une version de modèle, titre « Session » suivi du titre du modèle ; Manager inscrit les candidats actifs dans les sessions programmées/en cours ; seul Admin déclenche la session. Les sessions historiques et le mode commun restent disponibles.

Après un examen finalisé, Manager propose la réactivation avec nouveau mot de passe ; seul Admin approuve depuis les notifications. Le compte reste désactivé avant décision. Le mot de passe en attente est haché, jamais retourné. Les décisions sont auditées et verrouillées.

Clarification confirmée : une coupure réseau annule uniquement la tentative concernée, sans consommer de tentative ni produire de résultat/certificat. Le navigateur bloque immédiatement à la détection ; il transmet l’incident dès qu’il peut joindre le serveur. Un signal de présence léger toutes les 5 secondes remplace le rechargement complet ; après 30 secondes sans signal, le serveur annule automatiquement. Ce délai technique permet de détecter une coupure même lorsque le navigateur ne peut plus communiquer. Les nouvelles tentatives sont surveillées dès leur création ; les anciennes tentatives déjà en cours ne sont surveillées qu’après leur premier signal.

Certificat : reprendre la composition FR à gauche / AR à droite de la référence fournie, ses intitulés institutionnels et le sigle fourni en filigrane. Conserver les informations du certificat actuel, référence/version, titulaire, niveau, date, signataire et QR ; ne pas recopier l’identité ou la signature du document exemple. Archives inchangées ; TEST NON VALABLE conservé en local.

Plan : 1) migration et API/RBAC ; 2) formulaires/notifications et affichage stable candidat ; 3) certificat bilingue ; 4) tests métier, rendu PDF et validation locale. Aucun déploiement OVH.
