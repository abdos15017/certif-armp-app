# CAHIER DES CHARGES FONCTIONNEL ET TECHNIQUE
## Refonte intégrale de la plateforme de certification des spécialistes en passation des marchés publics — ARMP Mauritanie

**Version : 2.0 — Consolidation des arbitrages du 8 novembre 2026**  
**Statut : spécifications approuvées au titre des arbitrages A-01 à A-89 et C-01 à C-03 ; document destiné à Codex et à la maîtrise d'ouvrage**  
**Technologies imposées : Angular (TypeScript), Spring Boot (Java), MySQL ; Docker Compose**  
**Langues : français / arabe, prise en charge RTL**  
**Environnements : recette OVHcloud HTTPS sur Internet, puis production sur serveur Ubuntu local ARMP en LAN**

> **Portée de validation.** Les règles reprises dans le registre `02-registre-arbitrages.md` constituent les décisions confirmées par le commanditaire. Les prescriptions d'architecture, de sécurité, de qualité et d'exploitation sont des exigences de réalisation proposées pour livrer le logiciel ; elles ne prétendent pas décrire l'ancien code source. Si elles entrent en conflit avec une décision métier, l'écart est signalé avant toute modification de périmètre.

---

# 1. Objet, contexte et objectifs

## 1.1 Objet de la mission

Reconcevoir **from scratch** la plateforme de certification des spécialistes en passation des marchés publics de l'Autorité de Régulation des Marchés Publics (ARMP) en conservant le périmètre métier et l'identité visuelle historique observés dans le guide de mai 2020, la présentation de novembre 2020 et l'exemple de certificat communiqué. L'application doit couvrir toute la chaîne : référentiels et banque de questions bilingue ; comptes et habilitations ; modèles validés ; programmation et lancement de sessions ; examens collectifs équitables ; calcul des résultats ; certificats ; reporting et archivage ; audit et restauration.

Cette refonte ne constitue **pas** une migration automatique de l'ancien logiciel. Le code historique, son schéma de base de données et l'intégralité des questions ne sont pas fournis. Les données réelles de questions seront importées par Excel, avec contrôle strict de leur qualité.

## 1.2 Sources de référence

| Réf. | Document | Apports réellement documentés |
|---|---|---|
| D1 | Guide d'utilisateur ARMP, mai 2020 (19 pages) | Quatre rôles, écrans, modules, navigation et chronomètre, approbation de modèles, import Excel, certificat et justificatif. |
| D2 | Présentation de la plateforme ARMP, novembre 2020 (16 diapositives) | Objectifs, répartition des questions par catégories, tirage aléatoire, démarche de certification, contexte LAN/distance, organisation opérationnelle. |
| D3 | Exemple de certificat ARMP fourni (PDF, 1 page) | Composition bilingue FR/AR, logo institutionnel, zones d'identité, de numéro et de signature. Ne pas réutiliser les données personnelles ni la signature figurant dans l'exemple. |
| D4 | Arbitrages métier A-01 à A-89 et clarifications C-01 à C-03 | Source **prioritaire** pour les règles définitives, corrigeant les contradictions entre D1 et D2. |

**Écart documentaire résolu :** D1 décrit un seuil de 75 % par défaut, D2 mentionne 50 %. L'ARMP a décidé **75 % par défaut, configurable par modèle, score supérieur ou égal au seuil** (A-01). Le guide attribue certaines opérations à l'Expert ; le Manager est désormais seul responsable de créer les modèles et d'approuver les questions (A-03, A-59).

## 1.3 Résultats attendus

1. Un code source Angular + Spring Boot propre, structuré, commenté lorsque nécessaire et maintenable ; un seul référentiel MySQL géré par migrations versionnées.
2. Des workflows déterministes, sûrs et testables, sans règles métier importantes laissées à l'interprétation de Codex.
3. Un dossier d'exploitation permettant la recette sur OVHcloud puis le transfert vers Ubuntu ARMP sans changer le code applicatif.
4. Une interface bilingue fidèle aux écrans historiques et responsive ; des PDF de certificat conformes à la présentation institutionnelle après validation graphique.
5. Une traçabilité complète des approbations, des annulations, des versions de questions, des connexions et des certificats.

## 1.4 Périmètre exclu

Sont hors du périmètre initial : paiement en ligne, inscription publique autonome, envoi d'email/SMS, contrôle biométrique, vidéosurveillance intégrée, génération de questions officielles par IA, surveillance du poste candidat, signature cryptographique qualifiée, accès aux examens hors du réseau ARMP de production, reprise de l'ancien schéma SQL sans sources, et injection des données personnelles réelles dans l'instance OVHcloud.

---

# 2. Synthèse impérative des règles métier

Les **89 décisions** détaillées et opposables figurent dans `02-registre-arbitrages.md` (également au format JSON). Les invariants les plus structurants sont les suivants :

- **Acteurs :** un seul Administrateur, Managers, Experts, Candidats. Le Manager crée les modèles, programme/annule les sessions, gère Experts et Candidats, approuve les questions. L'Administrateur valide/active les modèles, gère les Managers, examine le journal d'audit et approuve les révocations.
- **Identité :** NNI candidat unique, 10 chiffres exacts ; identifiant de connexion = NNI ; téléphone facultatif à 8 chiffres exacts commençant par 2, 3, 4 ou 7.
- **Questions :** une question comporte 4 réponses et une seule correcte, avec textes FR et AR strictement équivalents ; import Excel partiel après aperçu, rapport de rejets ; versionnement et approbation du Manager.
- **Modèles :** niveau Débutant, Intermédiaire ou Avancé ; 80 questions, 60 minutes et 75 % par défaut, tous configurables ; seul Administrateur valide et active.
- **Sélection :** pour chaque session, dès sa programmation, un tirage **commun figé** ; répartition proportionnelle à la banque éligible par catégorie, redistribution des quotas insuffisants ; blocage si stock global insuffisant ; aucun doublon.
- **Équité :** toutes les personnes de la session ont les mêmes identifiants de versions de questions ; ordre de questions et ordre des 4 options aléatoires **par candidat** et sauvegardés ; même bonne réponse métier dans les deux langues.
- **Passage :** démarrage collectif déclenché par le Manager (possiblement avancé ou retardé avec traçabilité) ; chronomètre commun côté serveur ; retardataire sur autorisation du Manager avec seulement le temps restant ; sauvegarde serveur à chaque réponse ; navigation libre ; langue verrouillée dès le démarrage.
- **Évaluation :** 1 point si correct, 0 sinon, sans pénalité ; soumission anticipée après confirmation ou automatique à l'expiration ; score et statut uniquement pour candidat, détails uniquement Manager et Administrateur.
- **Compte candidat :** désactivé après passage ; fenêtre limitée de consultation pour résultat et téléchargement immédiat ; nouvelle tentative après échec **ou réussite** seulement après réactivation avec **nouveau mot de passe** imposé par Manager.
- **Annulation :** session annulée sur incident collectif ou modification du modèle ; tentatives non consommées, réponses conservées ; nouveau tirage pour nouvelle session ; justification lors d'une annulation par Manager.
- **Certificats :** PDF signé avec signature numérisée dès réussite ; numéro `ARMP-AAAA-NNNNNN` unique ; sans date d'expiration ; QR local affichant seulement authenticité, nom, niveau, date et statut ; correction versionnée sur même numéro, anciennes versions remplacées ; révocation et rétablissement selon workflow Manager → Administrateur.
- **Conservation :** données métier et journal d'audit permanents ; sauvegarde automatique quotidienne **sept copies** uniquement, sur le même serveur Ubuntu, non chiffrées avec accès système limité, politique de risque explicitement acceptée.
- **Déploiement :** recette Internet HTTPS sur OVHcloud avec **seule banque de questions réelle** et utilisateurs/certificats fictifs ; production Ubuntu LAN uniquement, HTTP demandé explicitement par l'ARMP malgré les risques documentés.

