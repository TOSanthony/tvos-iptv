# tvOS IPTV

Lecteur IPTV pour Android TV et Google TV, avec une interface façon tvOS (thème clair ou sombre).
Il lit votre liste **Xtream Codes** (serveur, utilisateur, mot de passe) ou un lien **M3U / M3U8**.
Il ne contient aucune chaîne : il lit ce que donne votre propre abonnement.

## Installer

1. Une seule fois : `bash tools/make-release-key.sh` crée la clé qui signe l'application et l'ajoute aux secrets du dépôt
   (ou suivez ce que le script affiche).
2. Chaque envoi sur `main` compile l'APK. Il apparaît dans *Releases* (`TvosIPTV.apk`).
3. Sur la TV (débogage USB activé) : `adb connect <IP>:5555` puis `adb install -r TvosIPTV.apk`.
   Sans la clé, l'APK est seulement dans *Actions > la dernière exécution > Artifacts*.

## Étapes

1. Connexion, onglets, chaînes en direct, lecteur, thèmes, réglages. (fait)
2. Films et séries.
3. Guide des programmes (EPG).
4. Recherche, profils, favoris.
