# ADR 018 — QR des certificats de test

Chaque nouvelle version de PDF de test contient un QR avec une URL et un UUID aléatoire. Le QR ne porte ni numéro de certificat ni information sur le titulaire. Le serveur associe ce jeton à la version exacte. La correction archive l’ancien jeton avec l’ancien PDF et crée un nouveau jeton. Le scan d’un document remplacé renvoie TEST_REPLACED, sauf si l’annulation impose un résultat négatif TEST_CANCELLED.

Le jeton identifie le document sans conférer de droit. La vérification exige une session Manager ou Admin et le profil de test. Le service n’accepte qu’une origine HTTP ou HTTPS de boucle locale. Le Compose de développement renseigne son port. Le lien vise donc la machine qui héberge le développement et n’est pas utilisable sur le téléphone d’un autre poste. La vérification officielle sur le réseau ARMP sera configurée séparément.

Les anciens PDF restent vérifiables selon les conditions du lot précédent par numéro. Leur réédition restitue les octets d’origine. Une correction produit un PDF avec QR. La génération du code repose sur ZXing 3.5.4. [Versions ZXing](https://github.com/zxing/zxing/releases)
