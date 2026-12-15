# Lots 913–932 — première intégration de l'autosynchronisation Cloud

## Changements réalisés
- Le mécanisme de sauvegarde locale durable de `LandsOfJailApp` déclenche désormais une tentative de synchronisation Cloud après le commit local.
- Un délai de 900 ms regroupe les modifications rapprochées avant l'envoi.
- L'envoi utilise le snapshot qui vient d'être enregistré localement, pas une ancienne valeur de Compose.
- Les données d'image locales (`imageUriString`) sont retirées du payload Cloud, comme dans la sauvegarde manuelle des profils.
- Le payload inclut le profil joueur et la progression Coach, est validé par les validateurs existants et reste limité à 750 Ko.
- L'envoi passe par `syncGameAccountProfile`, donc conserve le contrôle de session et la mise à jour compare-and-swap existante.
- La synchronisation ne se lance que si le profil est déjà explicitement lié au même UUID de compte via `ProfileOwnershipStore.canSync`.
- Une erreur Cloud ne marque plus la sauvegarde locale comme corrompue et ne suspend pas les futures écritures locales. Elle signale que la copie locale est faite mais que le Cloud doit être vérifié.
- Le délai permet de coalescer les modifications d'écran; une nouvelle modification annule l'effet précédent et déclenche une tentative pour le snapshot le plus récent.

## Limites importantes non résolues
- **Inscription initiale :** les profils invités / historiques non liés à un compte ne sont pas automatiquement revendiqués. Le code de propriété exige aujourd'hui une adoption explicite et vérifiée. Il faut définir et implémenter une liaison initiale sûre au moment de la première inscription, sans permettre à un autre compte de s'approprier un profil.
- **File hors ligne durable :** cette intégration ne crée pas encore de WorkManager/queue persistante de reprises. Si l'appareil est hors ligne ou si le processus s'arrête pendant l'envoi, une nouvelle modification ou une prochaine ouverture devra relancer la tentative; une reprise garantie reste à faire.
- **Hydratation au login / nouvel appareil :** la récupération automatique au premier login, la comparaison des versions et le choix en cas de conflit ne sont pas implémentés ici.
- **Couverture complète :** les routines, le journal et les images de captures sont inclus dans le ZIP complet mais pas tous dans le payload Cloud profil actuel. Le statut Cloud ne doit donc pas être présenté comme une sauvegarde intégrale tant que l'archive complète et ses dépendances ne sont pas synchronisées automatiquement.
- **État visible :** l'indicateur fiable « à jour / en attente / conflit / erreur » reste à ajouter.

## Vérifications
- Inspection statique du flux local durable -> autosync -> `syncGameAccountProfile`.
- Aucun test unitaire/instrumenté, build, Lint, Actions ni APK exécuté dans ce groupe, conformément à la consigne de ne lancer la validation finale qu'après les groupes.
- Aucun changement de schéma, RLS ou données Supabase.
- Branche `main` non modifiée.
