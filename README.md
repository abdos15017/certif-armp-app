# ARMP Certification

Plateforme de certification : Angular, Spring Boot, MySQL/Flyway et Docker Compose. Comptes et habilitations, banque de questions, modèles et sessions d’examen, passage candidat, résultats, certificats bilingues et journal d’audit. Voir le [registre des décisions](docs/02-registre-arbitrages.md), le [suivi d’exécution](docs/12-execution-p0.md) et le [contrat REST](api/openapi.yaml).

## Contenu du dépôt

Le dépôt contient le code, les migrations, les tests et la documentation. Les bases de données locales, sauvegardes, questions importées, signatures, secrets et documents historiques nominatifs sont exclus. Un clone démarre sans données métier : configurer le secret MySQL et amorcer l’unique Admin selon la procédure ci-dessous. Le compte Admin du poste local n’est pas transféré par Git.

Montserrat est incluse avec sa licence OFL. Les fontes propriétaires Traditional Arabic ne sont pas distribuées : fournir séparément `trado.ttf` et `tradbdo.ttf` dans `imports/certificate-fonts/` avec les droits d’utilisation appropriés. Compose monte ce dossier en lecture seule. En leur absence, le certificat utilise une police de remplacement et journalise un avertissement.

Le Compose racine sert à la validation locale sur `127.0.0.1`. Avant un déploiement serveur, suivre [les consignes de déploiement](docs/07-deploiement-et-migration.md) et préparer les secrets, l’accès réseau et les sauvegardes propres à l’environnement.

## Démarrer P0

Depuis la racine avec PowerShell 7 et Docker en mode conteneurs Linux. Générer le secret de développement avant le premier démarrage et conserver la même valeur pour le volume MySQL existant.

```powershell
$env:ARMP_DEV_DB_PASSWORD = [guid]::NewGuid().ToString('N')
./deploy/scripts/smoke-p0.ps1
```

Ouvrir [l’accueil](http://127.0.0.1:18080/) ou [l’état de l’API](http://127.0.0.1:18080/api/v1/health). La variable `ARMP_DEV_PORT` permet de choisir un autre port sur la boucle locale. Pour arrêter la stack en conservant le volume, exécuter `docker compose down`. Les données réelles sont exclues de P0.

## Tests

### Recette locale de l’authentification P1.2

Utiliser une base de développement isolée. Placer un mot de passe de test unique dans un fichier protégé hors du dépôt, lisible par le processus du conteneur. Le mot de passe doit compter au moins 12 caractères et au plus 72 octets UTF-8. Dans la session PowerShell, définir `ARMP_ADMIN_PASSWORD_SOURCE` avec le chemin absolu de ce fichier et `ARMP_DEV_DB_PASSWORD` avec le secret MySQL de développement.

```powershell
docker compose -f compose.yaml -f deploy/compose.admin-bootstrap.yaml up --build --wait
./deploy/scripts/smoke-auth.ps1 -AdminPasswordFile $env:ARMP_ADMIN_PASSWORD_SOURCE
docker compose up -d --force-recreate api nginx
```

La dernière commande retire le montage d’amorçage en revenant à la configuration de base. L’identifiant du compte technique est `admin`. Les démarrages ultérieurs conservent le compte et son hash. La recette manuelle est accessible sur [l’écran de connexion local](http://127.0.0.1:18080/connexion). Consulter les [routes d’authentification](api/openapi.yaml).

### Tests automatisés

Après connexion locale, ouvrir [le reporting](http://127.0.0.1:18080/reporting). L’Admin et le Manager peuvent consulter les indicateurs d’examen, filtrer les résultats et exporter la page affichée. L’Expert accède aux agrégats de la banque de questions.

Pour vérifier un QR de certificat de test, utiliser un navigateur connecté en Manager ou Admin à la même origine locale que le PDF. Ouvrir l’URL décodée sur le poste qui héberge Compose. Pour vérifier une version sans QR, utiliser `GET /api/v1/certificates/verify?number=...` et ajouter `version` si le PDF l’indique.

Pour tester P2.3 via l’API locale, ouvrir une session Expert et télécharger le modèle par `GET /api/v1/question-imports/template`. Utiliser une catégorie fictive active et envoyer le classeur dans le champ multipart `file` à `POST /api/v1/question-imports/preview`. Après vérification du bilan, renvoyer le même fichier à `POST /api/v1/question-imports/{id}/commit` puis télécharger `GET /api/v1/question-imports/{id}/report`. Les requêtes POST utilisent le jeton CSRF de la session. Le test Maven génère son propre classeur fictif.

Pour la recette P1.3, reprendre l’amorçage local ci-dessus. Avec la session Admin et un jeton CSRF, créer un Manager fictif par `POST /api/v1/users`. Avec une session distincte du Manager, créer un Candidat fictif puis vérifier que l’Admin reçoit HTTP 403 en consultant ce candidat. Les routes et corps JSON sont décrits dans le [contrat OpenAPI](api/openapi.yaml). Le test backend couvre aussi le déverrouillage, la réinitialisation et la réactivation.

```powershell
Push-Location frontend
npx --yes npm@11.6.4 ci
npm run lint
npm test -- --watch=false
npm run build
Pop-Location
mvn -B -f backend/pom.xml verify
```

Les tests backend nécessitent Docker pour démarrer une instance MySQL éphémère. Ils vérifient le démarrage et le rejeu de Flyway. Les versions sont décrites dans [ADR 001](docs/ADR-001-versions.md).
