# Groupe 4873–4912 — audit élargi de l’isolation de l’historique Gorille

## Périmètre
Audit transversal de 40 lots : initialisation des profils, changement de profil, autosave, restauration ZIP, restauration cloud individuelle et groupée, export/import d’archives et sauvegarde des captures/analyses.

## Constat confirmé : deux sources de vérité
Le modèle `SavedPlayerProfile` contient déjà `gorillaRuns`, et les profils sont enregistrés dans `player_profiles_v1`. Pourtant, la préférence globale `gorilla_damage_log_v1` continue d’être lue et écrite.

### Lecteurs identifiés
1. Initialisation de l’application : lit la préférence globale dans `initialGorillaLoad`, puis l’utilise lorsque le profil actif ne contient pas d’historique.
2. Rechargement après restauration ZIP : relit la préférence globale et la préfère à l’historique du profil restauré dès qu’elle n’est pas vide.
3. Export ZIP : lit `gorilla_damage_log_v1` et la préfère à `activeProfile.gorillaRuns` quand elle n’est pas vide.

### Écrivains identifiés
1. Autosave du profil actif : écrit à la fois `player_profiles_v1` et `gorilla_damage_log_v1`.
2. Commit après analyse/capture : écrit le profil actualisé et la préférence globale.
3. Restauration cloud individuelle : écrit le profil restauré et recopie son historique dans la préférence globale.
4. Restauration cloud groupée : réécrit la préférence globale à partir du profil actif.

Le changement de profil met correctement `gorillaRuns` en mémoire depuis le profil cible, mais les lecteurs globaux peuvent ensuite réintroduire l’historique d’un autre profil.

## Scénarios de contamination
- Profil A possède des entrées, profil B est vide : après passage à B et redémarrage, la préférence globale non vide de A peut être reprise.
- Restauration ZIP du profil B sur un appareil où la préférence globale contient encore A : le rechargement peut afficher A au lieu de B.
- Export d’un profil dont `gorillaRuns` est vide alors que la clé globale contient un historique ancien : l’archive peut incorporer cet historique dans le snapshot global, alors que le modèle du profil ne le contient pas.
- Restauration cloud d’un profil vide : la clé globale est écrasée, mais cette opération ne résout pas la priorité globale au démarrage ni l’historique résiduel d’autres profils.

## Pourquoi aucun patch partiel n’a été publié
Supprimer simplement le lecteur global au démarrage ferait perdre les historiques des installations anciennes qui n’ont pas encore migré. À l’inverse, importer automatiquement la valeur globale dans le profil actif peut contaminer un ZIP restauré ou un autre compte. Le correctif sûr doit coordonner :
- une migration legacy unique, explicitement marquée et limitée au profil auquel l’ancien historique appartenait;
- la suppression de toute priorité de la clé globale après migration;
- export fondé exclusivement sur `SavedPlayerProfile.gorillaRuns`;
- import ZIP qui remplace l’historique profil par profil, y compris les listes vides;
- restauration cloud individuelle et groupée;
- autosave et commit après capture, qui ne doivent plus maintenir une seconde source de vérité;
- tests de compatibilité pour anciennes installations et anciennes archives.

Le contexte d’appartenance de la clé globale historique n’est pas conservé par le schéma actuel. Il faut donc établir une règle de migration conservatrice et documenter le cas où l’appareil ne permet pas de prouver à quel profil appartenait l’ancien historique. Aucune suppression de données historiques n’est acceptable sans cette règle.

## État du groupe
- Audit et inventaire des lecteurs/écrivains terminés.
- Aucun patch Kotlin/SQL publié dans ce groupe : le changement doit être coordonné de bout en bout.
- Le correctif du groupe 4853–4872 pour les sauvegardes cloud historiques sans progression Coach reste en place.
- Aucun changement Supabase, aucune donnée de production modifiée.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté, conformément à la consigne de différer la campagne globale.

## Prochaine étape
Traiter la migration legacy de l’historique Gorille comme une opération de données à part entière : déterminer les garanties possibles pour l’ancien profil actif, ajouter un marqueur atomique, puis retirer la clé globale de tous les chemins de lecture/écriture et adapter l’archive. Ne pas lancer les tests globaux avant la fin des lots.
