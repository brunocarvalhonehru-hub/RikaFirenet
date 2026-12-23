POELE RIKA - appli Android personnelle (Rika Firenet)
=====================================================
Fonctions : état (phase, températures), allumer/éteindre (avec confirmation),
consigne, puissance, mode (manuel / auto / confort), planning hebdomadaire,
alertes (erreur, allumage, extinction) toutes les ~15 min.

NON COMPILÉE ET NON TESTÉE : l'API Firenet n'est pas officielle (voir ci-dessous).

COMPILER SANS PC AVEC GITHUB
1. Créez un dépôt GitHub (public ou privé), envoyez TOUT le contenu de ce dossier,
   y compris le dossier caché .github (sur téléphone : « Add file > Upload files »,
   ou installez l'appli GitHub / utilisez le mode « Version pour ordinateur » du navigateur).
2. Onglet « Actions » : le workflow « Compiler l'APK » démarre seul (ou « Run workflow »).
3. Quand il est vert : ouvrez l'exécution > « Artifacts » > téléchargez « apk » (zip) > extraire
   app-debug.apk > l'installer (autoriser « sources inconnues » pour le navigateur / Fichiers).
En cas d'échec rouge, copiez-moi l'erreur.

PREMIÈRE UTILISATION
Réglages : e-mail et mot de passe Rika Firenet + numéro du poêle (visible dans l'adresse
www.rika-firenet.com/web/stove/NUMERO quand vous êtes connecté sur le site). « Enregistrer et tester ».
Les identifiants sont stockés chiffrés sur le téléphone et ne vont qu'à rika-firenet.com.

POINTS À VÉRIFIER (API non officielle)
- Noms des champs de connexion (email / password) et des commandes (onOff, operatingMode,
  targetTemperature, heatingPower, heatingTimeMon1…) : issus de projets communautaires.
- Libellés des phases (statusMainState/SubState) : valeurs courantes, à ajuster.
- Rika peut modifier son service sans préavis.
