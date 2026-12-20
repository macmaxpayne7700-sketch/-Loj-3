# Lots 58–59 — audit parallèle Coach tactique et gestion Alliance

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Statut : audits ciblés ; aucun code applicatif/Supabase modifié.

## Lot 58 — Groupe E : Coach Cage / Tumulte
**Statut : AUDITÉ — socle de règles et garde-fous présents ; validation métier réelle encore nécessaire.**

### Éléments présents
- `AdviceMode.briefFor()` distingue Cage leader/participant et Tumulte garnison/renfort/tourelles, en six langues actives.
- Les ratios Cage sont explicitement présentés comme candidats. Le serveur n'accepte que 0/10/90 pour leader, 1/9/90 si la compétence offensive d'Ada est considérée confirmée, et 0/10/90 ou 0/0/100 pour participant.
- Le serveur valide les pourcentages, la position, la capacité de marche entière positive et ne calcule pas d'effectif si aucun ratio autorisé n'est validé.
- Le roster transmis au prompt est limité aux héros/robots fournis par le profil ; les incertitudes de héros et compétences sont transportées. Les consignes serveur interdisent de présenter un héros incertain comme possédé avec certitude.
- Tumulte distingue garrison/reinforcement/turret et ne valide aucun ratio universel ; les consignes demandent d'adapter la recommandation à la position.
- Les tests actuels vérifient les consignes par langue, les ratios candidats et la séparation des vagues Tumulte.

### Points ouverts
- Le garde-fou Ada reste trop dépendant de mots-clés génériques d'attaque/dégâts et d'une compétence marquée confirmée. Il faut relier cette condition à l'identifiant exact de la compétence de guerre et à son effet officiel/confirmé, pas simplement à un texte contenant un mot offensif.
- Les tests unitaires ne prouvent pas que les recommandations correspondent aux dégâts réels en jeu. Il faut des rapports de combat anonymisés et des tests A/B à héros/équipement/bonus constants.
- La règle de sélection des compétences de participants varie selon les guides. Le Coach doit continuer à afficher la vérification Rally Bonus en jeu, pas prétendre que le classement est universel.
- La spécification `docs/COACH_CAGE_TURMOIL_SPEC.md` contient une ancienne phrase « aucune modification Supabase autorisée ». Cette phrase est dépassée par l'autorisation ultérieure explicite de l'utilisateur du 14/12/2026 ; elle ne doit plus bloquer les changements Supabase ciblés, tout en conservant la protection contre les actions destructrices.

## Lot 59 — Groupe I : opérations Alliance et sortie de membre
**Statut : AUDITÉ — opérations de gestion présentes ; sortie volontaire/retrait membre non trouvés dans le dépôt inspecté.**
- Le dépôt Android expose création d'alliance R5, roster, invitations, acceptation, demandes d'adhésion, approbation/refus, consultation des rangs, annonces, épinglage/suppression de messages, transfert R5 et changement de rang.
- Aucune méthode `leaveAlliance` ou `removeAllianceMember` n'a été trouvée dans `SupabaseAuthRepository.kt` à la révision inspectée.
- La UI AllianceRestored inspectée appelle acceptation invitation et création, mais aucun contrôle explicite de départ d'alliance n'a été repéré dans cette portion. L'absence côté repository suffit à confirmer que l'app Android ne dispose pas encore d'une opération dédiée documentée.
- Ne pas supprimer directement une ligne `alliance_members` depuis le client. Concevoir une RPC transactionnelle avec contrôle du membre courant, protection du dernier R5 et règles de transfert obligatoire avant le départ du R5.
- Pour le retrait par un officier, exiger un rôle autorisé, interdire l'auto-retrait via la route d'administration si elle contourne la règle de départ, et traiter atomiquement l'appartenance, les demandes/invitations actives et les notifications futures.
- **À FAIRE** : audit des migrations distantes et fonctions SQL réelles avant d'écrire une migration ; tests RLS/RPC avec joueur, R4 et R5 ; UI de confirmation et rafraîchissement du roster. Aucun RPC ni schéma n'a été changé dans ce lot.

## Statuts globaux
- Coach : **CODE PRÉSENT** pour les garde-fous et la séparation des rôles ; **À FAIRE** pour la preuve en jeu et le critère Ada exact.
- Alliance : **CODE PRÉSENT** pour invitation, rangs et transfert R5 ; **À FAIRE** pour départ volontaire et retrait sûr si aucune RPC serveur existante n'est retrouvée.
- Tests/build/APK/Actions : **NON EXÉCUTÉS**.
- Données joueurs, comptes, secrets et sauvegardes : **NON MODIFIÉS**.
