# ADR 017 — Réédition des certificats de test

Le Manager peut télécharger le PDF courant hors de la fenêtre de consultation candidate. Une réédition sans correction renvoie les mêmes octets. Une correction de nom exige un motif et la version connue par le Manager. Elle archive le PDF précédent, son titulaire, l’auteur, le motif et la date du remplacement. Elle produit une nouvelle version portant le même numéro et la même date d’émission. Le nom du compte candidat reste indépendant.

La correction verrouille la session et le certificat dans la même transaction que l’archivage. Une demande fondée sur une ancienne version reçoit HTTP 409. La révocation et l’annulation bloquent la correction et la réédition. La recherche par numéro indique la version courante. Si la version imprimée est précisée, une version remplacée est signalée par TEST_REPLACED et une authenticité négative. Une annulation prime sur le statut de remplacement. Les anciens PDF dont le titulaire n’avait pas été figé restent exclus de la recherche pour leur version ancienne.

Ce lot couvre les certificats de test. La vérification par QR intranet et l’émission officielle signée restent à livrer. L’ADR 004 reste ouverte pour les certificats officiels déjà téléchargés.
