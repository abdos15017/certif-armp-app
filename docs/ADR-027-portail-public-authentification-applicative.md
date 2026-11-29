# ADR-027 — Page de connexion publique

Le 29 novembre 2026, le propriétaire demande explicitement de supprimer la fenêtre d'identification préalable à l'accès au site OVH. A-113 remplace sur ce point la restriction d'entrée d'ADR-026 et des spécifications historiques.

Retirer uniquement `basic_auth` du bloc Caddy `armp.est-qcm.site`. Conserver HTTPS, cookies Secure, sessions applicatives, CSRF et RBAC backend. La page de connexion devient accessible sans identification ; les fonctionnalités privées exigent toujours un compte et le rôle autorisé. Aucun changement des comptes, mots de passe applicatifs, images ou bases. Le compte testeur de passerelle devient inutile.

Sauvegarder et valider Caddy avant rechargement sans redémarrage. Contrôler la page publique sans challenge Basic, les API privées refusées sans session, la connexion/déconnexion Admin et la santé EST QCM. Conserver les autres décisions de recette OVH.
