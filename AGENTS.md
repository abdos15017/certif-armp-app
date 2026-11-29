# AGENTS.md — Règles du projet ARMP Certification

1. Lis et respecte `docs/02-registre-arbitrages.md` **avant** toute modification ; l'arbitrage confirmé prime sur les fonctionnalités historiques contradictoires.
2. Stack imposée : Angular + Spring Boot + MySQL, Docker Compose. Monolithe modulaire backend, architecture par features frontend, MySQL Flyway, API REST OpenAPI.
3. Phases indépendantes et testées : ne programme pas toute l'application en une seule passe ; commence par ADR versionnées et plan d'exécution.
4. N'invente **aucune** question réelle ARMP, aucune traduction, aucun compte réel, aucun NNI personnel ; les données pédagogiques réelles sont importées uniquement par fichier Excel externe non versionné.
5. Sur OVHcloud : Internet HTTPS, accès testeurs restreint ; **questions réelles seulement**, comptes et utilisateurs **fictifs** ; certificats « TEST — NON VALABLE ».
6. Sur serveur ARMP : Ubuntu, Docker Compose, réseau local uniquement ; HTTP LAN est une exigence métier explicite **mais risquée** ; consigner les limites et interdire toute exposition Internet.
7. L'Expert crée/modifie les questions, Manager approuve ; seul Manager crée les modèles, Admin approuve/active ; journal d'audit visible Admin seul ; ne pas créer plus d'un Admin.
8. Session : tirage commun figé **à la programmation** ; question IDs identiques pour tous ; permutations questions/options individuelles persistantes ; chronomètre commun au serveur ; FR/AR strict, langue bloquée au démarrage.
9. Ne jamais transmettre au frontend candidat les bonnes réponses ni l'ensemble complet des corrigés ; persister chaque réponse ; verrouillage des transitions concurrentes.
10. Toute modification d'un modèle actif l'inactive ET annule ses sessions programmées ET en cours, tentatives annulées non consommées ; ne pas laisser de certificats faussement valides sans signaler le cas limite.
11. Appliquer hachage de mots de passe, RBAC backend, validation NNI `^[0-9]{10}$`, téléphone facultatif `^[2347][0-9]{7}$`, verrouillage après cinq échecs et nouveau mot de passe à la réactivation.
12. Documenter tout écart/hypothèse dans `docs/ADR-*.md`, corriger OpenAPI, migrations et tests avec le code. Refuser toute affirmation de test réussi sans exécution.
13. Aucune donnée secrète dans les commits, y compris les vraies questions, bonnes réponses, signature officielle, fichiers .env, sauvegardes MySQL et données individuelles.
14. Pour les demandes de révocation/rétablissement : Manager propose, Admin approuve ; le journal d'audit reste append-only.
15. En cas d'ambiguïté impactant un droit ou une règle métier, proposer une ADR et soumettre au propriétaire du projet avant de figer une interprétation irréversible.
