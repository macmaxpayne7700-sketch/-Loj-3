# Lots 64–66 — audit parallèle Alliance, navigation et langues

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Aucun test/build/Actions/APK exécuté. Lecture de sources uniquement.

## Lot 64 — sorties et gestion des membres Alliance (P5.7)
**ABSENT CONFIRMÉ — À FAIRE.**
- Scan complet des méthodes Alliance de `SupabaseAuthRepository.kt` : création, roster, invitations/acceptation, demandes d'adhésion, approbation/refus, lecture rang, messages/notifications, annonces, épinglage/suppression, transfert R5 et changement de rang présents.
- Aucune méthode `leaveAlliance` / `removeAllianceMember` ni RPC correspondante dans ce repository.
- L'écran `AllianceScreenRestored.kt` expose les opérations de gestion déjà connectées, mais aucun flux de départ ou d'expulsion identifié dans l'audit ciblé.
- **À développer après vérification SQL/RLS :** RPC transactionnelle départ volontaire et expulsion autorisée R4/R5 ; dernier R5 protégé ; transfert R5 obligatoire avant départ du chef ; révoquer membership/invitations/notifications de façon cohérente ; confirmation UI et rafraîchissement du roster. Aucun delete client direct.
- **Statut :** ABSENT / À FAIRE ; aucun schéma Supabase modifié.

## Lot 65 — présence des onglets et fonctions demandés (P5.1/P5.2)
**CODE PRÉSENT — PARITÉ VISUELLE NON VALIDÉE.**
- `AssistantTab` dans `LandsOfJailApp.kt` déclare TABLEAU, HEROS, ROBOTS, RESSOURCES, CONSEILS, CODES, IDEES, HISTORIQUE, PARAMETRES et ALLIANCE.
- Les libellés des onglets sont localisés dans les six langues actives. Les sous-onglets ressources incluent PREPA_SVS et OBJECTIFS.
- Les écrans Android dédiés Dashboard, Heroes, Robots, Resources, Advice, Settings et Alliance existent dans l'arbre cible.
- L'existence des onglets ne prouve pas la parité avec l'ancienne application ni que chaque action est entièrement branchée. Il reste à comparer les interactions, l'état sauvegardé et l'affichage sur téléphone/tablette.
- **Statut :** CODE PRÉSENT ; validation fonctionnelle/appareil à faire.

## Lot 66 — sélecteur de langues et couverture réelle (P5.3/P5.4)
**ÉCART CONFIRMÉ — SIX LANGUES SEULEMENT.**
- `AppLanguage` contient FR, TR, RU, ZH, DE et EN.
- Le sélecteur de `SettingsScreenExtracted` dépend directement de cet enum ; les helpers de texte UI utilisent six arguments et six branches.
- IT, JA et KO ne sont donc pas des choix de langue de l'application, même si les moteurs OCR ML Kit spécialisés ZH/JA/KO existent (voir lot 63).
- Périmètre utilisateur confirmé : neuf langues FR/EN/DE/TR/RU/ZH/IT/JA/KO ; espagnol exclu. Ne pas ajouter seulement les trois options dans l'enum : il faut traduire les écrans, dialogues, erreurs, notifications, aides, contenus dynamiques, noms/formatages et vérifier tous les `when` exhaustifs.
- **Statut :** À FAIRE ; aucune langue ajoutée partiellement.

## Bilan
- **FAIT :** présence des onglets Android recensée.
- **ABSENT / À FAIRE :** départ volontaire et expulsion Alliance.
- **À FAIRE :** extension complète neuf langues et validation par écran/appareil.
- **NON MODIFIÉ :** code applicatif, Supabase, données joueurs, comptes, sauvegardes et secrets.
- Lots K (tests finaux) et N (APK final) réservés.
