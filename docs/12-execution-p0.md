# Plan d’exécution et jalons

| Phase | Livraison | Contrôle de sortie |
|---|---|---|
| P0 | Socle, contrat de santé, Flyway, Compose et CI | Build strict, démarrage MySQL/API/Nginx, migration rejouée, smoke HTTP |
| P1 | Comptes et RBAC | Admin unique, NNI unique, cinq échecs, invalidation session, mot de passe renouvelé |
| P2 | Banque FR/AR et import | Quatre options, import partiel et rejouable, révisions et approbation |
| P3 | Modèles et tirage | Stock insuffisant, quotas, snapshot commun, annulations transactionnelles |
| P4 | Passage | Permutations persistantes, délai commun, langue verrouillée, reprise et absence |
| P5 | Résultats et certificats | Seuil exact, PDF de test, QR, versions, révocation/rétablissement et décision ADR 004 |
| P6 | Reporting et audit | Exports filtrés par rôle, audit append-only réservé à l’Admin |
| P7 | Recette et production | PV OVHcloud HTTPS, isolement LAN Ubuntu, sauvegarde quotidienne et restauration de migration |

Le backend est un monolithe à modules métier sous `mr.armp.certification`, avec HTTP, application, domaine et infrastructure séparés selon les besoins. Angular organise les écrans dans `src/app/features`. Introduire les modules au fil des phases. Chaque phase met à jour OpenAPI et exécute ses tests avant de passer à la suivante.

Flyway V1 valide l’amorçage du schéma sans données. V2 et suivantes introduisent les tables du domaine à chaque phase. Une migration appliquée reste immuable.

Sur OVHcloud, HTTPS et accès testeurs restreint, seule la banque externe est réelle, et les certificats portent « TEST — NON VALABLE ». Sur Ubuntu ARMP, HTTP limité au LAN sans exposition Internet. Le LAN HTTP permet l’interception des identifiants et cookies. Les sauvegardes locales non chiffrées exposent à la lecture par accès disque et à la perte commune du serveur et de ses copies.

Les arbitrages priment sur les références historiques. Le seuil par défaut est de 75 % et se compare au score avant arrondi. L’Expert rédige et révise, le Manager approuve les questions et crée les modèles, et l’Admin approuve et active les modèles. La mention de correction par le Manager dans la matrice du cahier ne lui attribue pas la révision des questions. L’ADR 004 soumet à décision l’effet d’une annulation sur un certificat déjà téléchargé.

## Vérifications exécutées

- Angular 21.2.26 et CLI 21.2.29 sous Node 22.22.3. Analyse TypeScript, un test de navigation et compilation de production réussis.
- Spring Boot sous Java 21 avec `mvn verify`. Un test Testcontainers réussi sur MySQL 8.4.13, avec route de santé `UP`, V1 appliquée et zéro migration au rejeu. Flyway émet l’avertissement documenté dans l’ADR 001.
- Docker Compose sur un volume neuf. MySQL sain, accueil Angular HTTP 200 et `/api/v1/health` à `UP` via Nginx sur le port local 18080. Le volume de test a été supprimé après vérification.
- Audit npm du verrou final. Zéro alerte hors dépendances de développement, 16 alertes modérées en incluant celles-ci.

Le workflow GitHub Actions est fourni pour répéter les contrôles. L’exécution ci-dessus a eu lieu localement avec Docker.

## Jalons de recette locale avant OVHcloud

Vérifier chaque lot en local avec des données fictives, d’abord par ses tests automatisés puis, dès qu’une fonctionnalité est exposée, par un scénario reproductible sur Compose. Consigner les résultats et corriger les écarts avant de poursuivre. Le passage à OVHcloud suit la validation de la recette locale cumulée.

P1 est découpée en trois lots. P1.1 installe les contraintes de stockage des comptes. P1.2 couvre l’amorçage Admin, l’authentification, le verrouillage et la session candidat unique. P1.3 expose la gestion des comptes avec RBAC, déverrouillage, réinitialisation et réactivation, puis vérifie les parcours en local.

### Bilan P1.1

V2 crée la table des comptes sans données initiales. Quatre tests Testcontainers ont réussi sur MySQL 8.4.13, dont le démarrage et le rejeu sans nouvelle migration, le rejet d’un second Admin, l’unicité du NNI avec zéros initiaux et les contraintes de format. Le smoke test Compose local sur un volume neuf a également réussi. L’avertissement Flyway documenté dans l’ADR 001 reste présent. L’authentification et le RBAC applicatif relèvent des lots suivants.

### Bilan P1.2

V3 ajoute la génération de connexion candidat. L’API expose la connexion, le profil, le jeton CSRF et la déconnexion. Le formulaire local est accessible sur `/connexion`. Le bootstrap Admin est facultatif et lit un fichier de secret externe.

Les six tests d’intégration backend ont réussi sur MySQL 8.4.13, y compris les cinq échecs, le refus sans jeton CSRF, le remplacement de session candidat et le rejeu Flyway. Côté Angular, le contrôle TypeScript, deux tests et le build ont réussi. Sous Compose, la route Angular a été servie et le parcours Admin via Nginx a réussi avant et après retrait du montage d’amorçage. Les tests ont utilisé des données fictives et un volume éphémère. L’avertissement Flyway persiste.

### Bilan P1.3

V4 permet d’invalider les sessions lors des changements d’état et de mot de passe. L’API de gestion des comptes applique les autorisations par rôle cible. Les sept tests backend ont réussi sur MySQL 8.4.13. Sous Compose, l’Admin a créé un Manager fictif, le Manager a créé un Candidat fictif et la consultation de ce candidat par l’Admin a retourné HTTP 403. L’avertissement Flyway persiste. Le périmètre livré est l’API de gestion, avec le contrat OpenAPI et les étapes de recette locale.

### Lots P2

P2.1 installe le schéma de la banque bilingue et les protections d’historique. P2.2 expose les catégories, la création et la révision par l’Expert, ainsi que l’approbation par le Manager. P2.3 couvre la prévisualisation Excel, l’import partiel et le rapport des rejets. La banque réelle reste externe au dépôt.

