# Lots 893–912 — sauvegarde Cloud automatique après inscription

## Décision utilisateur
Dès qu'un compte est inscrit et connecté à l'application, la sauvegarde Cloud Supabase doit être automatique. L'utilisateur ne doit pas devoir ouvrir les paramètres ni appuyer sur « Envoyer » pour protéger ses données.

Les actions manuelles Importer et Exporter restent disponibles comme secours et pour les transferts/archives ponctuels. Elles ne remplacent pas la synchronisation automatique.

## Comportement attendu

1. **Inscription / première connexion**
   - Lier la sauvegarde à l'UUID du compte authentifié, jamais au rang d'alliance.
   - Après validation de la session, créer ou initialiser l'espace Cloud du compte.
   - Si le Cloud est vide, envoyer le profil local et ses données sauvegardables.
   - Si le Cloud contient déjà des données, comparer avant toute restauration ou écrasement. Ne jamais remplacer silencieusement un profil local existant.
   - Une erreur réseau ne doit pas bloquer l'inscription ni faire croire que la sauvegarde est terminée.

2. **Sauvegarde automatique**
   - Déclencher une sauvegarde après les modifications durables des profils, héros, robots, QG, ressources, puissance, données Coach/progression, routines, journal et autres données incluses dans l'archive complète.
   - Regrouper les changements rapprochés (debounce/coalescing), utiliser une file persistante avec reprise après fermeture/redémarrage et réseau indisponible.
   - N'envoyer que l'état durable et cohérent, sous les verrous de sauvegarde existants.
   - Vérifier le compte avant, pendant et après l'envoi; annuler/refuser toute reprise si le compte change.
   - Conserver compare-and-swap / contrôle de version pour empêcher qu'un appareil écrase les changements plus récents d'un autre.
   - Afficher clairement l'état : à jour, sauvegarde en cours, en attente réseau, conflit ou erreur. Ne jamais afficher « sauvegardé » avant confirmation serveur.

3. **Nouvelle installation / reconnexion**
   - Charger automatiquement la liste des sauvegardes du compte.
   - Restaurer automatiquement seulement lorsque l'espace local est vide et qu'il n'y a aucune ambiguïté; sinon proposer une comparaison et demander confirmation.
   - Préserver les profils locaux existants et l'identité du profil actif.
   - Séparer l'identité du compte, le profil joueur actif, l'appartenance/rang d'alliance et le droit développeur.

4. **Import / export manuel conservés**
   - Garder les boutons Importer ZIP et Exporter ZIP dans Paramètres > Sauvegarde et restauration.
   - Garder les opérations Cloud manuelles de récupération/import/export comme outils de secours, même lorsque l'automatisation est active.
   - Les opérations manuelles doivent utiliser les mêmes validations, verrous, contrôles de compte et protections contre les écrasements.

## État constaté dans le code au début du groupe
- La carte Cloud charge la liste des profils et des archives quand elle est ouverte.
- L'envoi des profils Cloud est encore déclenché par un bouton manuel dans la carte; il n'est donc pas encore automatique dès l'inscription.
- Les archives ZIP locales disposent déjà d'actions manuelles Importer/Exporter dans les paramètres.
- La sauvegarde des profils Cloud et l'archive ZIP complète ne couvrent pas nécessairement les mêmes données; l'automatisation doit couvrir le périmètre complet sauvegardable, y compris les données additionnelles incluses dans l'archive complète, sans annoncer à tort qu'elles sont sauvegardées.
- Les groupes précédents ont ajouté des protections de session, de concurrence, de verrouillage et de restauration additive; elles doivent être conservées.

## Conditions de validation avant clôture
- Inscription avec Cloud vide : premier backup créé automatiquement.
- Connexion sur un deuxième appareil : sauvegarde existante détectée et données récupérables sans écrasement silencieux.
- Modification d'un profil : sauvegarde automatique après stabilisation des écritures locales.
- Hors ligne puis retour réseau : file reprise sans doublon ni perte.
- Déconnexion/changement de compte pendant un envoi : aucun octet supplémentaire ne doit être validé au mauvais compte.
- Deux appareils modifiant le même profil : conflit détecté, aucune version plus récente écrasée silencieusement.
- Importer/Exporter ZIP manuel toujours disponibles.
- Vérification des données complètes, des pièces jointes/captures et des routines; signaler explicitement tout élément non couvert.
- Tests Release/Lint et essais multi-compte/appareils à réaliser dans la phase finale prévue. Aucun APK intermédiaire.

## Limites de ce groupe
Cette note enregistre la décision et les critères de conception. Elle ne prétend pas que la synchronisation automatique est déjà implémentée ni testée. Aucun changement de schéma, de RLS ou de données Supabase n'est effectué ici.
