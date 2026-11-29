# ADR 006 — Gestion des comptes et invalidation de session

L’Admin gère les Managers. Le Manager gère les Experts et les Candidats. L’API contrôle le rôle cible sur chaque opération et ne permet ni création d’Admin ni suppression physique. Les identifiants restent stables après création. Une tentative de réutiliser un NNI existant retourne un conflit sans créer de compte supplémentaire.

V4 ajoute une version de session par compte. Désactivation, déverrouillage, réinitialisation et réactivation changent cette version en transaction pour invalider les sessions antérieures. Une réinitialisation conserve l’état du compte. La réactivation d’un candidat désactivé exige un mot de passe différent de l’actuel. Les comptes verrouillés suivent la transition de déverrouillage. Le rétablissement d’un compte interne désactivé reste à préciser avant d’exposer cette transition.

P1.3 expose les opérations via l’API. Les écrans de gestion et le journal d’audit métier restent à livrer. Les tests utilisent des données fictives en local avant toute recette OVHcloud.

## Suivi des profils et réactivation Manager

L’Admin peut réactiver un Manager désactivé en définissant un nouveau mot de passe. La transition conserve la journalisation et l’invalidation des sessions. Le déverrouillage après échecs reste une transition distincte.

V18 ajoute trois champs facultatifs au profil. La date de naissance est une date civile non future, le lieu est un texte de 200 caractères au plus et le genre accepte Femme, Homme, Autre ou une valeur non renseignée. Les anciens comptes gardent leurs valeurs nulles et les anciennes requêtes de modification sans bloc `demographics` conservent les valeurs existantes. Ces champs restent dans l’API de gestion des comptes, soumise aux mêmes droits.

La création par le Manager d’un Candidat ou d’un Expert exige désormais le NNI, le genre, le lieu et une date de naissance au plus tard le 31 décembre 2006. V19 stocke le NNI Expert dans un champ distinct. L’Expert continue de se connecter avec son identifiant de personnel et le Candidat avec son NNI. Les profils historiques restent consultables et modifiables avec leurs données existantes.
