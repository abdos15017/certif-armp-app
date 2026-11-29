# Registre des arbitrages approuvés — ARMP

**Référence de contrôle :** 89 arbitrages A-01 à A-89, confirmés dans les échanges du 8 novembre 2026, et clarifications C-01 à C-03. Ce registre prime sur les propositions non validées du cahier de novembre 2020 et sur la version de travail du 8 novembre 2026.

> Pour toute ambiguïté, préserver l'arbitrage approuvé ; ne pas introduire une règle métier nouvelle par supposition. Les hypothèses strictement techniques restent identifiées comme telles.

| Réf. | Domaine | Décision opposable |
|---|---|---|
| A-01 | Evaluation | Seuil de réussite par défaut 75 %, modifiable par modèle ; admis si score >= seuil, sans arrondir avant comparaison. |
| A-02 | Evaluation | 80 questions et 60 minutes par défaut, configurables pour chaque modèle. |
| A-03 | Habilitations | Seul le Manager crée les modèles d’examen ; l’Administrateur les valide et les active. |
| A-04 | Comptes | Compte candidat désactivé après chaque examen ; accès de consultation du résultat et téléchargement immédiat protégé par A-82. |
| A-05 | Bilinguisme | Import de questions et de leurs 4 options en français avec traduction strictement équivalente en arabe. Tous les candidats d’une même session ont les mêmes questions quelle que soit leur langue. |
| A-06 | Certificats | Intégration automatique de la signature numérisée dans le PDF du certificat. |
| A-07 | Banque de questions | Import de la banque bilingue par Excel. |
| A-08 | Comptes | Manager autorisé à réactiver le compte déjà utilisé pour une nouvelle tentative. |
| A-09 | Résultats | Le candidat voit uniquement son score et le statut admis/ajourné ; pas de corrigé détaillé. |
| A-10 | Archivage | Conservation permanente des résultats et des historiques, sans suppression définitive. |
| A-11 | Niveaux | Trois niveaux indépendants : Débutant, Intermédiaire, Avancé. |
| A-12 | Inscription | NNI saisi sans étape supplémentaire de contrôle de la pièce d’identité. |
| A-13 | Réseau | Examens exclusivement accessibles sur le réseau local ARMP en production. |
| A-14 | Sessions | Le Manager programme chaque session avec date, heure et liste de candidats. |
| A-15 | Continuité | Chaque réponse est sauvegardée côté serveur ; après reconnexion, reprise possible tant que le délai n’a pas expiré ; chronomètre non suspendu. |
| A-16 | Admissibilité | Admissibilité décidée hors application ; le Manager saisit seulement les candidats autorisés. |
| A-17 | Documents | Identifiants et convocations imprimables seulement, sans envoi d’email. |
| A-18 | Identité | Téléphone facultatif ; s’il est renseigné, exactement 8 chiffres avec préfixe 2, 3, 4 ou 7. Regex ^[2347][0-9]{7}$. |
| A-19 | Certificats | QR code vérifiable exclusivement sur le réseau local ARMP. |
| A-20 | Questions | Versionnement obligatoire des questions ; anciennes versions immuables conservées pour les examens passés. |
| A-21 | Equité | Mêmes questions par session ; ordre des questions ET des 4 choix aléatoire et propre à chaque candidat ; permutations persistantes. |
| A-22 | Tirage | Un nouveau tirage commun est effectué pour chaque session, y compris si le modèle est identique. |
| A-23 | Démarrage | Tous les candidats de la session démarrent simultanément sur action explicite du Manager. |
| A-24 | Absences | Candidat absent marqué ABSENT ; aucune tentative consommée ; reprogrammation autorisée. |
| A-25 | Notation | Chaque bonne réponse vaut 1 ; réponse incorrecte ou vide vaut 0 ; aucune pénalité. |
| A-26 | Tirage | Répartition des questions par catégorie proportionnelle aux questions éligibles disponibles dans la banque. |
| A-27 | Tirage | Si un quota de catégorie ne peut être atteint, redistribution automatique aux autres catégories sans duplication. |
| A-28 | Fin d’examen | Le candidat peut terminer avant la fin après confirmation ; correction automatique, même s’il reste des questions vides. |
| A-29 | Retards | Le Manager autorise ou refuse individuellement l’entrée d’un retardataire. |
| A-30 | Incidents | Incident collectif : annulation de la session et programmation d’une nouvelle session. |
| A-31 | Certificats | Certificats sans date d’expiration ; révocation toujours possible selon le workflow approuvé. |
| A-32 | Certificats | QR code affiche seulement authenticité, nom, niveau, date et statut ; exclure NNI, note, bonnes réponses. |
| A-33 | Certificats | Le Manager propose une révocation ; l’Administrateur l’approuve et l’exécute, avec justification et traçabilité. |
| A-34 | Tirage | Si le nombre global de questions éligibles est insuffisant, bloquer la programmation ou le démarrage ; ne pas réduire le total ni dupliquer. |
| A-35 | Identité | NNI candidat unique ; si NNI existant, réutiliser son compte. |
| A-36 | Import | Prévisualisation Excel puis import des seules lignes valides ; rapport des lignes rejetées. |
| A-37 | Modèles | Manager peut modifier un modèle actif, avec nouvelle validation obligatoire par l’Administrateur. |
| A-38 | Certificats | Numéro de certificat unique généré automatiquement avec année et séquence (ex. ARMP-2026-000001). |
| A-39 | Résultats | Seuls Manager et Administrateur voient le détail individuel des réponses ; Expert exclu. |
| A-40 | Retards | Candidat tardivement admis n’a que le temps restant de la session. |
| A-41 | Incidents | Session annulée : aucune tentative consommée ; réponses et traces conservées avec statut ANNULÉ ; nouvelle session et nouveau tirage. |
| A-42 | Comptes | Le Manager peut réactiver le compte après réussite ou échec. |
| A-43 | Retards | Le Manager peut autoriser un inscrit non connecté au lancement à rejoindre la session comme retardataire. |
| A-44 | Modèles | Toute modification d’un modèle actif entraîne sa désactivation immédiate jusqu’à revalidation. |
| A-45 | Sessions | Le Manager peut lancer une session avant ou après l’heure prévue, avec traçabilité. |
| A-46 | Authentification | L’identifiant de connexion candidat est son NNI à exactement 10 chiffres. |
| A-47 | Authentification | Mot de passe du candidat défini par le Manager. |
| A-48 | Authentification | Réinitialisation du mot de passe candidat par le Manager uniquement. |
| A-49 | Inscriptions | Plusieurs inscriptions futures autorisées seulement si leurs plages horaires ne se chevauchent pas. |
| A-50 | Absences | Inscrit qui ne démarre jamais : statut ABSENT automatique ; pas de tentative consommée. |
| A-51 | Modèles | Modification d’un modèle actif annule automatiquement les sessions programmées ; elles doivent être reprogrammées après revalidation. |
| A-52 | Certificats | Succès : génération automatique immédiate du certificat PDF signé avec signature numérisée. |
| A-53 | Certificats | Seul le Manager peut rééditer le certificat. |
| A-54 | Certificats | Le Manager corrige les informations du titulaire et régénère le certificat avec traçabilité. |
| A-55 | Certificats | Certificat révoqué : rétablissement par Administrateur après demande et justification du Manager. |
| A-56 | Certificats | Chaque nouvelle réussite produit un nouveau certificat ; certificats précédents restent valables sauf révocation/remplacement de version. |
| A-57 | Certificats | QR code ET recherche manuelle par numéro sur l’intranet ARMP. |
| A-58 | Habilitations | Seul le Manager gère les comptes Experts. |
| A-59 | Questions | Questions créées ou modifiées par Expert soumises à approbation du Manager avant utilisation. |
| A-60 | Habilitations | Un seul compte Administrateur autorisé. |
| A-61 | Authentification | Après 5 échecs d’authentification, verrouillage du compte ; déblocage manuel habilité. |
| A-62 | Authentification | Nouvelle connexion candidat ferme et invalide la précédente ; l’examen et les réponses persistent. |
| A-63 | Audit | Journal d’audit détaillé et permanent, accessible uniquement à l’Administrateur. |
| A-64 | Authentification | Manager déverrouille Candidats et Experts ; Administrateur déverrouille Managers. |
| A-65 | Authentification | Récupération exceptionnelle de l’unique compte Administrateur par prestataire informatique autorisé selon procédure documentée. |
| A-66 | Certificats | Correction du certificat conserve son numéro ; nouvelle version PDF, ancienne version archivée. |
| A-67 | Sauvegardes | Sauvegarde automatique quotidienne sur le serveur Ubuntu. |
| A-68 | Sauvegardes | Sauvegardes conservées exclusivement sur le même serveur Ubuntu ARMP en production. |
| A-69 | Sauvegardes | Rotation automatique : conserver uniquement les sept dernières sauvegardes quotidiennes ; les données métier ne sont pas supprimées. |
| A-70 | UX | Reproduire les écrans historiques ARMP au plus près ; améliorer l’ergonomie sans changer radicalement la charte. |
| A-71 | UX | Interface responsive ordinateurs, tablettes et smartphones sur réseau autorisé. |
| A-72 | Bilinguisme | Langue de passage choisie avant le lancement puis verrouillée pendant l’examen. |
| A-73 | UX | Navigation libre suivante/précédente/accès numéro/retour sur questions ignorées. |
| A-74 | UX | Afficher chronomètre, progression, compteurs répondues/non répondues et palette de navigation. |
| A-75 | Reporting | Tableaux de bord avec graphiques, filtres, statistiques et export Excel/PDF. |
| A-76 | Réseau | Production sur LAN ARMP en HTTP non chiffré, décision explicite malgré le risque ; OVHcloud préproduction HTTPS. |
| A-77 | Déploiement | Orchestration Docker Compose pour Nginx/Angular, Spring Boot et MySQL. |
| A-78 | Sauvegardes | Sauvegarder MySQL, certificats PDF, signatures, autres documents et configuration nécessaire à la restauration. |
| A-79 | Sauvegardes | Sauvegardes non chiffrées, accessibles uniquement aux administrateurs systèmes du serveur. |
| A-80 | Maintenance | Mises à jour hors sessions en cours, sauf intervention de sécurité urgente. |
| A-81 | Sauvegardes | Test de restauration uniquement en cas d’incident ou de migration. |
| A-82 | Résultats | Résultat et téléchargement immédiat du certificat disponibles dans une session de consultation limitée après fin d’examen malgré désactivation du compte. |
| A-83 | Tirage | Sélection commune de questions effectuée et figée dès la programmation de la session. |
| A-84 | Modèles | Modification d’un modèle actif annule immédiatement aussi les sessions EN COURS ; tentatives concernées annulées, non consommées. |
| A-85 | Fin d’examen | À l’expiration du temps, soumission et correction automatiques côté serveur. |
| A-86 | Inscriptions | Si démarrage décalé provoque chevauchement : laisser démarrer la première session et faire reprogrammer par le Manager l’inscription incompatible. |
| A-87 | Authentification | À chaque réactivation candidat, le Manager doit définir un nouveau mot de passe. |
| A-88 | Certificats | Version antérieure d’un certificat corrigé marquée REMPLACÉE ; seule la dernière version fait foi. |
| A-89 | Incidents | Le Manager peut annuler une session pour incident collectif avec motif obligatoire, sans supprimer réponses ni traces. |

