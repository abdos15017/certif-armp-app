# Sécurité, menaces et registre de risques — ARMP

## Risques acceptés ou explicitement décidés

| ID | Décision | Risque | Mesures minimales / réserve |
|---|---|---|---|
| SEC-01 | A-76 : production LAN **HTTP** | Captures de mots de passe et cookies malgré réseau « interne » | VLAN/ACL, postes maîtrisés, firewall, pas d'Internet, gestion rigoureuse des sessions, recommandation de future migration HTTPS ; acceptation ARMP écrite |
| SEC-02 | A-68 : copies **sur même serveur** | Destruction simultanée base et backups | Vérifier disques, accès, checksums, alerte disque ; copie hors serveur recommandée mais NON ajoutée sans décision |
| SEC-03 | A-79 : backups **non chiffrés** | Lecture par personne disposant d'un accès disque système | `chmod 700` répertoire, propriétaire dédié, accès sudo restreints, interdiction de publication réseau |
| SEC-04 | A-81 : restauration testée seulement lors d'incident/migration | Sauvegarde inutilisable détectée trop tard | Sauvegarde avec contrôle de checksum quotidien ; tester dès incident/migration, documenter le risque |
| SEC-05 | C-02 : **questions réelles sur Internet OVHcloud** | Divulgation des bonnes réponses/banque | HTTPS obligatoire, comptes fictifs, accès testeurs contrôlés, isolation DB, ne pas logger/exporter les réponses, chiffrer transport et limiter stockage |
| SEC-06 | A-52 + A-84 : certificat peut être émis alors que session encore RUNNING, puis annulée | Certificat déjà téléchargeable pour tentative ensuite invalidée | Conserver toutes traces, état exceptionnel non vérifiable comme valide ; formaliser régularisation dans workflow existant, cas de recette prioritaire |

## Contrôles obligatoires

1. Gestion des comptes par rôle, verrouillage 5 essais, gestion des sessions, audit; aucun endpoint ne fait confiance au rôle fourni par Angular.
2. Spring Security deny-by-default, contrôle d'accès objets par ID ; les Experts n'accèdent pas aux résultats ; seuls ADMIN lisent audit.
3. Protection des mots de passe (Argon2id/BCrypt), politique robuste, reset par Manager sans affichage des secrets persistants ; aucun secret en logs.
4. Stockage PDF/signatures hors webroot, téléchargement via API vérifiant l'autorisation ; la signature scannée n'est pas une signature qualifiée.
5. Import Excel : limites de taille, validation des types, formules neutralisées, contrôle anti-fichiers piégés, rapport d'erreur sans données sensibles.
6. Protection SQL injection, XSS/CSRF, IDOR, brute force, contenu HTML dangereux, SSRF via URL QR ou service PDF.
7. OVHcloud Internet : seuls 443 (et SSH restreint) nécessaires, TLS moderne, renouvellement cert, HTTP→HTTPS ; MySQL/API non publiées ; monitoring.
8. Production local : firewall ARMP, ports publiés seulement sur interface LAN, aucun routage Internet et aucune table MySQL ouverte sur le réseau.
9. Versions de questions immuables ; audit du tirage, de l'ID d'option et des transitions ; jamais sérialiser le code correct vers candidat.
10. Journal d'audit append-only et permanent ; lecture ADMIN uniquement et accès systèmes distingués.

## Cas limité restant à régler en recette métier, sans contredire les arbitrages

**Certificat d'une tentative achevée juste avant annulation d'une session encore RUNNING :** l'ARMP a demandé génération immédiate après réussite ET annulation des sessions en cours et de leurs tentatives si le modèle change. Pour éviter un document affiché valide pour une tentative annulée, proposer un **état de vérification suspendue pour anomalie** et processus de régularisation historique, sans usurper le pouvoir d'approbation de l'Administrateur pour révocation/rétablissement. La politique finale d'effet sur les certificats déjà téléchargés doit être validée en recette (cas T18 + T19). Ne pas dissimuler cette articulation dans le code.

**Autorité technique sur ADMIN unique :** l'intervention du prestataire est exceptionnelle ; aucune porte dérobée ni mot de passe préinstallé ne doit être conservé.