### Bilan P2.1

V5 installe les catégories et versions bilingues sans données initiales. Les huit tests backend ont réussi sur MySQL 8.4.13, dont le contrôle des champs obligatoires, du code correct, de l’unicité des versions et de la protection des versions publiées. Le démarrage Compose sur un volume neuf a également réussi. L’avertissement Flyway sur MySQL 8.4 reste présent.

### Bilan P2.2

L’API expose les catégories et le cycle des versions. L’Expert crée, révise et soumet. Le Manager approuve ou rejette. Une révision approuvée archive la publication précédente dans la même transaction. Neuf tests backend ont réussi sur MySQL 8.4.13, dont le parcours HTTP et ses refus par rôle. Le démarrage Compose sur volume neuf a réussi. L’avertissement Flyway persiste. Le lot est livré côté API. L’import Excel, les écrans et les descriptions et l’historique d’édition des catégories restent à livrer.

### Bilan P2.3

V6 conserve les identifiants de prévisualisation, les empreintes et les rapports, sans conserver les classeurs. Les dix tests backend ont réussi sur MySQL 8.4.13. Le test d’import a confirmé 195 brouillons créés sur 200 lignes fictives, cinq rejets pour formule, le refus d’un fichier modifié et la restitution du même rapport après rejeu. Le démarrage Compose sur volume neuf a réussi. L’avertissement Flyway persiste. Le lot est livré côté API, et l’écran d’import reste à livrer.

### Lots P3

P3.1 expose les modèles versionnés et le circuit Manager–Admin. P3.2 ajoutera la programmation et le tirage commun figé, les quotas et le contrôle du stock, ainsi que l’annulation transactionnelle des sessions concernées par une modification de modèle actif.

### Bilan P3.1

V7 crée les modèles, les versions et leurs catégories explicites. Onze tests backend ont réussi sur MySQL 8.4.13, dont le parcours HTTP des rôles, les valeurs par défaut, la révision d’une version active et le refus d’une révision obsolète. Le démarrage Compose sur volume neuf a réussi. L’avertissement Flyway persiste. Le lot est livré côté API.

### Bilan P3.2

V8 crée les sessions, inscriptions et tirages figés. Douze tests backend ont réussi sur MySQL 8.4.13. Le scénario HTTP vérifie le refus par manque de stock, la répartition 2/1 pour un stock 4/1 et trois places, le chevauchement, et l’annulation des sessions SCHEDULED et RUNNING avec conservation du tirage. L’état RUNNING est simulé dans ce test. Le démarrage Compose a réussi sur un volume neuf après une relance due à des téléchargements Maven interrompus. L’avertissement Flyway persiste. P4 doit raccorder le démarrage et l’annulation des tentatives à ce mécanisme.

### Bilan P4.1

V9 conserve le début et l’échéance serveur, les admissions, les tentatives et leurs permutations. Les douze tests backend ont réussi, dont le lancement idempotent, le passage FR/AR avec le même tirage, le délai commun au retardataire, le refus de changement de langue, le conflit de lancement décalé et l’annulation des tentatives lors d’une révision. Compose a démarré sur un volume neuf. L’avertissement Flyway persiste. P4.2 doit livrer la restitution des questions et la persistance des réponses. La clôture automatique et les absences restent à livrer.

### Bilan P4.2

V10 persiste les choix et leur révision. La lecture d’une tentative restitue sa langue, son échéance et son ordre sans corrigé. Douze tests backend ont réussi sur MySQL 8.4.13. Le parcours HTTP couvre la reprise après reconnexion, le rejet des écritures hors périmètre ou hors délai, le rejeu d’une sauvegarde, le conflit de révision, l’effacement et la conservation après annulation. Le démarrage Compose sur volume neuf a réussi. L’avertissement Flyway persiste. La clôture, les absences, la correction et l’écran de passage restent à livrer.

### Bilan P4.3

V11 conserve la correction et le motif de clôture des tentatives, ainsi que les absences. Les douze tests backend ont réussi sur MySQL 8.4.13. Le scénario confirme la soumission explicite, le calcul sans arrondi, la désactivation du compte, le rejeu sans effet de la clôture à échéance et la conservation d’une tentative corrigée puis annulée. L’intégration appelle directement le traitement d’expiration pour contrôler le temps. Le démarrage Compose avec la tâche planifiée active a réussi après relance réseau. L’avertissement Flyway persiste. La consultation du résultat, les certificats et les écrans restent à livrer.

### Lots P5

P5.1 expose la consultation limitée du score et du statut. P5.2 traite l’émission et le téléchargement des certificats de test. Les opérations de vérification, de révocation et de rétablissement seront traitées ensuite. L’ADR 004 doit être tranchée avant de figer le traitement des certificats déjà délivrés puis affectés par une annulation.

### Bilan P5.1

La route de résultat renvoie uniquement le score et le statut après désactivation. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Le parcours HTTP couvre la soumission et l’expiration, l’accès pendant quinze minutes et le refus depuis une autre connexion, après annulation, expiration ou réactivation. Le lot réutilise le schéma V11. L’avertissement Flyway persiste.

### Bilan P5.2

V12 stocke les numéros de test et les PDF. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Le scénario vérifie l’émission après réussite, le téléchargement depuis la connexion d’origine, le refus pour une autre connexion ou une tentative annulée et la conservation de la trace. Le PDF fictif a été extrait et contrôlé visuellement après rendu Poppler. L’avertissement Flyway persiste. Le profil ne produit que des certificats de test non signés. La vérification, les certificats officiels bilingues signés, la réédition et le circuit de révocation restent à livrer.

### Bilan P5.3

V13 conserve le titulaire à l’émission et trace les demandes et décisions sur les certificats de test. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Le parcours vérifie la recherche par numéro, les refus hors rôle, l’unicité de la demande en attente, la révocation, le rétablissement et la vérification négative après annulation. L’avertissement Flyway persiste. Les PDF antérieurs sans titulaire figé sont exclus de la recherche. Le QR intranet, la réédition, l’audit global et l’émission officielle restent à livrer.

