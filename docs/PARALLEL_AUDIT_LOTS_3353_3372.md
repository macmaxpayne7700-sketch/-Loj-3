# Groupe 3353–3372 — transfert cohérent des captures en attente

Date : 16/12/2026
Branche : `android/rebuild-from-main`
Nature : analyse documentaire ciblée à partir de `docs/CLOUD_BACKUP_AUDIT.md` (lots 409–415 et 1853–1892). Aucun code applicatif modifié.

## Constat vérifié dans l'audit de référence
Le ZIP transfère les analyses déjà enregistrées dans les profils et les images qui leur sont référencées. Il n'embarque pas la file `pending_background_analyses`, les captures en attente d'OCR, celles en quarantaine ni les fichiers temporaires non référencés. Cette exclusion est volontaire pour éviter de copier une capture en cours d'écriture ou un élément orphelin.

## Risque fonctionnel
Un utilisateur qui change d'appareil peut retrouver ses profils et analyses terminées sans retrouver une capture dont le traitement n'était pas achevé au moment de l'export. Il ne faut donc pas présenter le ZIP comme un transfert de toutes les tâches de capture en cours.

## Conception sûre proposée — à implémenter après inspection du code source
1. Définir un snapshot cohérent de la file sous le même mécanisme de verrouillage/génération que les sauvegardes et restaurations.
2. N'inclure que les éléments stables : fichier fermé, taille plafonnée, empreinte SHA-256 vérifiée, identifiant stable, profil propriétaire, état et horodatage.
3. Exclure les éléments en cours d'écriture, invalides, orphelins ou dont le profil propriétaire ne peut pas être confirmé ; ne jamais les supprimer sur l'appareil source.
4. Restaurer les éléments dans une zone privée temporaire, revalider taille/hash/identité, puis publier atomiquement la file et les fichiers.
5. Préserver l'idempotence : une même capture ne doit pas être planifiée deux fois après import ou reprise ; un état « déjà traité » ne doit pas redevenir « à traiter ».
6. Si le format ZIP évolue, versionner le manifeste et conserver la lecture des anciennes versions. En cas d'échec, l'état existant de la tablette doit rester intact.
7. Ajouter des tests de snapshot concurrent, fichier incomplet, hash invalide, profil absent, import interrompu, doublon et reprise après redémarrage.

## Décision de ce groupe
- Le transfert des captures en attente reste **non implémenté / à concevoir**.
- Ne pas ajouter les fichiers d'inbox bruts au ZIP et ne pas relancer automatiquement des analyses sans état/idempotence.
- La prochaine passe de code devra d'abord localiser les modèles et magasins exacts de file, vérifier leurs transactions et leur compatibilité avec le verrou de sauvegarde, puis proposer un format de manifeste versionné.
- Aucun changement de code ne peut être justifié sans cette inspection des chemins réels et de leurs tests.

## Validation et protection
- Audit documentaire réalisé à partir du rapport cloud existant ; pas de test exécuté.
- Aucun build, compilation, lint, APK ou workflow Actions lancé.
- Aucune capture, archive, profil, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.
