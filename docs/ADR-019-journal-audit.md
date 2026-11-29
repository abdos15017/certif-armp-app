# ADR 019 — Journal d’audit et corrélation

V16 crée le journal consultable par l’Admin seul. Les écritures partagent la transaction métier et sont conservées en ajout seul. Les déclencheurs refusent les mises à jour et suppressions ligne par ligne. En déploiement, le compte d’exécution doit disposer de SELECT et INSERT sur cette table et être privé des droits DDL qui permettraient de supprimer la table ou ses déclencheurs. Compose de développement utilise encore un compte de migration commun.

Le journal conserve l’action, le type et l’UUID de la cible, l’horodatage UTC, l’UUID de l’acteur et un identifiant de corrélation généré par le serveur. Le même identifiant figure dans l’en-tête HTTP `X-Request-Id`. Les actions système ont un acteur nul. Les motifs libres restent dans les dossiers métier et le journal conserve des codes contrôlés.

P6.1 trace les sessions, les révisions de modèle et les certificats de test. P6.2 ajoute les mutations de compte, les connexions et déconnexions, les catégories et versions de questions, les confirmations d’import, le circuit des modèles et la finalisation des tentatives. La consultation est paginée par curseur. Le journal ne reconstitue pas les événements antérieurs.

Un refus de connexion pour un compte reconnu conserve son UUID comme cible, sans acteur authentifié. Les identifiants inconnus ou les corps invalides ne sont pas inscrits au journal métier. Le détail contrôlé distingue le verrouillage au cinquième échec. Aucun NNI, mot de passe, hash, contenu de question, choix de réponse ou adresse réseau n’est recopié dans le journal. Le lot ne trace pas l’amorçage système ni les simples lectures.

P6.11 ajoute un export Excel réservé à l’Admin, limité aux 50 événements de la page affichée. L’interface transmet les identifiants des lignes effectivement affichées pour que les écritures ultérieures ne déplacent pas le contenu exporté. Le serveur relit les événements et restitue les mêmes champs, triés par identifiant décroissant. Le classeur utilise des cellules texte pour conserver les identifiants et horodatages, et la réponse HTTP interdit la mise en cache.
