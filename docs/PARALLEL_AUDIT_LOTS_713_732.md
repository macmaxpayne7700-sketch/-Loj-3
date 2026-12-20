# Groupe 713–732 — audit imports et restauration du compte

Branche auditée : `android/rebuild-from-main`
HEAD de départ : `319f672f9f860d9e9e369cba9177da2642130dc8`
Périmètre : lecture statique uniquement. Aucun build, test global, workflow ni APK lancé.

## Lots 713–722 — imports et reconnaissance

- **713 — Parcours d'import** : le sélecteur d'images peut désormais mettre les URI en attente sans lancer l'analyse automatiquement (correction du groupe 693–712).
- **714 — File persistante** : vérifier que les entrées sont associées au profil actif et restaurées après redémarrage.
- **715 — OCR multi-langue** : le parseur local appelle ML Kit et ajoute une passe russe Tesseract pour RU.
- **716 — Puissance** : le parseur contient des libellés multilingues et une extraction de valeur numérique.
- **717 — QG/prison** : le parseur contient une expression de détection de niveau Warden Office / bureau du directeur / prison / QG / HQ.
- **718 — Ressources** : extraction locale prévue pour nourriture, bois, acier, essence, diamants et cash/or.
- **719 — Héros** : liste d'identités connues et normalisation locale; les noms inconnus ne doivent pas devenir de nouveaux héros par simple conjecture.
- **720 — Robots** : liste d'identités connues et déduplication locale; les alias doivent converger vers une identité canonique.
- **721 — Classification d'écran** : contrôler le classement de catégorie indépendamment de la présence d'une valeur; une capture mal classée ne doit pas être fusionnée silencieusement.
- **722 — Validation avant fusion** : conserver l'écran de revue et l'approbation explicite avant toute modification du profil.

### Résultat de l'audit imports

Le parseur local existe déjà; il ne faut pas le remplacer aveuglément. L'audit statique ne démontre pas que les cinq catégories fonctionnent sur des captures réelles, ni que les champs extraits sont complets. La cause exacte des anciens imports « Héros / Robots / QG / Ressources / Puissance » qui ne fonctionnaient plus n'est pas encore prouvée. Il faut tracer la chaîne complète : image sélectionnée → copie privée → OCR → classification → extraction → revue → fusion.

## Lots 723–732 — session, compte et profil cloud

- **723 — Session persistée** : le dépôt chiffre et relit une session Supabase; la connexion valide l'identifiant utilisateur.
- **724 — Renouvellement** : le rafraîchissement vérifie que l'identité du compte reste identique et évite d'écraser une session modifiée entre-temps.
- **725 — Compte affiché** : la carte de compte affiche l'e-mail de la session enregistrée; elle propose actualisation et déconnexion.
- **726 — Membres d'alliance** : une méthode récupère les adhésions et rangs depuis `alliance_members`.
- **727 — Rang de jeu** : le rang est une donnée d'alliance, pas une autorisation développeur.
- **728 — Droit développeur** : le dépôt contient un appel RPC `is_app_developer`; cela ne prouve pas à lui seul que le droit est chargé et appliqué dans tous les écrans.
- **729 — Profil joueur cloud** : la carte indique actuellement de synchroniser le roster depuis Espace Alliance; il faut tracer précisément cette action et sa table source.
- **730 — Réinstallation** : la session locale et les profils locaux sont deux stockages distincts; la restauration des données du compte après réinstallation doit être vérifiée explicitement.
- **731 — Séparation des identités** : afficher distinctement le compte connecté, le profil joueur actif, l'alliance et le rang, sans déduire les droits développeur du rang.
- **732 — Protection des données** : ne pas écraser un profil local non synchronisé avec une réponse cloud vide ou partielle; définir une fusion contrôlée et une gestion d'erreur visible.

### Résultat de l'audit compte

La session Supabase et la récupération des adhésions existent. La carte de compte ne suffit pas à démontrer qu'un profil joueur complet est automatiquement rechargé après une nouvelle installation. Le chargement effectif du droit développeur dans l'application principale reste à tracer. Aucune modification de base de données, de politique RLS ou de privilège n'a été effectuée dans ce groupe.

## Statut

- Audit statique et plan de vérification : documentés.
- Fonctionnalités déclarées opérationnelles sur appareil : aucune nouvelle validation.
- Compilation, tests unitaires, Lint, tests Release et APK : non lancés, conformément à la consigne de réserver ces étapes à la fin.
- Prochaine étape : tracer le chemin réel de fusion des résultats OCR et le flux de synchronisation du profil connecté avant de modifier les données.
