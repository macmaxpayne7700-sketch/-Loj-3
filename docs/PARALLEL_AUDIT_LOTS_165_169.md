# Lots 165–169 — routage des notifications, transfert et cohérence des comptes

Branche : `android/rebuild-from-main`  
Méthode : inspection statique des chemins MainActivity → Compose → Alliance, de l'écran de sauvegarde cloud, du dépôt Supabase et de la migration Coach. Aucun test/build/Actions exécuté.

## Lot 165 — clic sur une notification Alliance : navigation manquante

- **ÉCART TROUVÉ** : `FcmMessagingService` construisait bien une intention avec `open_alliance_notifications=true` et `alliance_message_id`, mais `MainActivity` ne traitait que les partages d'images dans `onCreate` et `onNewIntent`. `LandsOfJailAssistantApp` démarrait toujours sur l'onglet Tableau. Le clic sur un push ouvrait donc l'application sans conduire l'utilisateur vers Alliance.
- **CORRECTIF FAIT** : MainActivity valide la présence du marqueur explicite et d'un identifiant de message non vide, puis transmet un compteur d'événement à Compose. `LandsOfJailAssistantApp` bascule sur l'onglet Alliance à chaque événement, y compris si l'application est déjà ouverte et reçoit un nouvel intent.
- **TEST AJOUTÉ / NON EXÉCUTÉ** : cas positif, marqueur absent, ID absent/vide.
- **SÉCURITÉ CONSERVÉE** : le texte de l'annonce n'est jamais ajouté à l'intent ; seul l'identifiant opaque sert à ouvrir l'application. L'inbox reste chargée par le chemin authentifié/RLS existant.

## Lot 166 — avertissement de sauvegarde cloud des routines

- **FAIT / CONFIRMÉ** : l'écran cloud avertissait déjà que les images et routines ne sont pas incluses, et indiquait le ZIP pour le transfert complet.
- **CORRECTIF UI FAIT** : le terme ambigu « routines partagées » a été remplacé par « routines et minuteries enregistrées sur cet appareil », dans les six langues actives. Cela décrit correctement l'état local stocké dans SharedPreferences.
- **À FAIRE** : synchronisation cloud des routines facultative, liée au compte et au profil, avec politique de conflit multi-appareil. Le transfert ZIP demeure le mécanisme complet actuel.

## Lot 167 — progression Coach incluse dans le snapshot cloud

- **FAIT / CONFIRMÉ** : l'envoi cloud construit sous verrou un snapshot de chaque profil joueur et de sa progression Coach dédiée. Il valide l'identifiant du profil, l'appartenance au compte, les limites structurelles, puis encode l'enveloppe versionnée avant le premier envoi.
- **GARDE-FOU** : les URI d'images d'analyse sont retirées du profil cloud ; les images référencées sont transférées dans l'archive ZIP, pas dans la sauvegarde de profil cloud.
- **RISQUE RÉSIDUEL** : les profils sont envoyés séquentiellement ; si le réseau échoue au milieu, le préfixe déjà envoyé reste synchronisé. L'interface donne le nombre déjà envoyé et la reprise réutilise les mêmes identifiants. Il n'existe pas de transaction multi-profil distante.
- **À FAIRE** : tests d'intégration de reprise après échec au profil N, changement de session entre deux envois et relecture complète après reprise.

## Lot 168 — migration Coach et point de reprise durable

- **FAIT / CONFIRMÉ** : la migration lit les anciennes sources DataStore/SharedPreferences/inventaire, construit le profil cible et valide le profil ainsi que le marqueur de migration dans un seul `commit()`. Les sources historiques ne sont pas supprimées par cette migration.
- **GARDE-FOU** : si le commit échoue, l'exception bloque le parcours et les sources historiques restent disponibles pour une nouvelle tentative. Un profil vide peut recevoir un marqueur de sauvegarde afin qu'une tablette ne réimporte pas plus tard un ancien état.
- **À FAIRE** : tests de crash simulé avant commit, après commit et lors de la reprise ZIP/cloud ; vérifier que le marqueur et le contenu cible ne divergent jamais.

## Lot 169 — identité de compte lors de la réception d'un push

- **FAIT / CONFIRMÉ** : le service FCM compare l'utilisateur actif à `recipient_user_id`, exige une permission de notification et un identifiant de message ; un push destiné à un ancien compte est ignoré.
- **GARDE-FOU** : le payload ne contient pas le texte de l'annonce. Le clic mène maintenant à l'onglet Alliance ; le contenu doit être relu dans l'inbox cloud protégée.
- **RISQUE RÉSIDUEL** : la vérification d'identité à la réception et la lecture ultérieure de l'inbox sont deux moments distincts. En cas de changement de compte entre les deux, l'accès doit rester refusé par RLS ; l'UI doit continuer à afficher une erreur de chargement sans réutiliser de données mémorisées de l'ancien compte.
- **À FAIRE** : test appareil de changement de compte entre réception du push et ouverture de l'inbox, et test d'une notification ancienne après déconnexion.

## Commits et état

- `a9039ea` — validation de l'intent de notification dans MainActivity.
- `4560e30` — navigation vers l'onglet Alliance à la réception de l'événement.
- `1f18423` — test de navigation ajouté.
- `d0d8027` — clarification du périmètre routines/minuteries dans l'avertissement cloud.
- `fee071d` — rapport lots 150–154 corrigé sur le statut réel de l'avertissement.
- **NON EXÉCUTÉS** : tests, compilation, workflow Actions et APK.
- Aucune migration Supabase, aucun profil, routine, capture, compte, message, token ou secret supprimé/modifié.
