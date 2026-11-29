# ADR 021 — Consultation des résultats individuels

L’Admin et le Manager peuvent lister les tentatives finalisées et annulées en combinant les filtres de session et d’état de tentative. Le détail reprend la langue et l’ordre enregistrés ainsi que les choix affichés lors du passage. Il contient le choix sélectionné, le choix correct et l’horodatage de sauvegarde. La liste et le détail utilisent le nom courant du compte et un identifiant interne. Le NNI est exclu.

Une tentative annulée conserve ses réponses et dates mais ne présente ni score ni décision de réussite. Les tentatives en cours sont exclues de ces routes. Les routes destinées au candidat restent distinctes et ne contiennent aucun corrigé. P6.4 livre l’API locale, en vue des écrans et exports à venir.
