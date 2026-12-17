# Audit parallèle 6033–6072 — paramètres, compte cloud et journal d’événements

## Périmètre inspecté

- `SettingsScreen.kt` : sélection de langue, accès au compte cloud, sauvegarde/restauration, lien GamerMall, permissions Usage Access et aide à la détection.
- `SupabaseAccountCard.kt` : état de session, vérification des droits développeur, inscription/connexion, renvoi de confirmation, déconnexion et association éventuelle du profil invité.
- `SupabaseAuthRepository.kt` : authentification, renouvellement de session et déconnexion locale/distance.
- `HistoryScreen.kt` : affichage de l’historique de captures et des champs incertains.
- `EventJournalDate.kt` et `EventJournalDateTest.kt` : validation stricte des dates ISO du journal.

## Résultats

### Paramètres et navigation externe
- Le sélecteur de langue utilise les sept valeurs de `AppLanguage.entries` et ne déclenche `onChangeLang` que si la valeur change.
- Les cartes de sauvegarde délèguent les opérations aux callbacks dédiés ; l’écran ne réalise pas lui-même d’import/restauration destructive.
- Le texte de la détection précise que la détection d’application ne lance pas automatiquement de capture ni d’analyse.
- Le lien de recharge est une URL HTTPS fixe vers GamerMall. Le lancement dépend d’une application Android capable de traiter `ACTION_VIEW` ; aucun fallback d’interface n’est présent si aucune application ne peut ouvrir le lien. Ce cas reste une amélioration de robustesse, pas un défaut de données ou de sécurité démontré.

### Compte Supabase
- La vérification des droits développeur est liée à l’identifiant utilisateur attendu ; le résultat n’est publié que si la session active correspond encore à cet identifiant.
- Le parcours d’inscription ne déclenche l’association du profil invité que lorsqu’une session authentifiée est immédiatement disponible. Les inscriptions en attente de confirmation e-mail sont explicitement différées.
- La déconnexion tente de retirer le token FCM, traite la révocation distante comme best-effort, puis efface durablement les credentials locaux. Le nettoyage des métadonnées et fichiers de pièce jointe en attente est aussi présent.
- Le renouvellement de session vérifie l’identité renvoyée et évite d’écraser une session remplacée pendant l’appel réseau.
- Point de vigilance non bloquant : le libellé de statut développeur est conservé sous forme de texte localisé et l’effet est indexé sur l’identifiant utilisateur, pas sur la langue. Un changement de langue pendant une vérification déjà terminée peut donc laisser ce seul libellé dans l’ancienne langue jusqu’au prochain rafraîchissement. Aucun impact sur les droits ni sur la session ; aucune modification n’a été faite dans ce lot.

### Historique et journal
- L’historique masque l’image si l’URI est vide et expose le nombre de champs incertains avec une borne minimale à zéro.
- Le parseur de date du journal impose le format `uuuu-MM-dd` et une résolution calendaire stricte : les dates impossibles et les formats ambigus sont rejetés.
- Les tests présents couvrent dates valides (dont le 29 février bissextile), dates impossibles, formats non canoniques et valeurs vides.

## Décision

Aucun défaut suffisamment démontré pour justifier un patch dans ce périmètre. Aucun changement de code effectué. Les deux points de robustesse/localisation ci-dessus sont consignés comme améliorations non bloquantes, sans les présenter comme des régressions fonctionnelles.

## Vérifications différées

Conformément à la consigne du chantier, aucun test, lint, compilation, build, APK ou workflow GitHub Actions n’a été lancé. Les tests existants ont été lus, pas exécutés. Aucune opération Supabase, SQL, RLS ou production n’a été effectuée.
