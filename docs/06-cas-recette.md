# Plan de recette fonctionnelle et de sécurité

Toutes les règles A-01…A-89 doivent être reliées à au moins un test de recette (matrice complète à générer et maintenir par Codex dans `tests/traceability.csv`). Les scénarios ci-dessous sont les minimums incontournables ; le Gherkin exécutable de départ est dans `tests/acceptance.feature`.

## Jeux de données

- **OVHcloud :** banque de questions ARMP réelle fournie **hors Git** ; comptes administrateur/manager/expert/candidat fictifs, NNI fictifs au format 10 chiffres. Aucune donnée personnelle réelle ; certificats avec mention **TEST — NON VALABLE**.
- **Simulations isolées :** générer des questions *fictives* distinctes pour tests du moteur (niveaux/catégories), en empêchant leur confusion avec la banque ARMP réelle.
- Matrice langues : même session, deux Candidats FR et AR ; comparer `set(questionVersionIds)` strictement identique, ordre différent/persistant ; jamais d'indice de bonne réponse dans les réponses JSON.

## Scénarios détaillés

| ID | Préconditions | Actions | Résultat attendu |
|---|---|---|---|
| T01 | NNI `123456789` / `12345678901` / `abcdefghij` | Créer candidat | Refus ; exactement 10 chiffres requis |
| T02 | NNI déjà attribué | Créer second candidat | Conflit + lien vers compte existant |
| T03 | Numéro absent puis `21234567`, `61234567`, `7123456` | Valider formulaire | Absent OK, `21234567` OK, autres refusés |
| T04 | 200 lignes Excel, 5 invalides | Prévisualiser puis confirmer | 195 entrées en attente, rapport de 5 rejets |
| T05 | Question créée par Expert | Programmer session avant approbation | Question exclue |
| T06 | Modèle 80Q et banque 65Q | Programmer | 409, aucun tirage dupliqué |
| T07 | Catégories stock 5/10/15, N=10 | Programmer | Quotas 2/3/5, ensemble unique |
| T08 | Session programmée avec N=80 | Programmer seconde du même modèle | Deux tirages distincts (non garantie absolue de non-identité aléatoire si pool = N ; comparer opération de tirage, pas imposer résultat différent impossible) |
| T09 | FR et AR dans même session | Lancer | Set d'IDs identique, langues et ordres propres, options stables |
| T10 | Session 60min commencée à 9h | Manager autorise Candidat à 9h10 | 50min restantes, aucune heure individuelle ajoutée |
| T11 | Candidat répond, reçoit confirmation | Fermer navigateur puis reconnecter | Réponse et permutation identiques ; temps continue |
| T12 | Deux connexions successives même NNI | Se connecter B après A | A invalidée ; examen préservé |
| T13 | 60/80 bonnes réponses, seuil75 | Soumettre | 75% ADMIS |
| T14 | 59/80 bonnes réponses, seuil75 | Soumettre | 73,75% AJOURNÉ |
| T15 | Session expiration sans navigateur | Attendre tâche serveur | Résultat et clôture automatiques, une seule fois |
| T16 | Candidat jamais entré | Clôturer | ABSENT, aucune tentative consommée |
| T17 | Session en cours, réponse sauvegardée | Manager annule pour incident | Tentative CANCELLED non consommée, réponse archivée |
| T18 | Modèle actif et session RUNNING | Manager modifie modèle | Modèle INACTIVE ; sessions RUNNING/SCHEDULED CANCELLED |
| T19 | Candidat admis, compte désactivé | Page résultat | PDF signé téléchargeable pendant fenêtre limitée |
| T20 | Certificat émis, correction nom | Manager corrige | Même numéro, version 1 REMPLACÉE, version 2 courante |
| T21 | Certificat VALID | Manager demande révocation ; Admin approuve | QR affiche REVOKED ; historique intact |
| T22 | Certificat REVOKED | Manager demande rétablissement ; Admin approuve | QR affiche VALID |
| T23 | Expert consulte résultat individuel | Appel API forcé | 403 |
| T24 | Manager consulte journal d'audit | Appel API forcé | 403, ADMIN OK |
| T25 | 5 erreurs de mot de passe | 6e essai | Verrouillé jusqu'au déverrouillage habilité |
| T26 | Compte candidat réactivé | Manager sans changer mot de passe | Action refusée ; nouveau mot de passe requis |
| T27 | OVHcloud via Internet | Connexion HTTP / HTTPS | Redirection/contrôle vers HTTPS, cert TEST, faux utilisateurs |
| T28 | Ubuntu LAN production | Demande externe hors LAN | Accès impossible, base non exposée |
| T29 | 8 sauvegardes quotidiennes réussies | Rotation | 7 dernières conservées uniquement, plus anciennes supprimées |
| T30 | PDF/test user | Inspecter QR et PDF | Aucune donnée réelle, marque TEST visible, pas de validité production |

## Tests concurrents indispensables

1. Deux requêtes simultanées de lancement d'une session : un seul démarrage.
2. Réponse reçue à expiration et soumission automatique : une seule correction, transaction déterministe.
3. Annulation du modèle au même instant qu'une soumission anticipée : pas de résultat contradictoire/non retracé ; cas d'exception certificat à valider en recette.
4. Deux réussites en parallèle fin d'année : numéros séquentiels uniques.
5. Import partiel + requête identique rejouée : idempotence, aucune duplication silencieuse.
6. Changement de poste : jeton précédent invalidé, récupération de la même tentative sans nouvelle permutation.

## PV de recette

Pour chaque cas : ID, version code, environnement, préconditions, capture ou journal autorisé, attendu, obtenu, OK/KO, bug, responsable, date. Garder la banque réelle hors des rapports de bug et masquer les identités.

## Révision du 14 novembre 2026 (prioritaire)

Voir A-92 à A-99 et ADR-014-evolutions-examens-novembre.md. Activation des modèles réservée Manager après approbation Admin. Sessions ouvertes par défaut ; durée personnelle portée par exam_attempts.expires_at, tirage figé par inscrit dans enrollment_questions ; sessions historiques inchangées. Clôture normale Manager sans tentative active. Notifications internes Admin seules. Codes automatiques, seuil par défaut 50 %, imports dédoublonnés au sein d’un niveau. Résultats/export Excel en français avec identité ; PDF individuel Admin seul. Séquences annuelles limitées à 10000 sans renuméroter l’existant.

Recette : valider durée individuelle complète et reprise, expiration sans clôture de session ouverte, ancien mode commun, approbation/activation RBAC, refus de fermeture pendant examen, export PDF Admin et refus Manager/Expert, notification de réactivation, dédoublonnage intra/inter-niveaux et plafond annuel sans perte de résultat.