## Clarifications de déploiement et de données

- **C-01 — Préproduction :** instance OVHcloud accessible via Internet **HTTPS**, avec accès restreint aux testeurs habilités.
- **C-02 — Données de préproduction (révision finale) :** **seule la banque de questions/réponses bilingue est réelle** ; tous les comptes et individus (Administrateur, Managers, Experts, Candidats, identité, NNI, téléphones), sessions, scores et certificats sont **fictifs** ; les PDF de test portent « TEST - NON VALABLE ». La décision initiale « toutes données réelles » est **annulée et remplacée**.
- **C-03 — Annulation sur modification d’un modèle :** toutes les tentatives affectées par l’annulation d'une session en cours sont **ANNULÉES**, archivées et **non consommées**, à reprogrammer sur un nouveau tirage.

## Contraintes métier transversales confirmées

- **NNI :** exactement 10 chiffres (`^[0-9]{10}$`) et unicité candidat. Stocker en `VARCHAR(10)` ; ne jamais le transformer en entier.
- **Téléphone :** champ facultatif ; renseigné = huit chiffres, commençant par `2`, `3`, `4` ou `7` (`^[2347][0-9]{7}$`).
- **Langue :** textes français et arabes des questions et quatre choix obligatoires, strictement équivalents ; codes d’options immuables A/B/C/D ; affichage selon langue verrouillée pour le passage.
- **Production :** serveur local ARMP sous Ubuntu, application et API accessibles seulement via LAN.

