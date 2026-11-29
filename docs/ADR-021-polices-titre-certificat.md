# ADR-021 — Titre et polices du certificat

26 novembre 2026 : référence immédiatement après CERTIFICAT, même ligne et même taille. Remplace le centrage demandé le 22 novembre. Français/anglais : Helvetica ; arabe : Traditional Arabic Regular et Bold.

Plan : réunir titre et référence ; charger les deux fontes arabes privées depuis imports/certificate-fonts (trado.ttf et tradbdo.ttf), montées en lecture seule dans le conteneur ; génération et inspection d’un PDF fictif, puis mise à jour locale. Ces fichiers ne sont pas fournis ni installés actuellement : conserver explicitement la police serif de remplacement avec avertissement serveur jusqu’à leur fourniture. Une fonte fournie invalide bloque son chargement plutôt que de produire un rendu prétendument conforme. Redémarrage du backend requis après installation des fontes. Aucun changement des archives, des droits, de l’API ou des données.