---

# 3. Profils, périmètres et sécurité des habilitations

## 3.1 Administrateur (`ADMIN`)

Un seul compte Administrateur existe pour une instance donnée. Il peut gérer les comptes Managers et les déverrouiller, approuver ou refuser les modèles proposés par un Manager, activer/désactiver les modèles, administrer la signature numérisée sous contrôle strict, approuver ou rejeter les révocations/rétablissements des certificats, consulter tous les résultats détaillés et **être l'unique rôle autorisé à consulter le journal d'audit permanent**.

La perte de son accès relève exclusivement d'une procédure exceptionnelle documentée menée par un prestataire informatique habilité, avec intervention technique traçable, sans contournement permanent ni compte d'administration caché.

## 3.2 Manager (`MANAGER`)

Le Manager peut : créer/modifier/désactiver/réactiver les comptes Candidats ; créer/modifier/désactiver et déverrouiller les Experts ; déverrouiller Candidats ; créer des modèles puis demander validation ; programmer/lancer/annuler/reprogrammer les sessions ; admettre/refuser les retardataires ; examiner et approuver les questions proposées par les Experts ; importer les questions selon permissions définies ; voir résultats détaillés et dashboards ; réinitialiser les mots de passe candidats ; imprimer identifiants et convocations ; régénérer les certificats, corriger les données de titulaires et présenter les demandes de révocation/rétablissement.

Un Manager **ne peut pas** approuver ses propres modèles à la place de l'Administrateur, ni voir le journal d'audit exhaustif, ni approuver sa propre demande de révocation.

## 3.3 Expert (`EXPERT`)

L'Expert gère les catégories et rédige les questions/réponses FR/AR, ainsi que les nouvelles versions du contenu. Son travail est soumis au Manager pour approbation. Il consulte les référentiels pédagogiques nécessaires et les statistiques agrégées autorisées, mais **jamais les résultats individuels ni les réponses données par un candidat**, ni les secrets administratifs.

## 3.4 Candidat (`CANDIDATE`)

Le Candidat, authentifié par NNI et mot de passe, consulte son tutoriel et ses sessions autorisées, choisit la langue avant l'examen, passe l'examen et consulte score/statut. En cas de réussite, il télécharge immédiatement le PDF signé depuis la fenêtre de consultation post-examen. Il n'a jamais accès au corrigé, à la bonne réponse dans les réponses API ou à un autre candidat.

## 3.5 Matrice RBAC minimale

| Action | ADMIN | MANAGER | EXPERT | CANDIDAT |
|---|:---:|:---:|:---:|:---:|
| Créer/gérer Managers | Oui | Non | Non | Non |
| Créer/gérer Experts | Non | Oui | Non | Non |
| Créer/gérer Candidats | Non | Oui | Non | Non |
| Déverrouiller Managers | Oui | Non | Non | Non |
| Déverrouiller Experts / Candidats | Non | Oui | Non | Non |
| Créer et modifier les questions | Non | Contrôle / correction selon habilitation | Oui | Non |
| Approuver une question | Non | Oui | Non | Non |
| Créer/modifier modèles | Non | Oui | Non | Non |
| Valider/activer modèles | Oui | Non | Non | Non |
| Programmer/lancer/annuler sessions | Non | Oui | Non | Non |
| Lire le détail individuel | Oui | Oui | Non | Soi : score/statut seulement |
| Lire journal d'audit exhaustif | Oui | Non | Non | Non |
| Rééditer/corriger un certificat | Non | Oui | Non | Non |
| Approuver révocation/rétablissement | Oui | Demande | Non | Non |
| Vérifier certificats sur intranet | Oui | Oui | Selon droit réseau | Selon droit réseau |

Toute permission doit être **vérifiée dans Spring Security**, indépendamment du masquage des composants Angular. Les endpoints de lecture/export de banque avec corrigés sont particulièrement sensibles.

---

# 4. Gestion des utilisateurs, identité et authentification

## 4.1 Données utilisateur

Champs recommandés : identifiant interne UUID, rôle, nom, prénom, `nni` (obligatoire seulement pour Candidat, chaîne de 10 chiffres), date/lieu de naissance facultatifs selon formulaire historique, `phone` (optionnel mais 8 chiffres si saisi), email optionnel et **non utilisé pour l'envoi**, langue d'interface, état du compte, dates de création/modification, provenance, auteur de l'action. Les champs non obligatoires restent modifiables sans altérer l'historique d'examen.

**Validation NNI :** `^[0-9]{10}$`, index unique MySQL sur les candidats (ou clé unique partielle implémentée proprement). Une tentative de création d'un NNI existant conduit à une consultation du compte existant, jamais à un second Candidat.  
**Validation téléphone :** `nullable`, sinon `^[2347][0-9]{7}$` et `VARCHAR(8)` ; ne pas confondre 8 chiffres exacts avec « au plus 8 » de la première formulation.

## 4.2 Authentification et cycle de vie

- Le NNI constitue le **nom d'utilisateur** du Candidat, mais **pas** son secret d'authentification.
- Le Manager **définit** le mot de passe à la création ou réactivation. Le serveur vérifie une politique minimale de robustesse ; stockage **Argon2id ou BCrypt** avec sel. Aucun mot de passe en clair dans la base, l'API de lecture, les logs ou les exports.
- La fiche d'identifiants ne peut afficher le mot de passe qu'au moment de sa définition, sans possibilité de le relire après ; le Manager peut le réinitialiser.
- À **5 tentatives incorrectes**, verrouillage du compte. Déverrouillage : Manager pour Expert/Candidat ; Administrateur pour Manager ; prestataire autorisé selon procédure hors application pour l'unique Administrateur.
- Une nouvelle connexion d'un Candidat invalide immédiatement son autre session authentifiée et remplace son appareil courant. Les données et permissions de l'examen restent enregistrées dans MySQL ; le délai n'est pas prolongé.
- Compte désactivé après chaque passage ; toute réactivation pour un nouvel examen nécessite une action explicite du Manager et la définition obligatoire d'un nouveau mot de passe.
- L'accès post-examen à résultat/certificat est distinct du droit de lancer un nouvel examen : jeton/scope de consultation limité à un candidat et à une tentative, durée courte définie côté serveur, invalidable, sans divulgation des réponses correctes.

## 4.3 Gestion des sessions d'authentification

Préférer **sessions serveur** et cookie `HttpOnly` + `SameSite` adapté, expiration et invalidation serveur, protection CSRF si cookies, et anti-fixation de session. Sur OVHcloud HTTPS, cookie `Secure` obligatoire. Pour la production HTTP LAN expressément demandée, configurer un profil distinct sans prétendre que le transport est protégé ; aucune mesure applicative ne remplace HTTPS. Pas de JWT persistant dans `localStorage` ; contrôle serveur des permissions et du compte à chaque opération sensible.

---

# 5. Référentiels pédagogiques et import Excel

## 5.1 Niveaux et catégories

Niveaux : **Débutant / Intermédiaire / Avancé**, indépendants. Catégories bilingues identifiées par code métier unique, nom et description FR/AR, statut actif/archivé et histoire des modifications. La présentation de novembre 2020 évoque environ 500 questions et plusieurs catégories ; les noms incomplets ne doivent **pas** être inventés. Leur liste réelle vient uniquement de l'import ARMP.

