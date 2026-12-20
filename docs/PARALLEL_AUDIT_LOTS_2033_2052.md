# Lots 2033–2052 — récupération des synchronisations secondaires interrompues

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Modifications

### 1. Récupération sûre d'un statut abandonné
Ajout de `CloudProfileSyncStatusStore.requeueStaleSyncing(profileId, accountId, staleBeforeMs)`.
- Ne lit et ne modifie que la clé du profil et du compte attendus.
- Ne transforme que l'état `SYNCING` plus ancien que le seuil.
- Persiste `QUEUED`, un nouvel horodatage et un message de reprise par commit synchrone.
- Ne change rien si le statut est récent, absent, malformé, d'un autre compte ou déjà dans un autre état.

### 2. Déclenchement depuis l'écran cloud
Pendant l'actualisation de statut (toutes les deux secondes pendant que la carte est affichée), l'écran :
- calcule un seuil de 15 minutes ;
- examine les statuts des profils locaux ;
- exclut expressément le profil actif ;
- reprogramme le Worker du compte connecté uniquement si au moins un marqueur secondaire a été effectivement récupéré.

Le statut passe d'abord durablement à `QUEUED`. Le Worker existant reprend ensuite les profils secondaires autorisés avec ses contrôles de session, d'ownership et de CAS.

### 3. Tests ajoutés
- Récupération seulement après le seuil.
- Isolation par compte.
- Aucun changement pour un statut récent ou déjà récupéré.
- Câblage UI, seuil de 15 minutes et exclusion du profil actif.

## Limites
- Le profil actif reste synchronisé par Compose ; il n'est pas repris par cette logique.
- Une outbox durable pour le profil actif après fermeture forcée reste à concevoir.
- Aucun changement Supabase, aucun remplacement ni suppression de profil.
- Tests ajoutés mais non exécutés ; pas de build, lint, Actions ou APK.