### Bilan P5.4

V14 archive les PDF remplacés et leur motif de correction. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Le scénario vérifie les droits de réédition, le même numéro après correction, le refus d’une version obsolète, la conservation des octets de la version précédente et le statut TEST_REPLACED. Le PDF de version 2 a été contrôlé visuellement. L’avertissement Flyway persiste. Le QR intranet et l’émission officielle restent à livrer.

### Bilan P5.5

V15 associe un jeton opaque aux nouvelles versions de PDF de test. La recherche authentifiée accepte le QR ou le numéro. Les douze tests backend et le démarrage Compose ont réussi. Le test décode les QR des deux PDF rendus, vérifie le refus sans session et distingue la version remplacée de la version courante. Le PDF fictif avec QR a été contrôlé visuellement. L’avertissement Flyway persiste. Le QR de test cible la boucle locale. La configuration du QR officiel sur le LAN ARMP reste à livrer.

### Bilan P6.1

V16 crée le journal d’audit en ajout seul. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Le parcours vérifie la consultation réservée à l’Admin, la pagination, la corrélation HTTP, le refus MySQL d’une mise à jour ou d’une suppression et la journalisation des transitions sans doublon au rejeu. L’avertissement Flyway persiste. Le lot couvre les sessions, les révisions de modèle et les certificats de test. Les autres domaines, les écrans et les exports restent à livrer.

### Bilan P6.2

Le schéma V16 est réutilisé. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Les tests vérifient les codes d’échec de connexion et de verrouillage, l’historique des mutations d’un compte et l’unique événement de confirmation d’import après rejeu. Le lot ajoute aussi les transitions des catégories, questions, modèles et tentatives. Le premier test a été relancé après une erreur DNS Maven. L’avertissement Flyway persiste. Les indicateurs, écrans et exports restent à livrer.

### Bilan P6.3

V17 indexe la période de programmation. L’API retourne les agrégats d’examen au total, par niveau et par session, et les agrégats de banque par catégorie et niveau. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi après correction de l’ordre des arguments JDBC. Le scénario vérifie les compteurs, l’exclusion des tentatives annulées et le périmètre Expert. L’avertissement Flyway persiste. Les graphiques, exports et autres indicateurs restent à livrer.

### Bilan P6.4

La liste paginée et le détail des tentatives finalisées ou annulées sont réservés à l’Admin et au Manager. Les douze tests backend et le démarrage Compose ont réussi après relance du téléchargement Maven. Le parcours vérifie les refus Expert et Candidat, la correspondance entre la permutation et le choix enregistré, et le masquage du score et de la décision après annulation. V17 est réutilisée. L’avertissement Flyway persiste. Les écrans et exports restent à livrer.

### Bilan P6.5

L’API exporte une page des résultats au format XLSX ou PDF pour l’Admin et le Manager. Elle reprend les filtres de la liste et omet les noms, NNI et corrigés. Les douze tests backend et le démarrage Compose sur volume neuf ont réussi. Les fichiers fictifs ont été rouverts, le classeur vérifié sans formule et le PDF contrôlé visuellement. V17 est réutilisée. L’avertissement Flyway persiste. Les graphiques et les écrans de reporting restent à livrer.

### Bilan P6.6

L’écran Angular `/reporting` affiche les indicateurs d’examen, le graphique de réussite par niveau, le suivi des sessions et les résultats individuels pour l’Admin et le Manager. Les liens Excel et PDF reprennent la page et les filtres appliqués. L’Expert dispose uniquement des agrégats de la banque de questions. Le contrôle TypeScript, les quatre tests Angular et le build de production ont réussi. Compose a démarré sur un volume neuf et le rendu des indicateurs a été vérifié dans Chrome à 1280 et 390 pixels avec des réponses d’API simulées. Les indicateurs d’activité et de file d’approbation restent à livrer.

### Bilan P6.7

L’API compte les événements d’activité par action et période UTC pour l’Admin. Elle expose les versions de questions en attente au Manager et les versions de modèles soumises ainsi que les demandes de révocation ou de rétablissement de certificats de test en attente à l’Admin. Le schéma V17 est réutilisé. Les douze tests backend sur MySQL ont réussi avec `mvn verify`. Les scénarios vérifient les droits, le filtrage temporel et la mise à jour des files après soumission et décision. L’avertissement Flyway pour MySQL 8.4 persiste. Le raccordement à Angular et les agrégats d’activité pédagogique du Manager restent à livrer.

Docker Compose a démarré sur un volume MySQL neuf. Derrière Nginx, la route d’activité renvoie HTTP 401 sans connexion.

### Bilan P6.8

L’onglet « Approbations et activité » du reporting Admin affiche les files courantes et les événements regroupés par code d’action, filtrables par date UTC. L’onglet « Approbations » du Manager affiche le nombre de versions de questions en attente et permet de l’actualiser. Le contrôle TypeScript, les cinq tests Angular et le build de production ont réussi. La recette Chrome sur Compose, avec un volume neuf et des comptes fictifs, a vérifié les deux parcours sur l’API réelle, le filtrage Admin à 390 pixels, l’actualisation Manager et le refus HTTP 403 sur l’activité pour ce rôle. Les agrégats d’activité pédagogique du Manager restent à livrer.

### Bilan P6.9

Le Manager dispose dans « Approbations et activité » des compteurs de rédaction, de décision et d’import par période UTC. La file des versions de questions reste un compteur courant. L’API est accessible au Manager et à l’Admin et réutilise le schéma V17. Elle agrège les données pour l’ensemble des Experts. Le contrôle TypeScript, les cinq tests Angular et le build de production ont réussi.

Les douze tests backend sur MySQL ont réussi. Ils vérifient le périmètre Expert, les décisions de la banque et les totaux d’un import fictif de 200 lignes, dont 195 créées et cinq rejetées, avec rejeu sans double comptage. L’avertissement de compatibilité Flyway avec MySQL 8.4 persiste.