## 5.2 Modèle de question et de réponse

Une question est une entité métier `question` stable avec une ou plusieurs `question_version` immuables. Chaque version approuvée possède exactement : code, catégorie, niveau, question FR, question AR, **quatre options** avec codes A, B, C, D, textes FR et AR, un code de bonne réponse, référence réglementaire facultative, auteur, approbateur, horodatages et statut. Une modification crée une nouvelle version ; la version ancienne utilisée en session passée n'est jamais écrasée.

États proposés : `DRAFT → PENDING_APPROVAL → APPROVED → ARCHIVED`, ou `REJECTED → DRAFT` pour correction. **Aucune question non approuvée** ne peut entrer dans le tirage, même si elle est importée sans erreur. Les modifications d'une question approuvée créent une révision qui **repart en validation** ; l'ancienne version reste référencée dans les archives.

## 5.3 Importation Excel bilingue

Le pack contient `templates/modele_import_questions_ARMP.xlsx` avec les colonnes : `external_code`, `category_code`, `level`, `question_fr`, `question_ar`, `option_a_fr`, `option_a_ar`, `option_b_fr`, `option_b_ar`, `option_c_fr`, `option_c_ar`, `option_d_fr`, `option_d_ar`, `correct_option`, `reference_reglementaire`.

Workflow obligatoire : téléchargement du modèle, sélection `.xlsx`, lecture dans une zone temporaire, analyse et **prévisualisation** des lignes valides/invalides, validation explicite par le Manager/Expert habilité, import **des seules lignes valides**, synthèse finale avec nombres créés, ignorés et rejetés, puis téléchargement du rapport des erreurs (numéro de ligne, code, cause). Une ligne importée correctement est `DRAFT` ou `PENDING_APPROVAL`, **jamais automatiquement approuvée**. La présence des deux langues est obligatoire, mais l'application ne peut pas prouver mécaniquement leur équivalence sémantique : contrôle humain lors de l'approbation.

Validation : absence de cellule indispensable ; 4 options complètes en FR/AR ; un `correct_option` dans `{A,B,C,D}` ; longueur et Unicode valides ; code catégorie existant ou procédure de création explicite ; niveau valide ; limite de taille ; détection des doublons selon `external_code` et empreinte du texte ; neutralisation des formules Excel importées ; protection anti-zip-bomb ; transaction par lot et idempotence par clé d'import.

## 5.4 Archivage

L'archivage est logique. Les questions, catégories et modèles ayant été utilisés demeurent disponibles pour restituer un résultat historique, y compris si le contenu pédagogique évolue. Les données anciennes ne sont pas physiquement supprimées.

---

# 6. Modèles, répartition et tirage des questions

## 6.1 Modèles d'examen

Un modèle définit : titre/code, niveau unique, version, `question_count` (défaut **80**), `duration_minutes` (défaut **60**), `pass_threshold_percent` (défaut **75**), éligibilité catégories, statut, dates/auteurs, référentiel de règles. **Le Manager seul** crée/modifie et soumet ; **l'Administrateur seul** approuve/active. Les validations sont refusées si paramètres invalides. Toute modification d'un modèle actif le met **immédiatement inactif** et annule les sessions **programmées et en cours** qui lui sont rattachées, avec journalisation et non-consommation des tentatives annulées (A-44, A-51, A-84, C-03).

La demande de modification doit afficher au Manager une **confirmation explicite et non ambiguë** : « Cette modification désactivera le modèle et annulera immédiatement les sessions planifiées ou en cours utilisant ce modèle ». L'Administrateur devra approuver le nouveau contenu avant toute nouvelle programmation.

## 6.2 Tirage commun à la programmation

Le Manager choisit le modèle et les candidats, ainsi que date/heure ; à la **programmation**, le backend vérifie un modèle approuvé/actif et le stock total éligible et effectue **une seule sélection commune** de versions de questions par session. Ce tirage est figé (snapshot avec codes/version) et immuable ; une nouvelle session, même liée au même modèle, effectue un **nouveau tirage**. La programmation est interdite si la banque éligible globale ne contient pas au moins `question_count` questions distinctes.

L'éligibilité exige **même niveau**, catégorie autorisée, version `APPROVED`, toutes les traductions présentes, aucune archive/retrait, code distinct, disponibilité au moment du tirage. L'ensemble commun est un secret de session, jamais retourné au navigateur du Manager ou au candidat sous une forme divulguant les bonnes réponses.

## 6.3 Répartition proportionnelle et redistribution

Soit `N` questions demandées et `n_i` le nombre de versions de questions éligibles distinctes dans la catégorie `i`. Calculer un quota théorique `q_i = N × n_i / Σ(n_j)`. Appliquer la méthode du **plus fort reste** pour distribuer les entiers : partie entière d'abord, puis unités restantes par décimale décroissante (égalité tranchée par code catégorie croissant pour reproductibilité). Si un quota excède la capacité disponible, plafonner à cette capacité et redistribuer automatiquement le déficit aux catégories conservant du stock, sans duplication. Cette règle ne permet **jamais** de réduire N ; si `Σ(n_j) < N`, l'opération échoue avec message clair.

**Exemple de recette (illustratif et fictif) :** pour N=10 et trois catégories ayant 5, 10, 15 questions (total 30), quotas théoriques 1,67 ; 3,33 ; 5,00, allocation 2 ; 3 ; 5. Les quotas et la graine/métadonnées du tirage sont audités. Utiliser un générateur cryptographiquement sûr pour choisir les questions, pas `ORDER BY RAND()` massif en MySQL.

## 6.4 Équité et ordre individuel

Tous les candidats rattachés à la même session obtiennent **le même ensemble de `question_version_id`**, à l'exclusion de tout tirage personnalisé de fond. Pour chaque candidat, le serveur crée et persiste : un ordre aléatoire individuel des questions et une permutation indépendante des 4 `option_id`. L'association `option_id → is_correct` reste **invariante**, la traduction FR/AR change uniquement le texte affiché. Ces permutations ne sont jamais régénérées après reconnexion.

La langue de passage est choisie **avant** lancement et **verrouillée** pendant l'examen ; un même `question_version_id` possède sa présentation FR ou AR. Un test d'équité comparera les ensembles triés d'IDs de questions de chaque candidat d'une session.

---

# 7. Programmation, démarrage et déroulement des sessions

## 7.1 Programmation et gestion des inscriptions

Le Manager programme : modèle actif, date/heure prévues, durée dérivée du modèle, candidats et état de la session. Il peut inscrire un même candidat à plusieurs sessions **si les plages planifiées ne se chevauchent pas**. Les candidats admis par l'ARMP sont saisis directement sans workflow d'admissibilité interne ; aucun contrôle physique supplémentaire du NNI n'est imposé par l'application.

La disponibilité à l'initialisation est contrôlée dans une transaction. Les candidats non connectés au lancement restent admissibles seulement sur autorisation explicite ultérieure du Manager ; tout inscrit n'ayant **jamais commencé** à la clôture reçoit `ABSENT` et n'utilise pas de tentative.

## 7.2 Lancement collectif

Au moment souhaité, y compris **avant ou après l'heure prévue**, le Manager déclenche l'ouverture simultanée de la session. Le serveur enregistre `actual_started_at`, `actual_expires_at = actual_started_at + duration`, l'auteur et le motif si écart d'horaire. Le chronomètre est **commun et géré côté serveur**. Les candidats connectés et autorisés démarrent sur le signal du lancement et obtiennent les mêmes limites temporelles.