## Hiérarchie en cas de désaccord documentaire

1. Arbitrages A-01…A-89 et clarifications C-01…C-03, y compris révisions explicites ;
2. Exigences fonctionnelles et techniques de la version définitive du cahier ;
3. Guide d’utilisateur ARMP (mai 2020), présentation (novembre 2020), modèle visuel de certificat ;
4. Hypothèses d’implémentation clairement étiquetées et testées.

## Complément confirmé le 10 novembre 2026

- A-90 — Le Manager programme une session, seul Admin l’approuve avant son démarrage par le Manager. Le tirage reste figé à la programmation.
- A-91 — Le niveau des questions est choisi une seule fois dans le formulaire initial. Il s’applique à tout import Excel, dont la colonne level est supprimée (ignorée dans les anciens classeurs).

## Révisions confirmées le 14 novembre 2026

Ces décisions remplacent les dispositions antérieures contradictoires (notamment A-01, A-03, A-05, A-21 à A-23, A-38, A-40, A-83).
- A-92 : seuil par défaut 50 %, code de modèle unique généré et immuable ; sélection globale des catégories.
- A-93 : Admin approuve les modèles ; Manager active les modèles approuvés.
- A-94 : tirage indépendant par candidat selon le modèle, conservé pour les reprises. Les anciennes sessions restent inchangées.
- A-95 : session ouverte sans fin par défaut, démarrages individuels avec durée du modèle ; maintien du mode commun. Approbation Admin avant ouverture par Manager. Confirmation explicite du propriétaire le 14 novembre.
- A-96 : références ARMP-année-séquence, 0001 à 10000 par année, sans renuméroter l’existant. Marquage TEST — NON VALABLE maintenu sur les documents locaux/préproduction.
- A-97 : alerte réservée à Admin lors de réactivation d’un candidat pour une nouvelle tentative.
- A-98 : codes de catégories/questions générés automatiquement par défaut ; doublons d’énoncés d’import admis entre niveaux différents seulement.
- A-99 : liste des résultats : nom, prénom, date/lieu de naissance, NNI, genre, score, décision ; export Excel français ; export PDF individuel accessible à Admin.

