# ADR-024 — Parcours candidat et signataire des certificats

Demande du propriétaire du 9 novembre 2026. Plan de réalisation et contraintes.

## Diagnostic

La connexion candidat redirige actuellement vers mon-compte. Aucun écran de passage ni liste des sessions personnelles n’existe. Les endpoints ready, enter, my-attempt, attempts/me/current, sauvegarde des réponses et soumission existent. Le résultat et le certificat disposent d’un accès de consultation restreint après désactivation. Le générateur existant produit uniquement des certificats TEST — NON VALABLE. Aucun justificatif d’échec ni paramétrage de signataire n’est actuellement fourni.

## Règles conservées

Le Manager lance le chronomètre commun au serveur (A-23, A-40). Démarrer permet au candidat d’entrer dans une session autorisée et ne remet jamais le chronomètre à zéro. La langue choisie est verrouillée au démarrage. Les réponses et permutations sont persistées. Aucun corrigé n’est transmis au candidat. Le résultat admis/ajourné provient du serveur et du seuil du modèle, pas du pourcentage illustratif de la capture.

Un seul compte Admin demeure autorisé. Le nom du président et sa signature doivent être configurables sans création d’un second compte Admin. Les versions de signataire doivent être conservées et les documents déjà émis ne doivent pas être réécrits automatiquement lors d’un changement de président. La signature est un fichier privé hors Git, sauvegardé avec les documents. Les données individuelles et la signature du certificat d’exemple ne doivent pas être copiées dans les données de démonstration.

## Lots de réalisation

1. Ajouter une API personnelle de sessions, protégée par identité candidat. Implémenter tutoriel en deux pages, choix de langue, présence, attente du lancement et admission tardive. Rediriger la connexion candidat vers cet espace et conserver Mon compte séparé.
2. Implémenter passage responsive FR/AR, palette numérotée et légende, marquage pour plus tard, navigation libre, sauvegarde confirmée des réponses, reprise et synchronisation serveur du temps. Traiter erreurs réseau, session annulée, expiration et connexion remplacée.
3. Implémenter résultat après soumission confirmée ou expiration, téléchargement du certificat de réussite et justificatif PDF d’échec, avec les contrôles de consultation limitée existants.
4. Examiner visuellement le PDF de référence. Réaliser le gabarit et le paramétrage Admin du président/signature, stockage privé versionné, audit et inclusion du signataire lors de l’émission. Maintenir le marquage de test dans l’environnement local et OVHcloud.
5. Mettre à jour OpenAPI et migrations nécessaires. Tester les autorisations, sauvegardes concurrentes, reprise, expiration, résultat après désactivation, documents, changement de signataire et rendu des écrans en local avant OVHcloud.

## État

Écrans candidat, API personnelle des sessions, justificatif PDF et paramétrage versionné du signataire implémentés. PDF de référence inspecté visuellement. Validation locale consignée dans docs/12-execution-p0.md.

## Réalisation en cours

Le signataire est conservé en BLOB PNG privé dans MySQL plutôt que dans un fichier séparé, afin de garantir une transaction commune entre version et pointeur courant. Les sauvegardes MySQL couvrent ces images. Aucun endpoint public ne livre la signature. Le nom du signataire est indépendant du compte de connexion Admin et son remplacement conserve un seul Admin. La signature numérisée est une image, pas une signature cryptographique qualifiée.

Les appels de présence sont renouvelés toutes les cinq secondes pendant l’attente. Le temps affiché est dérivé de serverNow et expiresAt, recalé toutes les cinq secondes et avancé avec une horloge monotone. Les transitions restent validées par le serveur. Le résultat dispose d’une route sans garde exigeant un compte actif, pour préserver A-82.

Les marques pour plus tard sont une aide locale à la navigation. Les réponses sont persistées côté serveur. Le changement de signataire utilise expectedId contre les modifications concurrentes et conserve la version d’origine lors des corrections de certificat.