Docker Compose a démarré sur un volume neuf. Derrière Nginx, un Manager fictif a obtenu les neuf compteurs à zéro et reçu HTTP 403 à la consultation du journal d’audit.

### Bilan P6.10

Le reporting Admin inclut un journal d’audit en lecture seule. Il réutilise l’API existante avec un filtre par code d’action et une pagination par curseur de 50 événements. Le contrôle TypeScript, les six tests Angular et le build de production ont réussi. Le test d’interface vérifie le curseur et le retrait des données après un refus d’accès. Chrome a confirmé le filtre sur l’API réelle derrière Nginx à 390 pixels dans l’aperçu local. L’export du journal reste à livrer.

### Bilan P6.11

L’Admin peut exporter en XLSX les événements de la page affichée dans le journal d’audit. L’API relit les lignes demandées par identifiant, renvoie le classeur en pièce jointe et interdit sa mise en cache. V17 est réutilisée. Les douze tests backend sur MySQL, les six tests Angular, le contrôle TypeScript et les builds de production ont réussi. Les tests backend rouvrent le classeur et vérifient les droits, l’ordre et l’identifiant de corrélation. Chrome a téléchargé le fichier depuis la page filtrée dans l’aperçu local, resté actif.

### Création de comptes dans l’interface

La page `/utilisateurs` propose à l’Admin la création d’un Manager et au Manager celle d’un Expert ou d’un Candidat. Elle réutilise l’API de P1. Le contrôle TypeScript, les six tests Angular et le build ont réussi. Chrome a vérifié sur l’aperçu local la création d’un Manager et d’un Expert fictifs, ainsi que le champ NNI du formulaire Candidat à 390 pixels. Les autres opérations de gestion des comptes et les écrans de gestion des examens restent à raccorder.

### Gestion des comptes, modèles et sessions

- `/utilisateurs` affiche les comptes par rôle et permet de modifier le profil, désactiver ou déverrouiller selon l’état. La réinitialisation du mot de passe et la réactivation avec un nouveau mot de passe sont proposées aux Candidats. Chrome a vérifié le changement de rôle affiché, la création, l’édition et la désactivation confirmée d’un Expert fictif.
- `/modeles` affiche la dernière version de chaque modèle. Le Manager crée, révise et soumet. L’Admin approuve, rejette et active. Une révision active exige une confirmation explicite. Chrome a vérifié la création, la soumission, l’approbation, l’activation et la révision confirmée d’un modèle fictif.
- `/sessions` affiche les sessions pour les deux rôles. Le Manager programme avec un modèle actif et des candidats actifs, démarre et annule avec motif. Le formulaire interprète la date dans le fuseau du poste et transmet un instant UTC. Chrome a vérifié la programmation, le démarrage et l’annulation d’une session fictive à 390 pixels.

Le contrôle TypeScript, les six tests Angular et le build de production ont réussi. L’aperçu Docker Compose est resté actif. Restent notamment les écrans de banque et d’import, l’admission des retardataires, le parcours Candidat et la gestion des certificats.

### Dashboard et organisation de la gestion des comptes

Le Dashboard Admin et Manager présente les réussites et échecs par modèle, la courbe quotidienne d’activité des Experts et les six questions les plus tirées. Le contrat OpenAPI et l’ADR 020 détaillent les agrégats. La gestion des comptes s’ouvre sur la liste filtrable des rôles autorisés. L’ajout et la modification ont des routes distinctes, avec des formulaires en deux colonnes sur ordinateur. Le NNI est affiché pour le Candidat et reste son identifiant. Les champs historiques absents de l’API des comptes ne sont pas renseignés à partir des captures.

Les douze tests MySQL et les six tests Angular ont réussi. Chrome a vérifié le rendu du Dashboard sur ordinateur et mobile avec l’activité et les tirages de la base locale, un résultat fictif injecté pour vérifier les hauteurs des colonnes et la création puis la modification d’un utilisateur fictif via l’API réelle. L’aperçu local a été actualisé et reste actif.

### Interrupteurs de comptes et informations de profil

V18 ajoute les champs facultatifs de naissance et de genre. L’Admin peut désactiver et réactiver un Manager par l’interrupteur d’état, avec confirmation et nouveau mot de passe à la réactivation. L’interface utilise une icône de modification, un œil dans le champ du mot de passe et un interrupteur de génération. Les treize tests MySQL et les six tests Angular ont réussi. Chrome a vérifié à 390 pixels la création d’un Manager fictif, la relecture de ses champs, le masquage du mot de passe et la connexion après désactivation et réactivation. V18 a été appliquée au volume existant de l’aperçu local.

### Navigation Dashboard et fenêtres d’édition

Après connexion, les rôles de gestion accèdent directement au Dashboard. Les indicateurs, résultats, agrégats de banque, approbations et audit autorisé s’ouvrent dans le Dashboard. « Mon compte » est une vue dédiée, accessible par une icône de profil, et affiche les données du compte connecté renvoyées par `/auth/me`. La création et la révision de modèles ainsi que la programmation, le démarrage et l’annulation des sessions utilisent des fenêtres modales. La reprogrammation suit la règle de création d’une nouvelle session.

Les treize tests MySQL, les six tests Angular et le build ont réussi. Chrome a vérifié à 390 pixels l’arrivée au Dashboard, les vues intégrées Manager et Admin, le profil personnel et la fermeture au clavier des fenêtres de création et de révision de modèle et de programmation de session. L’aperçu local reste actif.

### Banque Expert et données de création des comptes

Le nouveau logo fourni est utilisé dans les écrans Angular. V19 distingue le NNI Expert de son identifiant de connexion et ajoute les descriptions et dates des catégories. La liste des catégories compte les questions selon leur dernière version. Le Manager doit saisir le NNI, le genre, le lieu et une date de naissance antérieure à 2007 à la création d’un Expert ou d’un Candidat.