## Révisions confirmées le 15 novembre 2026
- A-100 : activation d’un modèle par Manager crée sa session ouverte ; lancement réservé à Admin ; Manager peut ajouter des candidats actifs aux sessions programmées ou en cours.
- A-101 : réactivation après examen sur demande Manager et approbation Admin dans les alertes ; nouveau mot de passe obligatoire.
- A-102 : coupure réseau annule uniquement la tentative du candidat concerné (confirmation explicite), non consommée ; les autres candidats continuent. Remplace la reprise automatique A-15 pour cet incident.
- A-103 : certificat bilingue selon référence fournie, sigle mauritanien en filigrane, informations existantes conservées.

- A-104 (15 novembre 2026) : certificat sans QR visible, UTC, version ni mention TEST NON VALABLE, selon demande explicite ; identité complète (NNI, naissance) et Mr. devant président/titulaire. Remplace le marquage visuel antérieur de ce certificat uniquement.
- A-105 : déclenchement réservé au Manager après approbation Admin, remplace le lancement Admin A-100 ; création automatique à l’activation du modèle conservée.

- A-106 (21 novembre 2026) : nom institutionnel confirmé « Autorité de Régulation de la Commande Publique » / « سلطة تنظيم الطلبية العمومية ». Certificat : reprendre le texte arabe complet du modèle source avec ce remplacement, mise en page et polices au plus proche, pointillés sous les données variables.

- A-107 (22 novembre 2026) : conserver l’historique des présidents et de leurs signatures lors des remplacements ; consultation privée dans le menu Admin Président et signature, certificats antérieurs inchangés.

- A-108 (26 novembre 2026) : certificat avec référence immédiatement après CERTIFICAT, même ligne et même taille ; Helvetica/Arial pour le français et l’anglais, Traditional Arabic Regular/Bold pour l’arabe. Remplace la référence centrée.

- A-109 (26 novembre 2026) : référence noire avec pointillés immédiatement après CERTIFICAT ; en-têtes français sur une ligne en Montserrat Regular et SemiBold, nom institutionnel actuel conservé.

- A-110 (26 novembre 2026) : libellés français fixes en Montserrat Regular, polices des données variables conservées ; CERTIFICAT N° commun, numéro seul noir non gras centré sur la même ligne avec pointillés ; niveau masqué sur le certificat.

- A-111 (26 novembre 2026) : exception à A-110, le nom de l’Autorité reste en Montserrat SemiBold.

- A-112 (29 novembre 2026) : remise à zéro exceptionnelle de la base locale de préparation confirmée par le propriétaire, y compris résultats, certificats, signatures et audit ; conserver uniquement l’Admin actuel avec ses identifiants. Sauvegarde privée conservée. Exception ponctuelle aux règles d’archivage, protections append-only inchangées pour l’exploitation future.
- A-113 (29 novembre 2026) : accès public à la page de connexion sur armp.est-qcm.site, sans identification HTTP préalable ni compte testeur de passerelle. La connexion applicative et les habilitations Admin, Manager, Expert et Candidat restent obligatoires pour les fonctions privées, comme en local. Remplace la restriction d'accès au portail OVH et le double contrôle d'entrée d'ADR-026.