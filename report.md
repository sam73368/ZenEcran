# Résultats des tests émulateur

## Limite quotidienne (1 min sur Faux Instagram)
- ✅ bloqué après 59 s d'utilisation
- ✅ retour à l'accueil
    12-07 03:59:06.425  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:11.447  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:16.464  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:21.482  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:26.500  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:31.518  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:36.534  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    12-07 03:59:41.578  6728  6728 I ZenEcran: FG fenetre=com.instagram.android journal=com.instagram.android evenement=com.instagram.android
    services d'accessibilité activés : com.zenecran/com.zenecran.service.GuardService
    12-07 03:59:33.527  6728  6755 I ZenEcran: USAGE pkg=com.instagram.android journal=53225 interne=49176
    12-07 03:59:37.540  6728  6755 I ZenEcran: USAGE pkg=com.instagram.android journal=57239 interne=53189
    12-07 03:59:41.581  6728  6755 I ZenEcran: USAGE pkg=com.instagram.android journal=61279 interne=57203

## Plage horaire (toute la journée)
- ✅ bloqué par la plage horaire
- ✅ retour à l'accueil
- ✅ écran de blocage affiché
- ✅ pas de blocage hors de la plage

## Mode concentration
- ✅ Faux Facebook bloqué pendant la concentration

## Contenus (Reels, Stories)
- ✅ Reels Instagram détecté et bloqué
- ✅ Reels Instagram : action « redirect » (reste dans l'appli)
- ✅ Reels Instagram : toujours dans l'appli
- ✅ Reels Instagram fermé
- ✅ Stories Instagram détecté et bloqué
- ✅ Stories Instagram : action « back » (reste dans l'appli)
- ✅ Stories Instagram : toujours dans l'appli
- ✅ Stories Instagram fermé
- ✅ Stories Facebook détecté et bloqué
- ✅ Stories Facebook : action « back » (reste dans l'appli)
- ✅ Stories Facebook : toujours dans l'appli
- ✅ Stories Facebook fermé
- ✅ Onglet Reels Facebook détecté et bloqué
- ✅ Onglet Reels Facebook : action « redirect » (reste dans l'appli)
- ✅ Onglet Reels Facebook : toujours dans l'appli
- ✅ Onglet Reels Facebook fermé
- ✅ Lecteur Reels Facebook (structure) détecté et bloqué
- ✅ Lecteur Reels Facebook (structure) : action « back » (reste dans l'appli)
- ✅ Lecteur Reels Facebook (structure) : toujours dans l'appli
- ✅ Lecteur Reels Facebook (structure) fermé

## Snapchat : onglets Stories et Spotlight renvoyés vers le Chat
- ✅ l'onglet Chat reste utilisable
- ✅ onglet Stories détecté, renvoi vers le Chat
- ✅ Faux Snapchat est revenu sur le Chat
- ✅ appui sur Spotlight renvoyé vers le Chat
- ✅ revenu sur le Chat après Spotlight

## Destination choisie
- ✅ Stories → onglet Appareil (destination choisie)
- ✅ « Quitter l'appli » renvoie à l'écran d'accueil du téléphone

## Bulle de capture
- ✅ blocage de contenu en pause pendant la capture
- ✅ bulle affichée (280 241)
- ✅ capture enregistrée : id=c1796616103139 pkg=com.snapchat.android elements=18 image=true
- ✅ l'inspecteur de Zen Écran s'est ouvert

## Blocage limité à certaines heures
- ✅ Reels permis hors des heures choisies

## Pas de faux positif
- ✅ les accueils Instagram et Facebook restent utilisables

## Budget (1 min de Reels par jour)
- ✅ Reels bloqués après 61 s (budget respecté)

## Interface (captures)
- ✅ l'interface s'ouvre et navigue sans planter

## Plantages
- ✅ aucun plantage de Zen Écran

**Total : 43 réussis, 0 échoués**