L’Expert dispose de listes recherchables, de l’ajout bilingue avec quatre options, de la prévisualisation puis confirmation d’un import Excel et de la consultation des modèles. L’approbation des questions reste réservée au Manager. Les niveaux d’un import proviennent des lignes du fichier et les dates des catégories historiques restent inconnues.

Les treize tests MySQL et les six tests Angular ont réussi. Chrome a vérifié la création d’un Expert fictif, le nouveau logo, la création d’une catégorie, l’ajout et la soumission d’une question fictive, l’import Excel avec confirmation, le compteur de catégorie et l’accès Expert aux modèles. L’aperçu local a été actualisé.

Le catalogue « Banque de questions » est géré par l’Expert et consultable par l’Admin. Le Manager consulte uniquement les questions encore soumises dans sa file d’approbation. L’éditeur de modèles utilise une route distincte pour les références de catégories. Les treize tests MySQL, les six tests Angular et la recette Chrome des trois rôles ont réussi.

### Cadre de navigation commun

Le cadre Angular des pages authentifiées affiche à gauche les menus autorisés et à droite la page active, y compris le profil et les formulaires. Sur mobile, le menu s’ouvre dans un panneau latéral. Le catalogue de navigation fournit les mêmes rôles à la barre latérale et aux contrôles d’accès aux routes. Une URL interdite affiche « Accès refusé » dans le cadre commun. Les contrôles Spring Security restent applicables aux appels directs de l’API.

Les six tests Angular et le build ont réussi. Chrome a vérifié la persistance de la barre lors de la navigation, les menus des trois rôles de gestion, le refus d’une URL interdite et le panneau latéral à 390 pixels. L’aperçu local est actualisé.

« Mon compte » est de nouveau une page autonome. Les formulaires alignent les boutons d’enregistrement et d’annulation sur une rangée et gardent l’astérisque du mot de passe sur la même ligne que son libellé. Les tableaux utilisent des règles communes pour l’alignement des en-têtes, cellules et valeurs numériques. Le build et les six tests Angular ont réussi. Chrome a contrôlé la page de profil, les formulaires de compte et de modèle à 390 pixels et l’alignement des tableaux de comptes, de sessions et d’indicateurs.


## 9 novembre 2026 — Pagination et actions en lot des questions

Pagination réactive avec tailles 5/10/25/50/100. Sélection par page ou sur tous les résultats éligibles, conservée entre pages. Confirmation de soumission Expert et approbation Manager, appels individuels séquentiels avec CSRF, bilan des succès et échecs et rechargement. Admin en consultation. Voir ADR-023.

Validation exécutée dans Docker local — build Angular, contrôle TypeScript et 11 tests réussis dont 5 sur la pagination, sélection multi-pages, soumission, approbation, conflit partiel et absence de commandes Admin. Les API sont simulées dans ces tests frontend. Aucun changement backend ou schéma.

Retrait demandé du bouton global Aperçu des questions pour Expert et Manager. Le détail individuel reste disponible. Aucun changement API ou base de données.

Suppression complète demandée de l’aperçu global des questions pour tous les rôles, bouton, dialogue et méthode associés retirés. Le détail individuel et la prévisualisation obligatoire des imports Excel restent disponibles.


## 9 novembre 2026 — Parcours candidat et signataire

Connexion candidat vers /examen, sessions personnelles, tutoriel à deux pages, présence renouvelée, choix de langue, attente du lancement Manager et entrée tardive selon admission existante. Passage avec palette, navigation, réponses confirmées, reprise et chronomètre synchronisé. Arrêt confirmé, résultat et téléchargement protégés pendant 15 minutes. Justificatif PDF d’échec distinct du certificat.

Menu Admin Président et signature, PNG/JPEG validé et normalisé, versions privées en MySQL (V20), contrôle concurrent expectedId, audit. Émission avec signataire courant, correction conservant le signataire original. Certificat paysage vert/jaune inspiré du document fourni, rendu avec données fictives uniquement, mention TEST — NON VALABLE conservée. La configuration ne constitue pas une signature cryptographique et n’active pas une émission officielle de production.

Vérifications exécutées — compilation et 14 tests backend MySQL Testcontainers, 12 tests Angular, inspection du PDF rendu et lecture de son QR. Chrome local avec API simulées pour tutoriel, réponse, arrêt et résultat, largeur 390 px sans débordement du tutoriel. Connexion Admin réelle locale et chargement du menu signature, refus 403 de l’API candidat pour Admin. Le scénario complet navigateur avec une session métier réelle n’a pas été exécuté dans cette validation. Les transitions serveur restent couvertes par les tests backend existants.

Les documents déjà émis sont conservés. Les changements visuels du gabarit et les nouvelles signatures concernent les nouvelles émissions. La marque pour plus tard reste locale à la vue, contrairement aux réponses sauvegardées sur serveur.


## 10 novembre 2026 — Approbation sessions, niveau unique, signature et résultats

A-90/A-91 et ADR-025 consignent les demandes explicites. Migration V21, approbation Admin auditée, démarrage Manager refusé avant approbation (y compris pour les anciennes sessions programmées). Bouton Admin dans le détail de session, état d’approbation et verrouillage du bouton Manager.

Import Excel sans colonne level, paramètre multipart level obligatoire issu du formulaire et inclus dans l’empreinte de prévisualisation. Anciens classeurs acceptés avec niveau remplacé. Modèle téléchargeable et modèle versionné actualisés. Création simple sans deuxième sélecteur.

Interface signature à la charte ARMP. Résultat détaillé Admin/Manager avec profil, durée prévue, durée réelle, date, compteur réponses/questions, score, recherche et quatre options dans l’ordre individuel avec indication textuelle et visuelle de la réponse choisie/correcte.

Validation exécutée — 14 tests d’intégration backend réussis, 1 test supplémentaire du classeur réussi (niveau sélectionné, compatibilité ancien fichier et empreinte), compilation TypeScript et 12 tests Angular réussis. Chrome avec données fictives simulées — écran signature, résultat détaillé à quatre options et recherche inspectés. Déploiement local api/nginx healthy, V21 appliquée. Aucun déploiement OVHcloud.


