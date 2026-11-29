# ARMP sur le VPS de recette partagé

Configuration : `../compose.ovh.yaml`, à installer sous `/opt/armp/compose.yaml`.
Le fichier privé `.env` fixe `ARMP_IMAGE_TAG`. Le réseau externe `est-qcm_edge` doit exister.
Les images `armp-api` et `armp-web` sont construites hors du VPS puis transférées avec `docker save/load`.

Secrets à générer hors Git : `secrets/db_password`, `mysql_root_password`, `admin_password`, `tester_password`.
Le répertoire des secrets est accessible uniquement à root ; les fichiers montés sont lisibles par les processus conteneur. Ne jamais publier `docker compose config` avec des secrets inline.
Polices privées dans `certificate-fonts/`, montées en lecture seule.

L'accès armp.est-qcm.site est protégé dans Caddy par Basic Auth (`testeur`) puis par la connexion applicative (`admin` pour l'initialisation). Le proxy retire Authorization avant transmission à ARMP. Pas de port public supplémentaire. Certificats TLS gérés par le Caddy existant. Cookie de session ARMP Secure.

Le Caddyfile complet est sauvegardé puis conservé dans `/opt/est-qcm/deploy/Caddyfile.shared`, monté en lecture seule par `/opt/est-qcm/compose.override.yaml`. Ce montage doit être conservé aux prochaines mises à jour EST QCM. Le remplacement initial du frontend EST QCM occasionne une brève reconnexion HTTP ; backend et base ne sont pas redémarrés.

Sauvegardes : copier `backup.sh` dans `/opt/armp/backup.sh`, exécuter quotidiennement via systemd, sept sauvegardes sur le serveur. Les sauvegardes contiennent les secrets et doivent rester privées. La copie sur le même VPS ne protège pas contre sa perte totale.

Contrôles : `docker compose ps`, santé via nginx, accès HTTPS anonyme 401, Admin connecté, cookie Secure, refus d'accès au journal sans session, santé EST QCM. Exécuter une restauration dans un conteneur isolé sans port publié, puis le supprimer avec son volume de test. La recette de cinq examens simultanés nécessite une banque réelle importée par le propriétaire ; ne pas la remplacer par des questions inventées.
