# Lots 753–772 — OCR partiel, mémoire d’image et restauration de compte

Branche : `android/rebuild-from-main`  
Base de départ : `657ebd719495dcc245187a51fa008122434b8b98`

## Correctifs intégrés

- **Lots 753–758 — complément OCR local après réponse serveur partielle.** `analyzeSingleUriInternal` ne considère plus une réponse HTTP/JSON réussie comme une analyse nécessairement complète. Si puissance, ressources, héros ou robots manquent, l’OCR local est lancé et ses observations complètent le résultat.
- **Lots 759–762 — fusion conservatrice.** Nouveau `supplementScreenshotAnalysis` : les valeurs serveur sont prioritaires, les observations locales ne remplissent que les identités/catégories absentes, les alias de robots et de ressources sont normalisés, les incertitudes sont conservées. La revue manuelle existante reste l’étape préalable à la fusion dans le profil.
- **Lots 763–765 — taille d’image partagée.** Lecture en flux par blocs et limite stricte de 32 Mio dans `GeminiAssistantRepository`, cohérente avec la limite déjà appliquée à la file d’import. Les images vides ou trop volumineuses sont refusées avant Base64.
- **Lots 766–768 — tests ciblés ajoutés.** `ScreenshotAnalysisSupplementTest` couvre la priorité des données serveur, l’ajout d’un héros/robot manquant, la déduplication des alias de ressources et la conservation des marqueurs d’incertitude. Tests ajoutés mais non exécutés conformément à la consigne de différer les tests globaux.
- **Lots 769–772 — audit restauration et droits.** Les fonctions cloud de lecture des profils existent dans `SupabaseAuthRepository`, mais `LandsOfJailAssistantApp` initialise encore les données affichées depuis `SharedPreferences`; aucune invocation visible de `fetchGameAccountProfiles` ni de `isAppDeveloper` n’a été trouvée dans le chemin de démarrage inspecté. L’hydratation après connexion/réinstallation et le chargement du droit développeur restent donc à implémenter après audit du format cloud et des règles de propriété. Aucun changement Supabase/RLS ni attribution de privilèges n’a été fait.

## Vérifications et limites

- Lecture statique des chemins d’analyse, du modèle `ScreenshotAnalysis`, du parseur OCR et du démarrage de l’application.
- Aucun test, compilation, Lint, workflow GitHub Actions ou APK lancé.
- Aucune validation sur appareil.
- Le contrôle d’accès développeur doit rester indépendant du rang d’alliance R1–R5 ; cette série n’a pas encore relié ce droit à l’interface de démarrage.