10 novembre 2026 — Boutons Approuver déplacés dans les colonnes Actions des listes sessions et modèles (Admin) et questions en attente (Manager), à côté de la consultation. Retrait des doublons dans les détails. État approved ajouté à la liste des sessions pour masquer les approbations déjà effectuées. RBAC et contrôles de transition conservés. Vérifications exécutées — 15 tests backend, 12 tests Angular et compilation production.

### 10 novembre 2026 — Détails des modèles et sessions en pop-up

- « Ouvrir » affiche un dialogue modal ARMP et un tableau propriété/valeur pour les modèles et sessions. Fermeture par bouton ou Échap, bloquée pendant une requête.
- Approbations déplacées des lignes de liste vers le détail : Admin uniquement, modèle soumis ou session programmée non approuvée. Droits et API inchangés.
- Révision de modèle dans un dialogue séparé ; confirmations de session dans le dialogue de détail, sans empilement de fenêtres. Messages et erreurs visibles dans le pop-up.
- Vérifications exécutées : compilation Angular production, contrôle TypeScript, 12 tests frontend réussis. Parcours Chrome local avec API simulée : ouverture/tableau/fermeture Échap des deux écrans, approbation Admin et masquage Manager. Aucun changement des données réelles lors de ces parcours.
- Aperçu Docker local reconstruit ; service nginx sain sur le port 18080. Aucun déploiement OVHcloud.

### 14 novembre 2026 — Résultats, sessions ouvertes et tirages individuels

Demande et précisions du propriétaire consignées dans A-92 à A-99 et ADR-014-evolutions-examens-novembre.md.

- Résultats : huit colonnes d’identité/score/décision et actions ; export PDF détaillé Admin seul ; export Excel avec libellés français et sans UUID dans le contexte.
- Modèles : codes générés côté serveur et conservés aux révisions, titre indicatif, seuil par défaut 50 %, cocher/décocher toutes les catégories ; approbation Admin puis activation Manager (RBAC backend modifié).
- Banque : codes automatiques si absents, conservation des références externes fournies, import identique autorisé dans un autre niveau avec nouveau code en cas de collision ; dédoublonnage au sein du niveau et rejeu de lot idempotent.
- V22 : sessions ouvertes par défaut, durée complète individuelle persistée côté serveur, mode commun conservé, tirages indépendants figés par inscrit. Anciennes sessions préservées. Clôture Manager sans tentative active ; annulation d’incident distincte. Une tentative expirée en attente de correction empêche une nouvelle entrée concurrente.
- Alertes internes persistantes pour Admin lors des réactivations de candidats ayant une tentative finalisée ; lecture acquittable dans l’en-tête. Aucun email externe.
- Certificats nouveaux : ARMP-année-0001 à ARMP-année-10000 ; séquence annuelle verrouillée. Au plafond, score sauvegardé et alerte Admin, aucun certificat hors plage. Anciennes références et marquage TEST — NON VALABLE conservés.
- Vérifications exécutées sur le code final : 16 tests backend MySQL Testcontainers (22 migrations/rejeu), 12 tests frontend, compilation production et TypeScript. Parcours Chrome à API simulée Admin/Manager/Expert : activation, sélection catégories, défaut session ouverte, colonnes résultats, export PDF Admin, masquage alertes/code catégorie et genre français. PDF individuel rendu en PNG et inspecté ; fichiers synthétiques dans imports/validation-20261114 non versionné. OpenAPI YAML parsé avec SnakeYAML sans doublon de clé.
- Mise à jour locale uniquement ; aucun déploiement OVHcloud. Avertissement Flyway/MySQL 8.4 déjà connu toujours présent.
- Installation locale finale terminée : API/Nginx/MySQL sains, endpoint santé via http://localhost:18080 vérifié. Le dernier JAR a été compilé depuis les sources finales dans l’image de build déjà en cache, puis empaqueté avec le même runtime Java 21 ; les fichiers intermédiaires restent dans imports/validation-20261114/runtime-build (ignoré). Le build Docker redondant qui retéléchargeait toutes les dépendances a été interrompu.

## Présentation et PDF — validation du 14 novembre 2026

- ADR-015 : codes techniques masqués dans les listes et formulaires, titres/noms exposés par les API, explications sur génération/immutabilité/tirage retirées.
- Notifications Admin : cloche accessible, badge non lu, acquittement conservé.
- En-tête partagé avec logo ARMP pour certificat, justificatif et exports de résultats ; justificatif remanié. Archives existantes conservées.
- Validation exécutée : Maven verify, 17 tests réussis ; frontend build, lint et 12 tests réussis ; contrôles Playwright Admin/Manager/Expert avec données fictives, dont compteur et acquittement de notification.
- PDF de test rendus et inspectés (certificat, justificatif et les deux pages du résultat individuel). Artifacts privés dans imports/validation-presentation, non versionnés.
- Aperçu Docker local actualisé sur http://localhost:18080 ; API et nginx redémarrés, données conservées. Aucun déploiement OVHcloud.

## Livraison locale du 15 novembre 2026 — ADR-016

- Certificat paysage FR à gauche/AR à droite, en reprenant les intitulés de la référence utilisateur. Logo ARMP central, sigle mauritanien fourni en filigrane ; identité/signataire/QR/référence/version/niveau/date préservés. Source exemple privée non versionnée, aucune identité/signature de référence recopiée. PDF optimisé à environ 382 Ko pour rester compatible avec le stockage MySQL. Archives existantes inchangées.
- Session ouverte automatique à l’activation d’une version du modèle, titre Session + titre du modèle. Admin seul déclenche ; Manager inscrit des candidats actifs même pendant une session ouverte. Inscription idempotente et tirage propre au candidat ; clôture/annulation existantes conservées.
- Réactivation après examen : demande Manager avec mot de passe haché en attente, décision Admin depuis la cloche, compte désactivé jusque-là, décisions auditées et protégées contre répétition.
- Passage : plus de rechargement intégral périodique ; présence légère sans désactiver les réponses. Coupure détectée : écran bloqué et incident transmis dès que possible. Surveillance serveur dès création des nouvelles tentatives, annulation individuelle après plus de 30 secondes sans présence (vérification toutes les 5 secondes). Tentatives annulées non consommées, réponses conservées, autres candidats non interrompus. Anciennes tentatives surveillées à leur premier signal.
- Tests exécutés : Maven verify 17/17 ; frontend 12/12, build production et contrôle TypeScript. Contrat OpenAPI parsé. Chrome/Playwright : ajout de candidats Manager, lancement Admin, approbation notification, absence de rechargement de questions pendant les signaux, écran d’incident individuel. Données fictives uniquement.
- Rendu du certificat inspecté et QR décodé dans les tests. Migration Flyway V23 appliquée sur l’aperçu Docker local, données conservées. Aucun déploiement OVHcloud.

