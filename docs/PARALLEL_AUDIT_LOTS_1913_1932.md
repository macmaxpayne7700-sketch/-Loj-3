# Audit parallèle — lots 1913–1932 (16/12/2026)

## Changements

### Statuts de synchronisation actualisés pendant l'affichage
- `CloudPlayerProfileBackupCard` relit maintenant les statuts durables toutes les deux secondes tant que la carte est présente dans la composition.
- Le cycle utilise `LaunchedEffect` : il est annulé lorsque la carte quitte la composition ou lorsque le compte/la liste de profils change.
- Avant chaque lecture, l'UUID de session est comparé au compte attendu. En cas de changement ou de déconnexion, les statuts affichés sont vidés et l'ancienne boucle s'arrête.
- Les statuts sont toujours lus dans l'espace de préférences account-scoped ; aucune donnée de profil ni aucun jeton n'est copié dans l'interface.

### Validation de l'identité à la reprise
- `MainActivity.onResume()` ne programme plus la file de synchronisation sur un simple UUID non vide : il exige désormais un UUID Supabase valide.
- Le Worker conserve ses propres contrôles de session et de propriété ; la validation UI/activity ne remplace pas ces contrôles.

### Tests
- Ajout de tests source-level vérifiant le rafraîchissement périodique, la condition d'arrêt sur changement de compte et la validation de l'UUID à la reprise.
- Tests ajoutés mais non exécutés conformément à la consigne de fin de chantier.

## Limites restantes
- Le profil actif reste traité par l'autosave Compose existant ; il n'est pas encore migré vers WorkManager. Ce déplacement nécessite une coordination avec le verrou de snapshot et le flux d'écriture courant.
- Les captures en attente et les images ne sont pas dans la file de synchronisation des profils.
- Le polling est une actualisation périodique de l'état durable, pas un flux temps réel natif de WorkManager.
- Les scénarios réels de fermeture forcée, de bascule de compte, de perte réseau et de synchronisation multi-appareil restent à valider sur appareil.

## Sécurité et validation
- Aucun profil, archive, capture ou session n'a été supprimé ou remplacé.
- Aucune donnée, table ou politique Supabase n'a été modifiée.
- Aucun test, build, lint, workflow Actions ou APK n'a été lancé.
- La branche `main` est restée inchangée lors du contrôle de fin de groupe.
