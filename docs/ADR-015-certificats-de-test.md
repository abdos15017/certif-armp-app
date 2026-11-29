# ADR 015 — Émission des certificats de test

Le profil Compose de développement active l’émission de test. Hors de ce profil, l’option `armp.certificates.test-enabled` est désactivée par défaut. Une réussite entraîne la génération immédiate d’un PDF marqué « TEST — NON VALABLE ». Les numéros suivent une séquence annuelle UTC propre aux tests et chaque tentative ne peut émettre qu’une fois. La correction, le numéro et le PDF sont enregistrés dans la même transaction. Un échec de génération annule cette transaction.

La migration V12 stocke le PDF en base pour garantir l’atomicité de cette émission. Le PDF indique le titulaire, le niveau, la date et le numéro. Le rendu de test utilise les libellés français et une police système pour le nom. Il ne contient ni signature officielle, ni NNI, ni score, ni corrigé. [Bibliothèque PDFBox](https://pdfbox.apache.org/download.cgi)

Le téléchargement partage le périmètre et la durée du résultat. Une tentative annulée rend son PDF indisponible en téléchargement et la trace est conservée. L’effet sur un document déjà téléchargé reste à arbitrer dans l’ADR 004. Ce lot ne délivre aucun certificat officiel, ne réalise pas l’émission bilingue signée et n’expose aucune vérification, révocation ou réédition.
