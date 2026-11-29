# UX, identité visuelle et bilinguisme ARMP

## Règle cardinale

**Reproduire les écrans historiques au plus près**, en améliorant lisibilité, validation, accessibilité et responsive, sans changer radicalement leur identité. Sources : guide utilisateur ARMP mai 2020 (p. 1, 5-7, 10-12, 15-17, 19), présentation nov. 2020 (diapo 3), exemple de certificat PDF fourni (1 page). Les fichiers `branding/*` sont des **références**, pas des assets officiels HD ni un manuel de charte homologué.

## Palette illustrative à valider

- Vert institutionnel d'interface : `#159447` ; vert sombre `#087B3D` ; jaune `#F5D631` ; fond clair `#F7F9FA` ; texte `#24313C` ; rouge erreur `#C53935`.
- Ces codes sont des **estimations techniques** issues des visuels ; l'équipe doit échantillonner le logo et faire valider les tokens.
- Connexion : large dégradé horizontal vert → jaune, logo rond centré sur carte claire, formulaire simple, CTA vert.
- Examen : bandeau vert/jaune et logo, palette numérotée avec états identifiables autrement que par la couleur, chronomètre visible, choix en zones cliquables, navigation suivante/précédente, « Terminer » avec confirmation.
- Manager : menu de navigation latéral, dashboards et tableaux filtrables, actions importantes cohérentes avec captures historiques.
- Expert : formulaire FR à gauche, AR RTL à droite lorsque largeur disponible ; sur mobile, onglets, mais même question/version ; option A/B/C/D et réponse correcte visibles seulement aux rôles pédagogiques.

L’accueil, la connexion et le compte reprennent le dégradé, la carte claire et le médaillon de `branding/login-reference.jpg`. Le titre sombre et les champs plus contrastés facilitent la lecture. Le reporting reprend le bandeau et le menu latéral du guide historique, avec une navigation qui se replie au-dessus du contenu sur mobile. Les colonnes vertes et rouges représentent les proportions de réussite et d’échec par niveau à partir des résultats de l’API. Le seul visuel historique livré dans Angular est le logo de référence basse résolution, réservé à cet aperçu.

## Comportement FR/AR

- Interface Angular complète FR/AR avec `dir="rtl"` pour arabe ; labels/traductions d'interface centralisés, formats nombres/dates maîtrisés ; jamais copier directement les traductions historiques si non fournies.
- Question/options : texte FR/AR strictement équivalent et obligatoire ; langue du passage choisie avant le début et verrouillée au démarrage.
- Ne pas confondre langue d'interface (pour menus) et langue **de passage** (immuable pendant tentative).
- Sélection des questions identique pour tous candidats d'une session, indépendamment de FR/AR ; ordre des questions/options individuel, sauvegardé côté serveur.

## Responsive

- PC : menu latéral et tableau complet ; tablette : menu repliable et zone principale flexible ; smartphone : palette déployable en panneau, minuterie toujours visible, actions accessibles au pouce.
- Contrastes adaptés, taille de police lisible, focus clavier, erreurs textuelles et non colorimétriques.
- Tableaux d'administration responsive : priorité aux colonnes clés, détail en panneau mobile ; ne jamais afficher les bonnes réponses dans l'espace candidat.

## Certificat

Composer un modèle bilingue avec logo réel ARMP HD fourni officiellement, entête institutionnelle, numéro, titulaire, niveau, date, signature numérisée autorisée et QR. Le certificat d'exemple **contient des données nominatives** et ne doit pas être inclus tel quel dans les maquettes. En préproduction : filigrane « TEST — NON VALABLE » et tous noms fictifs.
