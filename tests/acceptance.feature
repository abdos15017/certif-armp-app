# Scénarios à convertir en tests automatisés Playwright + intégration Spring Boot
Feature: Plateforme de certification bilingue ARMP

  Background:
    Given la plateforme a un Administrateur unique fictif et un Manager fictif
    And un modèle approuvé actif de 80 questions et 60 minutes au seuil 75%

  Scenario: Validation du NNI et du téléphone
    When le Manager crée un candidat avec un NNI de 10 chiffres unique et aucun téléphone
    Then le candidat est accepté
    When le Manager ajoute le téléphone "71234567"
    Then le téléphone est accepté
    When le Manager ajoute le téléphone "61234567"
    Then le téléphone est refusé

  Scenario: Équité des langues et tirage commun
    Given le Manager programme une session avec deux candidats fictifs
    And le tirage commun a été figé à la programmation
    When le Manager lance la session
    And le premier candidat choisit le français
    And le second candidat choisit l'arabe
    Then les deux candidats ont exactement le même ensemble d'identifiants de questions
    And l'ordre des questions et des options est individuel et persistant
    And aucune bonne réponse n'est exposée dans la réponse API candidat

  Scenario: Reprise de tentative après changement de poste
    Given un candidat a répondu à une question avec sauvegarde confirmée
    When il se reconnecte depuis un second poste
    Then la première session de connexion est invalidée
    And la réponse est conservée
    And le chronomètre collectif continue
    And l'ordre des questions et des options reste identique

  Scenario: Retardataire avec délai restant
    Given une session de 60 minutes a commencé depuis 10 minutes
    When le Manager autorise un candidat retardataire
    Then il dispose de 50 minutes restantes au maximum

  Scenario Outline: Score et seuil
    Given un candidat a répondu correctement à <correct> questions sur 80
    When son examen est soumis
    Then son statut doit être <status>
    Examples:
      | correct | status  |
      | 60      | ADMITTED |
      | 59      | FAILED   |

  Scenario: Modification modèle en cours
    Given une session du modèle est RUNNING
    And une réponse candidat a été enregistrée
    When le Manager modifie ce modèle actif
    Then ce modèle devient inactif
    And la session en cours est annulée
    And la réponse reste archivée
    And aucune tentative annulée n'est consommée

  Scenario: Correction de certificat
    Given un certificat valide avec numéro ARMP-2026-000001 existe
    When le Manager corrige le nom et génère une nouvelle version
    Then le numéro reste ARMP-2026-000001
    And l'ancienne version est REMPLACÉE
    And seule la dernière version fait foi

  Scenario: Environnement de test OVHcloud
    Given la plateforme est accessible sur Internet en HTTPS
    And seules les questions sont réelles
    When un candidat fictif réussit un examen
    Then le certificat est marqué "TEST — NON VALABLE"
    And aucun compte de production ni donnée personnelle réelle n'est présent