Un retardataire ou un inscrit initialement non connecté n'entre que si le Manager l'autorise individuellement ; sa durée utilisable vaut `max(0, actual_expires_at - now serveur)`. Il ne reçoit **jamais** une nouvelle durée individuelle complète. Il ne peut être autorisé après expiration. Si le lancement décalé crée un chevauchement avec une autre inscription d'un candidat, le Manager doit reprogrammer l'inscription affectée ; la première session peut continuer (A-86).

## 7.3 Passage côté Candidat

Tutoriel précédant le lancement ; sélection FR ou AR ; entrée dans l'examen uniquement après lancement et admission. L'écran, au plus près des références historiques, présente : numéro et texte de question, quatre choix, palette numérotée, marques « à revoir », état répondu/non répondu, progression, durée restante, boutons précédente/suivante/terminer. Navigation libre et réponses modifiables **avant clôture**, chaque changement sauvegardé côté serveur, réponse vide autorisée. Les boutons et les libellés sont utilisables en arabe RTL.

Le navigateur ne reçoit **jamais** `correct_option`, `is_correct`, scores avant fin, réponse d'un autre candidat, identifiants/signature d'administration. Un appel de sauvegarde est idempotent (clé de requête/contrôle de version) et renvoie accusé de prise en compte. Le client affiche une erreur claire si la réponse n'a pas été confirmée côté serveur.

## 7.4 Déconnexion, changement de poste et expiration

Les réponses enregistrées restent disponibles après reconnexion. Le temps **continue** durant toute déconnexion ; aucune prolongation automatique. Si un autre poste se connecte avec le même NNI, la première session est invalidée (A-62) ; l'examen reprend au même état et au même ordre. À l'expiration, le serveur clôture et corrige **automatiquement**, même si aucun navigateur ne reste ouvert, au moyen d'une tâche planifiée robuste et d'une finalisation transactionnelle idempotente.

## 7.5 Fin et notation

Une fin anticipée déclenche un dialogue de confirmation qui indique les questions restées vides. Après confirmation, le serveur fige la tentative, calcule `correct_count`, `answered_count`, `score_percent = 100 × correct_count / question_count`, sans pénalité ; réussite si `score_percent >= threshold_percent` **avant arrondi d'affichage**. Exemple 60/80 = 75 %, admis ; 59/80 = 73,75 %, ajourné. Résultat présenté comme `score_percent` et `ADMITTED/FAILED` seulement. Les corrections individuelles ne sont accessibles qu'au Manager et à l'Administrateur.

## 7.6 Absence, annulation et modification du modèle

- `ABSENT` : inscrit jamais entré, aucune tentative consommée.
- `CANCELLED` pour incident collectif déclaré par Manager : justification obligatoire, conservation des réponses/traces, aucune tentative consommée, nouvelle session avec tirage distinct.
- Modification d'un modèle actif : désactivation + annulation automatique des sessions programmées **et en cours**, tentatives affectées annulées/non consommées. Les opérations doivent être transactionnelles, avec événements d'audit et verrouillage évitant les doubles clôtures.
- **Point d'articulation :** un certificat éventuellement généré à la suite d'une soumission anticipée avant l'annulation collective ne doit pas rester faussement présenté comme pleinement valide. La politique technique de suspension automatique de vérification et de régularisation administrative est à tester avec l'ARMP ; elle est documentée dans `09-securite-risques.md` comme cas limite de réception sans contredire les pouvoirs de révocation de l'Administrateur.

## 7.7 Machine à états proposée