## Livraison locale ADR-017 — 15 novembre 2026

Certificat bilingue modifié selon demande : QR visible, UTC, version et TEST NON VALABLE retirés ; Je soussigné, Mr. président configuré, Mr. titulaire, NNI, date/lieu de naissance, attestation, date et signature. Identité figée par migration V24 pour les nouveaux certificats ; rééditions conservent cet instantané. Archives PDF inchangées. Données manquantes des anciens profils indiquées sans les inventer.

Démarrage réservé Manager après approbation Admin, RBAC backend et boutons corrigés. Tests exécutés : Maven verify 17 tests réussis ; frontend production build, TypeScript et 12 tests réussis ; Chrome/Playwright Admin approbation sans démarrage, Manager démarrage bloqué avant approbation puis autorisé. Rendu PDF inspecté avec identité/signature fictives ; test de conservation des informations de naissance lors d’une correction du nom. Aperçu local actualisé et services Docker sains ; aucun déploiement OVHcloud.

## Livraison locale du 21 novembre 2026 — ADR-018

Dénomination institutionnelle remplacée dans le certificat et l’en-tête PDF commun : Autorité de Régulation de la Commande Publique / سلطة تنظيم الطلبية العمومية. Texte arabe du certificat source repris dans son intégralité avec le remplacement du nom : formule complète d’attestation, abréviation historique de la source, lien de naissance « في », ponctuation. Pointillés vectoriels sous numéro, président, titulaire, NNI, naissance, date et signature. Mise en page, logo fourni et filigrane conservés ; Helvetica français, corps arabe courant et titres gras, approximation visuelle de la police du texte source rasterisé.

Validation exécutée : Maven verify, 17 tests réussis ; certificat, justificatif et export de résultat générés, certificat final inspecté visuellement. Aucun changement frontend, de schéma API ou de migration. Archives préexistantes conservées, prochaine émission/réédition avec le nouveau modèle. Aperçu Docker local actualisé ; aucune publication OVHcloud. Référence nominative et exemples fictifs de validation conservés uniquement sous imports/ ignoré.
## Ajustement visuel du 22 novembre 2026 — ADR-018

Titres institutionnels du certificat agrandis, avec un renforcement du titre arabe ; référence centrée sur la page entre les colonnes française et arabe, pointillés associés centrés. Validation exécutée : compilation Maven package et PdfPresentationTest (1 test réussi), PDF fictif généré et rendu PNG inspecté visuellement. Aperçu Docker local actualisé et endpoint santé UP sur localhost:18080. Aucun changement métier, API ou migration ; archives existantes inchangées.


## Historique des présidents — 22 novembre 2026 (ADR-019)

Historique paginé ajouté au menu Admin Président et signature : noms, dates d’enregistrement, statut courant/archivé et consultation privée de chaque image. Réutilisation des versions V20 existantes, aucune migration ni suppression. Les nouvelles versions conservent le nom et l’image antérieurs ; les certificats restent liés à leur signataire d’origine. Le nom de signature reste indépendant du compte de connexion, comme prévu dans ADR-024.

Validation exécutée : Maven verify, 18 tests réussis (conservation, pagination, concurrence et accès Admin/Manager/Expert) ; build Angular et 13 tests réussis. Chrome avec réponses API fictives : historique et consultation de signature vérifiés, rendus desktop/mobile inspectés. Images et données de validation uniquement sous imports/ ignoré. Contrat OpenAPI mis à jour. Aperçu local Docker actualisé, services sains ; aucun déploiement OVHcloud.

## Export individuel PDF — 22 novembre 2026 (ADR-020)

Les libellés [Réponse choisie] et [Bonne réponse] sont en gras ; [Bonne réponse] est en vert. Texte des options et permissions inchangés. Validation : Maven verify, 18 tests réussis ; export fictif généré et rendu inspecté, y compris les deux libellés sur une même option. Backend local recompilé ; aucune migration ni modification frontend.

## Certificat : titre et polices — 26 novembre 2026 (ADR-021)

Titre CERTIFICAT N° ARMP-année-numéro sur une seule ligne en Helvetica, taille commune 22 points. Suppression de la référence centrée séparée. Prise en charge des fichiers privés Traditional Arabic Regular (trado.ttf) et Bold (tradbdo.ttf) via imports/certificate-fonts, montage en lecture seule et variable ARMP_CERTIFICATE_FONT_DIR. Fontes absentes du poste : fallback serif explicitement journalisé, rendu Traditional Arabic exact restant à vérifier après fourniture des deux fichiers. Aucune fonte propriétaire ajoutée au dépôt.

Validation exécutée : Maven package + PdfPresentationTest, 1 test réussi ; PDF fictif et PNG générés, rendu inspecté. Aucune migration ni modification des archives. Mise à jour de l’image locale, pas de déploiement OVHcloud.

## Certificat Montserrat et Traditional Arabic — 26 novembre 2026

