# ADR 016 — Vérification et décisions sur les certificats de test

La recherche par numéro est limitée au Manager et à l’Admin lorsque le profil de test est activé. Elle renvoie cinq champs, dont un statut toujours préfixé TEST. L’indicateur d’authenticité est positif seulement pour un document de test émis et disponible. Le titulaire est figé à l’émission. Les PDF émis avant V13 sans cette donnée restent téléchargeables sous leurs conditions d’origine mais sont exclus de cette recherche pour éviter de reconstruire le nom depuis le compte courant.

Le Manager dépose une demande motivée de révocation ou de rétablissement. L’Admin approuve ou rejette avec un motif. Une seule demande par certificat peut être en attente. Le verrou de session sérialise la décision avec l’annulation. Les auteurs, dates et motifs sont conservés dans la demande après décision. Le candidat ne peut télécharger un PDF révoqué.

Une tentative ou session annulée renvoie TEST_CANCELLED et un indicateur négatif. Elle ne peut être rétablie par ce circuit de test. Cette règle protège les parcours locaux et ne tranche pas l’effet d’une annulation sur un certificat officiel déjà téléchargé. Ce point reste soumis à l’ADR 004. Le QR intranet, la réédition, le journal d’audit global et le certificat officiel signé restent à livrer.
