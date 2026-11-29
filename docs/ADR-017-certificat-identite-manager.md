# ADR-017 — Présentation du certificat et démarrage Manager

Demande confirmée le 15 novembre 2026 : retirer du certificat le QR visible, UTC, numéro de version et mention TEST NON VALABLE. Cette demande explicite remplace le marquage visuel antérieur pour ce certificat ; les justificatifs, indicateurs internes de test et archives restent inchangés.

Reprendre le modèle fourni : Je soussigné, Mr. + nom du président configuré, attestation, Mr. + nom complet candidat, NNI, date et lieu de naissance, certification en marchés publics, date et signature ; conserver numéro de certificat, niveau, bilinguisme et filigrane. Aucun nom de président déduit d’Internet ni identité de la référence recopiée. Les données proviennent du profil candidat et de la configuration du signataire. Les nouvelles données d’identité sont figées avec le certificat pour les rééditions ; documents historiques inchangés.

Le Manager démarre la session après approbation Admin. Admin ne démarre plus directement. L’activation du modèle crée toujours la session ouverte ; les autres règles ne changent pas.

Plan : générateur et instantané d’identité ; RBAC/UI ; tests et rendu PDF ; mise à jour locale uniquement.