Référence noire à la suite de CERTIFICAT, même taille 22 points et pointillés dessous. En-têtes français Montserrat Regular et SemiBold incorporés, une ligne chacun ; nom actuel Commande Publique conservé. Montserrat téléchargée depuis le dépôt officiel des auteurs, licence OFL conservée. Traditional Arabic installée via Windows Update (composant Language.Fonts.Arab) avec élévation, sans redémarrage requis. Les deux fichiers privés trado.ttf et tradbdo.ttf restent dans imports/certificate-fonts ignoré et monté en lecture seule. Le rendu arabe recadre les marges transparentes de la fonte pour conserver les hauteurs visuelles prévues.

Validation finale : Maven package et PdfPresentationTest avec les deux fontes montées, 1 test réussi ; certificat fictif et PNG inspectés. Backend local mis à jour après reprise de la vérification automatique des autorisations. Aucune migration ni modification des certificats archivés, aucun déploiement OVHcloud.

## Libellés et niveau du certificat — 26 novembre 2026

Libellés français fixes en Montserrat Regular, y compris titres, NNI, naissance, date et signature ; données variables avec leurs polices précédentes. CERTIFICAT N° est un libellé commun ; numéro noir Helvetica Regular centré sur la page, même ligne, avec pointillés. Niveau masqué sur le PDF uniquement. Maven package et PdfPresentationTest : 1 test réussi, absence du niveau vérifiée, rendu fictif inspecté visuellement. Backend local actualisé, aucune migration, archives inchangées.

Correction du titre institutionnel : Montserrat SemiBold rétabli pour le nom de l’Autorité uniquement. Maven package et test PDF réussis (1 test), rendu inspecté, aperçu local actualisé.

28 novembre 2026 : titre arabe du certificat remplacé par « إجازة رقم », style Traditional Arabic Bold conservé. Maven package et PdfPresentationTest réussis (1 test), rendu PDF inspecté, mise à jour locale du backend.

## Audit en français — 28 novembre 2026

Traduction des 39 actions, des types de cibles et des détails dans Activité par action, Journal d’audit et export Excel. Filtre par liste française, codes API conservés. Événements stockés inchangés et accès Admin maintenu. Correspondances frontend/backend vérifiées ; test backend de couverture des enums ajouté. Ancienne assertion de certificat attendait encore le niveau : alignée sur son masquage déjà demandé.

Validation : Maven verify, 19 tests réussis ; build Angular et 13 tests réussis. Contrôle Chrome avec réponses fictives : filtre, journal et activité traduits, captures inspectées. Aperçu local actualisé et services sains. Aucune migration ni modification du contrat API.

## Nettoyage local confirmé — 29 novembre 2026

Remise à zéro exécutée selon A-112/ADR-025 après arrêt de l’application et sauvegarde finale. Restauration de la sauvegarde dans un MySQL isolé vérifiée, puis nettoyage testé sur cette copie et appliqué au projet armp-preview-local. Les 25 tables contrôlées correspondent à l’état attendu : 1 Admin actif inchangé (toutes colonnes comparées, mot de passe compris), 24 migrations, 1 verrou d’import, 1 pointeur de signataire vide ; toutes les autres tables vides. 38 clés étrangères et 4 déclencheurs préservés. Copie temporaire de restauration supprimée, sauvegardes privées conservées.

Redémarrage réussi ; /api/v1/health répond HTTP 200 et UP. Après redémarrage : audit, questions, sessions et signatures toujours vides. Aucun déploiement distant effectué, aucun code applicatif modifié. Pas de test de connexion avec saisie du mot de passe : accès Admin contrôlé par statut actif et comparaison intégrale avant/après du compte.

## Déploiement OVHcloud partagé — 29 novembre 2026

Déploiement autorisé sur le VPS EST QCM, sous `https://armp.est-qcm.site`, dans `/opt/armp`. Images `armp-api:2026.11.29.1` et `armp-web:2026.11.29.1` compilées localement, archive transférée et SHA256 vérifié. Configuration Compose OVH testée localement dans une base jetable avant démarrage distant. Ajustement du paramètre QR historique : origine locale conservée, aucun QR affiché selon A-104. Aucun changement du code métier.

Base neuve, 24 migrations appliquées, seul Admin fictif de bootstrap. Aucun compte local ni question, signature, résultat ou certificat transféré. Polices privées montées séparément. Les secrets restent hors Git et les accès sont remis dans un fichier local privé.

Sauvegarde EST QCM avant modification. Caddy partagé validé puis frontend EST QCM recréé avec montage persistant du Caddyfile ; backend et base EST QCM non redémarrés. Vérifications HTTPS exécutées : accès anonyme ARMP refusé (401), portail Angular accessible après protection testeurs, santé API UP, cookie Secure, connexion Admin, tableaux de bord, notifications, résultats, modèles et déconnexion. EST QCM répond UP sur HTTPS après installation.

Sauvegardes ARMP privées quotidiennes à 04:00 UTC avec délai aléatoire jusqu'à cinq minutes, sept copies conservées. Première sauvegarde exécutée ; restauration MySQL isolée sans réseau ni port publiée testée, comptes/migrations/triggers concordants, conteneur et volume de restauration supprimés. Configuration partagée Caddy incluse dans les sauvegardes suivantes.

Mesure au repos après connexion : backend ARMP environ 203 Mio, MySQL 465 Mio, Nginx 4 Mio ; environ 1,7 Gio disponibles sur le VPS. Ce résultat ne remplace pas une recette de cinq examens simultanés : elle reste à faire après import par le propriétaire d'une banque réelle. Aucun test avec des questions inventées ni de signature officielle sur ce serveur.

### Accès direct au formulaire de connexion — 29 novembre 2026

Selon la demande explicite A-113 / ADR-027, suppression de Basic Auth uniquement sur le bloc Caddy ARMP. Configuration sauvegardée, validée puis rechargée sans redémarrer les applications. Vérifications exécutées : page publique HTTP 200 sans challenge d'identification, santé UP, cinq API privées renvoient 401 sans session, connexion Admin et tableaux de bord accessibles après authentification, cookie Secure et déconnexion fonctionnels. EST QCM reste UP. Secret de passerelle testeur supprimé, contrôle d'exploitation adapté et sauvegarde actualisée. Comptes et droits applicatifs inchangés.