`SESSION : DRAFT -> SCHEDULED -> RUNNING -> COMPLETED`; issues alternatives `CANCELLED` (programmée ou en cours) et `RESCHEDULED` (nouvelle entité session liée à l'originale).  
`ENROLLMENT : REGISTERED -> PRESENT/ADMITTED_LATE -> IN_PROGRESS -> FINISHED`, ou `ABSENT/CANCELLED/RESCHEDULED`.  
`ATTEMPT : IN_PROGRESS -> SUBMITTED/EXPIRED -> GRADED`; ou `IN_PROGRESS -> CANCELLED` sans consommation ; une nouvelle tentative porte une nouvelle identité interne.  
`ACCOUNT : ACTIVE -> DISABLED_AFTER_EXAM -> REACTIVATED` (avec nouveau mot de passe).  
Les transitions critiques doivent être définies par table dans le backend, pas par conventions dispersées dans les contrôleurs.

---
# 8. Résultats, certificats et vérification

## 8.1 Résultats et consultation immédiate

Le résultat est produit côté serveur après fin anticipée ou expiration. Le candidat voit **uniquement** la note et le statut admis/ajourné, sans corrigé. Sa session de passage se termine et son compte est désactivé ; une **fenêtre de consultation limitée et traçable** lui permet néanmoins de voir le résultat et, s'il est admis, de télécharger immédiatement le certificat. Une personne non admise peut obtenir un justificatif de passage non assimilable au certificat, en cohérence avec D1, sous réserve de sa conformité graphique.

## 8.2 Certificat PDF institutionnel

Créer un PDF bilingue FR/AR inspiré de D3 : logo et entête institutionnelle, intitulé de certification, nom/prénom du titulaire, niveau, numéro unique, date, signature numérisée autorisée, QR de vérification. Le certificat n'a **aucune date d'expiration**. L'image de signature de D3 et les renseignements personnels de son titulaire ne sont pas des ressources utilisables : l'ARMP devra fournir les fichiers officiels autorisés pour la production. Les documents émis sur OVHcloud doivent afficher un filigrane visible **« TEST — NON VALABLE »**, avoir une numérotation de test distincte et ne pas être vérifiables dans le registre de production.

La signature est une **image numérisée**, pas une signature électronique cryptographique. Le cahier n'affirme pas qu'un PDF peut être techniquement rendu impossible à copier ; la vérification de son authenticité repose sur le numéro, le statut côté serveur et le QR.

## 8.3 Numérotation, stockage, réédition et corrections

Numérotation métier recommandée : `ARMP-YYYY-NNNNNN`, index unique MySQL ; compteur transactionnel par année (table `certificate_sequences`, verrou `SELECT FOR UPDATE`), sans réutilisation après révocation. La séquence de préproduction est isolée et clairement marquée comme test. Le document PDF est stocké hors du répertoire web public, servi par API après autorisation et conservé avec empreinte SHA-256, date d'émission, version et signataire.

Seul le Manager peut **rééditer**. Une correction administrative crée une **nouvelle version PDF sur le même numéro**, archive l'ancienne en statut `SUPERSEDED/REMPLACÉE`, et garde le détail des modifications et des auteurs. Seule la version courante est reconnue par la vérification. Chaque nouvelle réussite, y compris pour un même niveau et un même candidat, produit un **nouveau numéro** de certificat ; les anciennes réussites restent valables sauf révocation indépendante.

## 8.4 Révocation / rétablissement

Le Manager soumet une demande justifiée ; l'Administrateur approuve ou rejette. Après approbation, certificat `REVOKED` ; une demande motivée du Manager peut conduire à sa remise en vigueur par l'Administrateur. Chaque décision est horodatée, signée au sens applicatif (identité de l'acteur), historisée et non effaçable. Le certificat n'est ni supprimé ni numéroté de nouveau. Les versions documentaires remplacées restent archivées, distinctes du statut juridique/métier du numéro.

## 8.5 Vérification intranet

Deux méthodes : scan du QR **ou** recherche manuelle par numéro. La page de vérification ne doit être accessible que depuis le réseau ARMP en production et exposer exclusivement : **authenticité, nom, niveau, date, statut**. Ne pas exposer NNI, téléphone, date de naissance, score, réponses, identifiant utilisateur. Les QR incluent une URL interne et une référence non devinable ou un jeton signé vérifiable côté serveur ; ne pas incorporer des informations sensibles en clair. Pour OVHcloud, seules les pièces fictives de test sont consultables, sous accès limité.

---

# 9. Reporting, tableaux de bord et exports

## 9.1 Indicateurs

Écran Manager : sessions programmées/en cours/clôturées/annulées, inscriptions, absences, participations, taux de réussite global et par niveau/session/période, durée moyenne de passage, fréquence de sélection des questions, répartition par catégories, activité de rédaction et d'approbation des Experts, certificats délivrés/révoqués, suivi des importations et erreurs. Écran Administrateur : synthèse des mêmes indicateurs pertinents, modèles en attente d'approbation, demandes de révocation et incidents. Écran Expert : banque/révisions/statistiques pédagogiques **agrégées** seulement.

## 9.2 Filtres et exports

Filtres combinables : dates, sessions, modèles, niveaux, catégories, statut, utilisateur responsable. Exports **Excel/PDF** avec date de génération, filtres appliqués et rôle de l'auteur, colonnes cohérentes avec les droits de l'utilisateur. Les exports de résultats détaillés sont réservés Manager et Administrateur ; aucune API d'export ne doit contourner les permissions. Dans les exports ouverts via un tableur, prévenir l'injection de formules et l'exposition de secrets. Prévoir pagination côté serveur et index SQL adaptés.

---

# 10. Exigences d'interface et de charte ARMP

## 10.1 Ligne graphique

Reproduire les **écrans historiques au plus près**, non un changement d'identité complet. Conserver la présence du logo circulaire ARMP, les dominantes **vert / jaune** observées dans la page de connexion et la bannière de l'examen, les surfaces claires, boutons verts et accents jaunes, ainsi que l'organisation en espace Manager/Expert/Candidat/Administrateur. Le bleu d'en-tête dans le guide doit être traité comme un élément du guide papier, pas une obligation pour toutes les interfaces. Les couleurs précises doivent être **échantillonnées puis validées** sur les éléments sources, pas présentées comme un manuel officiel ARMP.

Palette initiale **indicative à valider** : vert principal `#159447`, vert sombre `#087B3D`, jaune `#F5D631`, fond `#F7F9FA`, blanc `#FFFFFF`, texte `#24313C`, rouge erreur `#C53935`. Regrouper les valeurs dans des design tokens Angular/CSS, sans multiplication de couleurs codées en dur.

## 10.2 Références de maquettes

- Connexion : référence D2 diapositive 3 : **dégradé horizontal vert → jaune**, logo au-dessus du panneau central clair, champs identifiant/mot de passe, bouton Se connecter vert.
- Dashboard Manager : D1 pages 4 à 8 : navigation latérale, statistiques de réussites, activité des Experts, gestion utilisateurs, résultats et archives.
- Banque de questions et création FR/AR : D1 pages 9 à 13 : tableaux filtrables, formulaires bilingues, quatre choix et option correcte, ajout unique ou import multiple.
- Tutoriel et examen : D1 pages 14 à 17 : bandeau vert-jaune, palette numérotée, compteur, indication de l'état des questions et fin de passage.
- Administrateur : D1 pages 18-19 : comptes Managers et activation des modèles.
- Certificat : D3 : composition bilingue, logo et emplacements de mentions/signature à reproduire avec de **fausses identités** dans les aperçus.

## 10.3 Responsive et accessibilité

Interface pleinement responsive ordinateur, tablette et smartphone, avec adaptation de la palette des questions en mode compact ; pas de défilement horizontal obligatoire sur les formulaires. Prise en charge complète `dir=rtl` pour arabe, alignements et ordre d'interaction. Libellés explicites, états de focus visibles, navigation clavier, contraste, messages d'erreur lisibles, boutons toujours accessibles, aucune dépendance à la couleur seule pour représenter « répondu / à revoir ». Le choix de langue de l'interface n'autorise **pas** la modification de la langue de passage après début de tentative (A-72).

## 10.4 Pages à livrer

| Espace | Écrans minimum |
|---|---|
| Public interne | Connexion, résultat de vérification par QR/numéro (sur intranet), erreurs d'accès |
| Administrateur | Dashboard, Managers, approbation/activation de modèles, demande de révocation/rétablissement, signature, audit |
| Manager | Dashboard, Experts, Candidats, modèle création/édition, sessions/calendrier, inscriptions, retardataires, lancement, résultats détaillés, certificats, import/reporting, archives |
| Expert | Dashboard pédagogique, catégories, banque de questions, création/édition bilingue, import/prévisualisation, historique/approbations |
| Candidat | Connexion, tutoriel, choix de langue, attente de lancement, examen avec chronomètre/palette, confirmation de soumission, résultat, téléchargement immédiat |

---

# 11. Architecture logicielle et structuration du dépôt

## 11.1 Principes

Adopter un **monolithe modulaire** Spring Boot, un frontend Angular modulaire et une seule base MySQL. Éviter des microservices non justifiés. **Clean Architecture / ports-adapters** pragmatique ou architecture hexagonale par fonctionnalités, frontières de modules explicitement codées, interdiction de dépendances cycliques, séparation contrôleurs HTTP / services applicatifs / domaine / persistance. DTO d'API distincts des entités JPA, mappers explicites (MapStruct si adapté), gestion centralisée des exceptions, validation Bean Validation et transactionnalité explicite.

Frontend Angular : composants standalone, TypeScript strict, routing lazy, `features/` par domaine, `core/` singleton et `shared/` pour composants réellement génériques ; formulaires réactifs typés, RxJS correctement géré ; signaux uniquement là où utiles ; guards UX, interceptors, client API typé, internationalisation FR/AR, design tokens. Éviter l'accès direct depuis le composant à du JSON HTTP sans couche service.

## 11.2 Organisation cible

```text
armp-certification/
├── AGENTS.md
├── README.md
├── frontend/
│   └── src/app/
│       ├── core/{auth,http,i18n,layout,guards}
│       ├── shared/{ui,forms,utils}
│       └── features/{admin,manager,expert,candidate,certificates,public-verification}
├── backend/
│   └── src/main/java/mr/armp/certification/
│       ├── identity/{api,application,domain,infrastructure}
│       ├── questionbank/{api,application,domain,infrastructure}
│       ├── examtemplates/{api,application,domain,infrastructure}
│       ├── sessions/{api,application,domain,infrastructure}
│       ├── attempts/{api,application,domain,infrastructure}
│       ├── certificates/{api,application,domain,infrastructure}
│       ├── reporting/{api,application,domain,infrastructure}
│       ├── audit/{api,application,domain,infrastructure}
│       └── common/{security,errors,config}
│   └── src/main/resources/db/migration/
├── deploy/{docker,nginx,env,scripts}/
├── api/openapi.yaml
├── docs/
└── tests/{e2e,integration,acceptance}
```

Tous les dossiers ne doivent pas être créés vides en masse : implémenter module par module tout en respectant cette frontière. Pas de « GodService » ; pas de logique métier dans les contrôleurs ou composants Angular.

## 11.3 Stack et dépendances

- Angular : version **stable maintenue au moment du lancement** compatible avec TypeScript/Node vérifiés, strict mode, Angular Router et tests adaptés.
- Spring Boot : version stable maintenue compatible avec la version LTS de Java choisie (version vérifiée dans `docs/ADR-versions.md` au début du projet) ; Spring Web, Security, Validation, JPA, Actuator, Flyway et MySQL Connector/J.
- MySQL : branche maintenue avec support, jeu de caractères `utf8mb4` et collation compatible FR/AR ; moteur InnoDB.
- PDF : bibliothèque autorisée, police Unicode prenant correctement en charge arabe et ligatures ; stocker uniquement les fichiers de police utilisés sous licence compatible, sans intégrer de polices privées non distribuables.
- Tests : backend JUnit 5, Mockito si pertinent, Testcontainers MySQL ; frontend tests composants/services et Playwright E2E.
- Infrastructure : multi-stage builds Docker, images avec tags/digests contrôlés, Docker Compose profils distincts `ovhcloud`/`armp`, Nginx reverse proxy, migrations automatisées contrôlées.

**Règle de version :** ne pas figer dans le cahier une compatibilité supposée sans vérification ; documenter et verrouiller versions exactes dans le dépôt lors de l'étape 0 de Codex.

---

# 12. Modèle de données MySQL et contraintes

## 12.1 Entités principales

| Table proposée | Clés et informations essentielles | Contraintes d'intégrité |
|---|---|---|
| `users` | UUID, type, status, username, password_hash, names, contact, locked_at, failed_attempts | `username` unique ; un seul ADMIN garanti par contrainte/trigger et contrôles transactionnels |
| `candidates` | user_id, nni, birth_date/place, language | `nni CHAR/VARCHAR(10) UNIQUE`, CHECK/validation 10 chiffres |
| `categories` / `category_translations` | code, status, FR/AR | code unique, FR/AR requis en publication |
| `questions` / `question_versions` | code, category, level, version_no, approved_by, approved_at, status | (question_id, version_no) unique ; versions historiques immuables |
| `question_options` / `option_translations` | question_version_id, code A/B/C/D, is_correct, texte FR/AR | 4 options, 1 correcte, unicité code par version |
| `exam_templates` / `exam_template_versions` | creator_id, level, duration, count, threshold, status | version et statut approuvé, snapshot stable |
| `exam_sessions` | model_version_id, scheduled_at, actual_started_at, expires_at, status, draw_timestamp | références immuables à la version modèle et au tirage |
| `session_questions` | session_id, question_version_id, draw_rank | pas de doublon par session |
| `enrollments` | session_id, candidate_id, status, late_admitted_by | unique(session,candidate) ; contrôle de chevauchement applicatif transactionnel |
| `attempts` | enrollment_id, candidate_id, status, language, submitted_at, score | une tentative active max ; statut terminal unique, scores calculés côté serveur |
| `attempt_questions` | attempt_id, question_version_id, display_order, option_order_json | ordre unique par candidat, persistant |
| `answers` | attempt_id, question_version_id, selected_option_code, revision, answered_at | upsert idempotent, option A/B/C/D autorisée |
| `certificates` / `certificate_versions` | number, attempt_id, status, version_no, pdf_path, sha256 | numéro unique ; une version courante ; anciennes conservées |
| `certificate_requests` | certificate_id, type, reason, requester, approver, status | workflow Manager → ADMIN pour révocation/rétablissement |
| `certificate_sequences` | year, next_value | génération transactionnelle et unique |
| `imports` / `import_rows` | file hash, row, error codes, status, initiator | récapitulatif des lignes valides et invalides |
| `audit_events` | actor, action, target, timestamp, old/new masked, request_id | append-only, permanent, ADMIN lecture seulement |
| `backup_runs` | started_at, status, file, checksum | 7 dernières sauvegardes réussies suivant politique établie |

La granularité exacte des schémas est documentée dans `04-modele-de-donnees.md`. Prévoir `created_at`, `updated_at`, `version` (optimistic locking) selon le cycle, références étrangères, index sur recherches NNI/session/statut, et aucun secret en clair. Les contraintes multi-lignes (exactement quatre options) sont validées en transaction côté domaine et par tests, non par simple formulaire Angular.

## 12.2 Transactions et cohérence concurrente

- Programmation + tirage commun atomiques, rollback si insuffisance de stock ou erreur d'import.
- Lancement de session idempotent ; un seul déclenchement effectif et `actual_started_at` serveur unique.
- Enregistrement d'une réponse concurrente et soumission : contrôle de version / verrouillage de tentative ; toute écriture après expiration rejetée.
- Annulation du modèle et des sessions : opération transactionnelle avec verrouillage des modèles/sessions, archivage de toutes les tentatives, non-consommation des tentatives annulées ; aucun examen encore accessible.
- Génération du numéro de certificat concurrente : verrouillage du compteur annuel et contrainte unique.
- Restauration / import : ne jamais déclencher des doubles insertions silencieuses ; clés techniques immuables et migrations versionnées.

---

# 13. Contrat API et normes d'échange

## 13.1 Conventions

API REST versionnée `/api/v1`, JSON UTF-8, dates ISO 8601, codes d'erreur stables et localisables côté Angular. Erreurs structurées inspirées de RFC 9457 (`type`, `title`, `status`, `detail`, `instance`, `code`, `traceId`), aucune stack trace vers le navigateur. Pagination `{items,page,size,totalItems}`, validation 400/422 selon convention documentée, conflit 409, accès 401/403. Spécification OpenAPI versionnée et générée ou tenue synchronisée avec le code.

## 13.2 Endpoints principaux — exemples de ressources

| Groupe | Opérations attendues |
|---|---|
| Authentification | `POST /auth/login`, `/auth/logout`, `/auth/renew`, `GET /auth/me`, gestion déverrouillages autorisés |
| Utilisateurs | `GET/POST /users`, `GET/PATCH /users/{id}`, activer/désactiver/réactiver/réinitialiser mot de passe |
| Catégories / questions | CRUD contrôlé, soumission, approbation/rejet, versions, import Excel `preview/commit/report` |
| Modèles | créer/versionner, soumettre, approuver, activer, désactiver, modifier avec cascade d'annulation |
| Sessions | planifier, consulter, inscrire, démarrer, admettre retardataire, annuler/reprogrammer, progression |
| Tentatives | consulter propre tentative, sauvegarder réponse, soumettre, lire score/statut, récupérer certificat immédiat |
| Résultats | listes filtrées, détails réservés Manager/ADMIN, exports |
| Certificats | télécharger, rééditer, corriger, demander révocation/rétablissement, approuver et vérifier |
| Reporting | statistiques agrégées, filtres et exports Excel/PDF |
| Audit | consultation et export par ADMIN seul, filtres/traçabilité |
| Exploitation | `/actuator/health` protégé, healthchecks Compose, métriques internes |

Le pack contient `api/openapi.yaml` et `docs/05-contrat-api.md` : ils servent de contrat initial, à compléter et maintenir durant le développement. Ne jamais exposer la bonne réponse via endpoint Candidat ni afficher l'intégralité des questions avant le déclenchement de l'examen.

---

# 14. Sécurité, confidentialité et risques acceptés

## 14.1 Mesures obligatoires indépendantes des choix d'infrastructure

Contrôle d'accès sur chaque endpoint et objet ; protection contre injections SQL et XSS ; paramètres SQL préparés via ORM ; validation multipart ; limitation de taille des importations ; anti-CSRF selon mode d'authentification ; sessions sûres ; protection contre enumeration du NNI ; verrouillage après cinq échecs ; hachage fort des mots de passe ; signature et fichiers PDFs privés ; audit append-only ; horloge serveur synchronisée ; séparation préproduction/production ; images Docker mises à jour selon procédure ; pas d'interface MySQL exposée sur Internet ; pas de secrets dans Git.

## 14.2 Préproduction OVHcloud — questions réelles, utilisateurs fictifs

L'instance de recette **est accessible via Internet**, en **HTTPS obligatoire**. Son accès est limité aux testeurs habilités (contrôles d'identité, firewall, allowlist/VPN si disponible, limitation des tentatives et MFA optionnelle pour comptes privilégiés). La banque de questions et les bonnes réponses **sont réelles et confidentielles** ; les autres identités (y compris Administrateur, Manager, Experts, Candidats, NNI, téléphones, dates et certificats) sont **fictives**. Un certificat de recette doit afficher « TEST — NON VALABLE » et ne doit jamais être reconnu comme certificat de production. Aucun compte, hash de mot de passe, journal de session fictive ou numéro de certificat test ne doit être migré automatiquement vers la production.

## 14.3 Production LAN ARMP — HTTP demandé

L'ARMP a choisi **HTTP non chiffré exclusivement sur LAN** (A-76), à l'encontre de la recommandation usuelle HTTPS. L'implémentation doit respecter ce choix **sans le présenter comme sûr** : des mots de passe et des cookies peuvent être interceptés sur le réseau local. Mesures minimales : isolement de VLAN/segment, ACL/pare-feu, accès limité aux postes autorisés, aucun port applicatif ouvert sur Internet, protection du réseau Wi-Fi, surveillance de l'accès et procédure de migration future vers HTTPS. Ce risque doit figurer dans une fiche d'acceptation par les responsables ARMP.

## 14.4 Sauvegardes : risque accepté

Une sauvegarde automatique complète **chaque jour**, conservant **les sept dernières copies**, sur **le serveur Ubuntu lui-même** ; fichiers non chiffrés mais protégés par permissions POSIX strictes administrateurs système. Cette configuration expose à une perte simultanée des originaux et des sauvegardes en cas de panne/corruption/compromission du serveur. Il est fortement recommandé de prévoir ultérieurement une copie hors serveur, chiffrée, ainsi que des tests de restauration périodiques. Le cahier **ne modifie pas** les décisions A-68, A-79, A-81 ; il consigne le risque et la mesure de limitation effectivement disponible.

## 14.5 Audits, traces et rétention

Journal d'audit métier détaillé, consultable **uniquement par ADMIN** dans l'application ; les administrateurs systèmes disposent des accès techniques nécessaires au serveur, qui doivent être tracés séparément. Journaliser qui, quoi, quand, objet, résultat, code/raison, IP ou identifiant de poste selon politique interne, identifiant de corrélation ; masquage des secrets, NNI partiel dans les logs, et aucune bonne réponse ou mot de passe en clair. Conservation permanente des audits/résultats ; la rotation de sept sauvegardes n'est pas une règle de suppression des données primaires.

---

# 15. Déploiement, migration OVHcloud vers Ubuntu et exploitation

## 15.1 Environnement 1 — OVHcloud recette

Instance OVHcloud Linux avec Docker Engine + Docker Compose, Nginx reverse proxy HTTPS (certificat valide et renouvellement supervisé), frontend Angular servi en statique, backend Spring Boot non publié directement, MySQL non exposé publiquement, volumes persistants et sauvegardes d'environnement. Variables d'environnement dédiées, secrets propres à la recette, mécanisme de démarrage de l'unique Administrateur **fictif**. Filigranes visibles sur tout PDF. Des tests E2E reproduisent les 89 arbitrages sans recours à des données personnelles réelles.

## 15.2 Environnement 2 — Production ARMP Ubuntu local

Serveur Ubuntu local ARMP avec Docker Compose, volumes MySQL/PDF/signatures, Nginx HTTP LAN suivant choix ARMP, pare-feu restrictif et accès depuis postes internes uniquement. À l'initialisation : créer un compte ADMIN officiel unique via procédure de bootstrap sécurisée, fournir officiellement une nouvelle signature autorisée, importer les questions réelles via Excel et créer les vrais utilisateurs/NNI **directement dans le nouvel environnement**. Aucun compte de test ne doit devenir un compte officiel.

## 15.3 Transfert et recette de mise en production

1. Geler une version de code validée, les migrations SQL, images et valeurs de configuration spécifiques à chaque environnement.
2. Sauvegarder séparément la banque réelle de questions et le contenu pédagogique approuvé ; contrôler autorisations et traces d'export.
3. Installer la même version logique des services sur Ubuntu ARMP, en configuration LAN ; initialiser le schéma MySQL via Flyway.
4. Importer seulement **les questions approuvées nécessaires** par processus contrôlé ou transfert chiffré/restauration sélective de données pédagogiques ; **exclure** les faux comptes, candidats, résultats, certificats et identifiants de recette.
5. Charger signature et logo officiels validés ; activer premier ADMIN de production ; mettre en place cron/Compose des sauvegardes quotidiennes.
6. Exécuter smoke tests (accès, connexion, import, création modèle, approbation, session, FR/AR, certificat, vérification, audit, backup).
7. Valider procès-verbal de recette et de bascule ; désactiver ou purger l'environnement OVHcloud selon politique convenue sans exporter ses données fictives.

Des instructions sont fournies dans `07-deploiement-et-migration.md`, `11-backup-restore.md` et les modèles `deploy/*`. Ces modèles sont **des exemples de configuration à compléter et durcir** par Codex avant un déploiement réel, pas une application déjà opérationnelle.

## 15.4 Exploitation et disponibilité

Mises à jour uniquement hors sessions actives, sauf urgence de sécurité (A-80) ; une opération d'urgence doit consigner les sessions interrompues, justifier toute annulation et appliquer le workflow d'absence de consommation des tentatives. Prévoir healthchecks, journaux de conteneurs, rotation des logs techniques, redémarrage automatique, politique de stockage/occupation disque, contrôles de sauvegarde et manuel de restauration. A-81 limite les tests de restauration aux incidents ou migrations, choix à tracer dans le registre des risques.

---

# 16. Exigences non fonctionnelles et qualité

## 16.1 Performance et capacité

La taille nominale initiale de la salle d'examen historique ne constitue pas un plafond logiciel. Dimensionner sur un objectif de charge à confirmer avec l'ARMP ; hypothèse technique de test **30 candidats simultanés** et montée par configuration, non engagement métier. Tester la sauvegarde de réponses, le lancement collectif, les soumissions à expiration et les exports avec charge concurrente. Objectif de recette suggéré : 95e percentile d'une sauvegarde de réponse inférieur à 800 ms sur LAN sain, hors interruptions ; mesure instrumentée et ajustable selon matériel ARMP.

## 16.2 Résilience

- La base est la seule source de vérité pour tentatives, ordre des questions/options et horloge de session.
- Aucune perte d'une réponse **confirmée par le serveur** lors d'un rafraîchissement ou changement de poste.
- Les transitions concurrentes (fin, annulation, expiration, modifications) sont idempotentes, transactionnelles et testées.
- Une panne du navigateur n'interrompt pas le délai ; une panne serveur n'entraîne pas l'invention de temps supplémentaire.

## 16.3 Qualité du code et revue

Formatage et lint frontend/backend, TypeScript strict, règles d'architecture testables, absence de code mort/duplicata, chemins d'erreur contrôlés, secrets exclusivement en configuration, DTO typés, OpenAPI versionnée, revues par lots cohérents. Proposer au minimum **80 % de couverture** sur services métier critiques (tirage, score, transitions et certificats) comme objectif technique, sans sacrifier des cas difficiles à un pourcentage. Écrire tests intégration sur MySQL réel via Testcontainers et E2E multilingues via Playwright.

## 16.4 Accessibilité et internationalisation

Tests FR/AR complets, RTL, polices disponibles à l'exécution et dans les PDF, labels accessibles et messages d'erreur compréhensibles. Les choix visuels historiques doivent rester reconnaissables sur mobile sans porter atteinte à la lisibilité.

---

# 17. Plan de réalisation imposé à Codex

| Phase | Livraison attendue | Gate de validation |
|---|---|---|
| P0 | ADR versions, environnement dev, Docker Compose local, skeleton Angular/Spring Boot, conventions Git, OpenAPI base | Lancement reproductible + healthcheck + migrations |
| P1 | Identité, RBAC, compte ADMIN unique, NNI/téléphone, verrouillage, sessions de connexion | Tests d'autorisation et de validation ; 5 échecs |
| P2 | Catégories, niveaux, questions bilingues/versionnement, approbation, import Excel partiel | Import 195 valides/5 rejetées ; aucune non approuvée éligible |
| P3 | Modèles Manager/ADMIN, tirage à programmation, calcul proportionalité, inscriptions | Même tirage par session, renouvelé par nouvelle session, stock global bloquant |
| P4 | Déclenchement collectif, retardataires, réponses persistantes, chronomètre, langue et ordre individuels | FR/AR équitable, changement poste, soumission expiration, absence |
| P5 | Score, résultat, téléchargement post-fin, PDF signé, QR interne, versionnement/révocation | PDF TEST distinct, numérotation unique, workflow ADMIN |
| P6 | Reporting, exports, archives et journal d'audit ADMIN seulement | Vérifications RBAC exports et audit exhaustif |
| P7 | Recette OVHcloud HTTPS avec question réelle seule, puis procédure ARMP LAN | PV de tests, risques acceptés, documentation migration et restauration |

Chaque phase : implémentation réelle, tests unitaires + intégration, mise à jour docs/OpenAPI, description des fichiers modifiés et démonstration des scénarios d'acceptation. **Ne pas coder l'intégralité en une seule génération**. Ne pas faire semblant d'avoir réalisé un test qui n'a pas été exécuté.

---

# 18. Critères d'acceptation et scénarios prioritaires

Les scénarios détaillés figurent dans `06-cas-recette.md` et `tests/acceptance.feature`. Les cas prioritaires ci-dessous sont obligatoires pour toute recette de bout en bout :

| ID | Scénario | Critère de succès |
|---|---|---|
| REC-01 | NNI avec 9/11 chiffres, lettre, doublon | Refus 400/422 ; NNI exact 10 et unique accepté |
| REC-02 | Téléphone vide, 8 chiffres préfixe 2/3/4/7, autre préfixe | Vide accepté ; préfixe valide accepté ; autres rejetés |
| REC-03 | Question FR/AR et ses 4 options, import 195/200 | 195 importées en attente approbation, 5 rejetées, rapport précis |
| REC-04 | Question non approuvée | Jamais sélectionnée dans une session |
| REC-05 | Session 80 questions, réserve 65 | Programmation bloquée, aucune duplication/réduction |
| REC-06 | 2 candidats FR/AR de même session | Même ensemble de question_version_id ; ordre de questions et options propres à chacun |
| REC-07 | Deux sessions du même modèle | Tirages communs distincts, figés dès chaque programmation |
| REC-08 | Retardataire autorisé à T+10 | Temps restant = 50 min pour session de 60 min ; pas de redémarrage |
| REC-09 | Perte de connexion après réponse confirmée | Réponse conservée et chronomètre continu |
| REC-10 | Déconnexion/reconnexion sur nouveau poste | Ancienne session invalidée ; ordre/questions/réponses inchangés |
| REC-11 | 60/80 ; 59/80 au seuil 75 % | Respectivement ADMIS et AJOURNÉ ; aucun arrondi préalable |
| REC-12 | Expiration avec navigateur fermé | Auto-soumission et correction idempotente |
| REC-13 | Candidat absent | Statut ABSENT, aucune tentative consommée |
| REC-14 | Incident collectif | Annulation Manager motivée, traces conservées, nouvelle session et nouveau tirage |
| REC-15 | Modification modèle actif avec session RUNNING | Modèle inactif, sessions dont RUNNING annulées, tentatives non consommées |
| REC-16 | PDF après réussite et compte désactivé | Accès immédiat via consultation limitée, pas de correction exposée |
| REC-17 | Correction nom du certificat | Même numéro, PDF version 2, version 1 REMPLACÉE |
| REC-18 | Révocation/rétablissement | Manager demande, ADMIN approuve, QR reflète statut courant |
| REC-19 | Compte candidat : 5 erreurs puis réactivation | Blocage après 5, déverrouillage Manager, nouveau mot de passe obligatoire |
| REC-20 | Expert consulte le résultat individuel ou audit | Réponse 403 ; Manager accède résultats, seul ADMIN accède audit |
| REC-21 | Préproduction OVHcloud | HTTPS valide, utilisateurs fictifs, certificat « TEST — NON VALABLE », vraies questions confidentielles |
| REC-22 | Déploiement Ubuntu production | Accessible seulement depuis LAN ; MySQL non publié ; 7 sauvegardes quotidiennes et composants restaurables |

---

# 19. Livrables et responsabilités

## 19.1 Livrables de développement

Code frontend et backend ; Dockerfiles multi-stage ; `compose.yaml` de production et recette, exemples `.env` sans secrets ; schémas Flyway ; documentation OpenAPI ; tests automatisés ; jeu de test fictif ; modèle Excel bilingue ; outils d'import et d'export ; PDF de certificat test et moteur d'émission ; guide d'installation et de sauvegarde ; manuel utilisateur par rôle ; guide de migration OVHcloud → Ubuntu ARMP ; procédure de récupération ADMIN ; registre de décisions et risques ; PV de recette.

## 19.2 Responsabilités ARMP

Fournir la **banque réelle de questions/réponses FR/AR**, l'autorisation de traitement sur OVHcloud, la signature numérisée officielle et le logo haute définition autorisé, la liste des utilisateurs réels uniquement pour la production, les caractéristiques du serveur Ubuntu, le plan réseau LAN, le mode de distribution des identifiants imprimés et le signataire des validations métier et de sécurité. La disponibilité d'un vrai certificat HTTPS pour OVHcloud relève de la configuration de cet environnement.

## 19.3 Réserves de mise en production

Les risques de **HTTP non chiffré** sur LAN, de **sauvegardes non chiffrées limitées au même serveur**, et de **restauration non testée périodiquement** sont explicitement documentés ; ils demandent une acceptation par l'autorité compétente de l'ARMP. La conformité à une loi particulière de protection des données ou de certification ne peut être affirmée sans validation juridique/institutionnelle. Les décisions métier sont clôturées, mais leur mise en production reste conditionnée aux tests, à la fourniture des actifs officiels et aux validations de sécurité.

---

# 20. Annexes et hiérarchie des fichiers du pack

Le pack Codex contient le présent document en Markdown et en Word/PDF, le registre exhaustif des 89 arbitrages avec trois clarifications, les matrices RBAC, la conception MySQL, les API, les scénarios de recette, la stratégie OVHcloud/Ubuntu, la charte graphique, les risques, les diagrammes Mermaid et un modèle `.xlsx` de questions fictives. Les références graphiques proviennent des documents fournis ; elles ne constituent pas une charte institutionnelle ARMP homologuée.

**Ordre de lecture Codex :** `README_LIRE_EN_PREMIER.md` → `AGENTS.md` → `PROMPT_CODEX_DEMARRAGE.md` → `docs/02-registre-arbitrages.md` → ce cahier → autres spécifications. Si un diagramme ou exemple de configuration diverge, le registre d'arbitrages et le présent cahier font foi.


---

# ANNEXE A — REGISTRE EXHAUSTIF DES ARBITRAGES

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
