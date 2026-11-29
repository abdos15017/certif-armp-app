# En-tête Montserrat et référence — 26 novembre 2026

Demande : référence noire avec pointillés, même ligne et taille que CERTIFICAT ; en-têtes français Montserrat Regular/SemiBold sur une ligne chacun. Nom institutionnel actuel conservé selon A-106. Largeur limitée à 300 points avant le logo, taille ajustée sans déplacement des autres éléments.

Plan : incorporer Montserrat depuis le dépôt officiel des auteurs avec licence OFL ; adapter le titre et sa référence ; générer/inspecter le PDF et vérifier le test de présentation, puis actualiser le backend local.

Traditional Arabic : distribution officielle via le composant Windows Language.Fonts.Arab~~~und-ARAB~0.0.1.0. Après l’échec initial sans élévation, installation réussie via Windows Update avec élévation (aucun redémarrage requis). Fichiers Regular trado.ttf et Bold tradbdo.ttf copiés dans imports/certificate-fonts, ignoré par Git, et montés en lecture seule pour l’application locale. Ne pas redistribuer ces fontes propriétaires avec les sources ou images Docker ; tout déploiement serveur doit disposer des droits appropriés.

Sources : https://learn.microsoft.com/en-us/typography/font-list/traditional-arabic ; Montserrat statique https://github.com/JulietaUla/Montserrat/tree/master/fonts/ttf (licence OFL conservée avec les ressources).

Le rendu arabe recadre les marges transparentes de la fonte avant mise à l’échelle pour respecter la hauteur visuelle des blocs existants, sans déplacer les textes.
