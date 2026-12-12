# PrintSearch pour Android

[English](README.md) · **Français** · [Deutsch](README.de.md)

Compagnon Android natif de [PrintSearch](https://github.com/Print-lab/PrintSearch) : une seule barre de recherche pour les modèles d'impression 3D de **Thingiverse, Printables, MakerWorld, Thangs, Cults et MyMiniFactory**. Kotlin + Jetpack Compose, GPL-3.0.

L'interface, les couleurs (clair et sombre), les textes (anglais, français, allemand) et les icônes de sites viennent du `web/index.html` de l'application de bureau ; les fournisseurs sont des portages de ses `src/providers`. Elle a été développée avec l'aide d'une IA et testée par son auteur sur un vrai appareil (builds debug et release signée).

## Fonctionnalités

- Recherche simultanée sur les six sites ; les résultats s'affichent site par site, entrelacés, dès que chacun répond.
- Filtres : sites, prix (tous / gratuit / payant), tri (pertinence / likes / téléchargements), minimum de likes et de téléchargements, résultats par site (6 à 100). Ils sont dans une feuille du bas avec de grandes zones tactiles ; le nombre de filtres actifs s'affiche sur le bouton. Changer un filtre ne demande jamais de nouvelle requête.
- **Favoris (★) et collections**, comme dans PrintSearch 0.3.5 : chaque carte a un bouton ★ et un bouton 📁 pour mettre le modèle dans une ou plusieurs de vos collections (à créer sur place). La page **★ Ma bibliothèque** (à côté du bouton réglages) liste les favoris et chaque collection, avec un champ de filtre, renommer / supprimer, *Retirer de cette collection* et un bouton **Exporter (JSON)**. Tout est enregistré sur le téléphone (`library.json`, jusqu'à 10 000 modèles et 200 collections), garde le titre, l'auteur, l'image, le prix et les compteurs vus à l'enregistrement, et reste lisible hors ligne. Cela marche dans les deux modes de recherche.
- Historique des recherches (facultatif, effaçable), cache des résultats pendant 10 minutes, pagination « Charger plus ».
- Thème clair et sombre selon le système, même palette que l'application de bureau.
- Langue choisie dans les Paramètres sur toutes les versions d'Android : anglais, français ou allemand (ou la langue du système).
- Deux modes de recherche, voir ci-dessous.

## Modes de recherche (Paramètres)

- **Rechercher sur ce téléphone** : l'application interroge elle-même les sites.
- **Se connecter à un serveur PrintSearch** : l'application appelle `GET /api/search` de votre serveur PrintSearch (application de bureau ou sans écran). Aucune clé n'est nécessaire sur le téléphone : ce sont les clés et le navigateur du serveur qui servent. Sur le serveur, lancez PrintSearch avec `PRINTSEARCH_BIND=0.0.0.0` et ajoutez l'adresse utilisée par le téléphone à `PRINTSEARCH_ALLOWED_HOSTS`. Le port du serveur (8787) est fixe et peut être omis dans l'application. Les autres ordinateurs peuvent seulement chercher : jetons et likes restent sur le serveur. Le `http://` simple n'est accepté que sur un réseau local (plages privées, loopback et CGNAT, `.local`, noms sans point) ; sinon `https://` est exigé. *Tester la connexion* affiche la version du serveur et les sites qui y ont une clé.

L'application n'envoie que `q`, `sites`, `limit` et `page`. Le serveur rejette toute autre valeur de `price` (`all|free|paid`) ou de `sort` avec une erreur HTTP 400, et le filtrage et le tri se font de toute façon sur le téléphone.

## Sites (mode autonome)

| Site | Méthode | Prérequis |
|---|---|---|
| Thingiverse | API officielle, sinon le site lu dans une WebView | App Token (facultatif) |
| Printables | GraphQL non officiel (`searchPrints2`) | rien |
| MakerWorld, Thangs | page de résultats lue dans une WebView hors écran | rien (un anti-robot peut la bloquer) |
| Cults | GraphQL officiel, auth Basic | nom d'utilisateur + clé d'API |
| MyMiniFactory | API v2 officielle | clé d'API |

Les sites à clé sont ignorés, avec un avis, tant qu'aucune clé n'est enregistrée (en mode serveur, la clé est l'affaire du serveur). Les clés sont chiffrées avec une clé du Keystore Android (AES-256-GCM) et masquées dans les messages d'erreur.

## Compilation

Chaîne d'outils : Android Studio avec **AGP 9.4.0**, **Gradle 9.6.0**, JDK 17 ou plus récent (le JDK fourni avec Android Studio convient), Compose BOM 2026.08.00, `compileSdk` 37 (Studio propose d'installer la SDK Platform 37), Kotlin intégré (pas de plugin `kotlin-android`). `minSdk` 26 (Android 8.0), `targetSdk` 36.

1. Ouvrez ce dossier dans Android Studio. S'il manque le jar du wrapper Gradle, laissez Studio synchroniser ou lancez `gradle wrapper --gradle-version 9.6.0`.
2. Lancez sur un appareil ou un émulateur, ou `./gradlew assembleDebug`.

Une build debug est plusieurs fois plus lente qu'une build release. Pour juger la vitesse, choisissez *Build → Select Build Variant → release*.

Dépannage :

- *SDK location not found* : créez `local.properties` à côté de `settings.gradle.kts` avec `sdk.dir=/chemin/vers/Android/Sdk` (Studio le fait normalement à l'ouverture du projet).
- *Invalid Gradle JDK configuration / Undefined java.home on gradle/config.properties* : Studio garde le JDK Gradle du projet dans `gradle/config.properties`. Choisissez un JDK 17+ dans *Paramètres → Build Tools → Gradle → Gradle JDK* (par exemple le `jbr` intégré), ou ajoutez `java.home=/chemin/vers/jdk` à ce fichier. Ces deux fichiers sont propres à la machine et ignorés par git.

## Signer une version release

Le type de build `release` est signé avec la clé de debug pour se lancer directement depuis Android Studio. Pour distribuer un APK, créez votre propre clé (*Build → Generate Signed App Bundle / APK*) et gardez le keystore et son mot de passe **hors du dépôt** : sans cette clé, les utilisateurs ne pourront plus mettre à jour par-dessus votre version. Augmentez `versionCode` et `versionName` dans `app/build.gradle.kts` avant chaque publication.

## Sécurité et robustesse

- Clés : chiffrées avec une clé du Keystore Android ; si le Keystore est indisponible, elles restent en mémoire uniquement et les Paramètres affichent un avertissement. Sauvegardes désactivées.
- Réseau : réponses limitées à 5 Mo, redirections https vers http refusées, appels annulés avec la recherche.
- Les données des sites et des serveurs sont assainies : seuls les liens http(s) peuvent s'ouvrir, les miniatures passent en https (sauf depuis un serveur local).
- Lecteur WebView (MakerWorld, Thangs, Thingiverse sans jeton) : https uniquement, navigation limitée au site, pas d'accès aux fichiers, pas de pont JavaScript, Safe Browsing activé, deux WebViews au maximum gardées en réserve et libérées après une minute d'inactivité.

## Limites

- MakerWorld et Thangs sont lus depuis leurs pages web : une WebView Android n'est pas le Chrome sans interface de l'application de bureau, donc ces sites peuvent être plus lents que les autres ou bloqués par un anti-robot, et une refonte du site peut les casser.
- Non implémenté (bureau uniquement) : likes et collections *sur les sites* (Thingiverse, Printables), import d'un fichier de bibliothèque, connexion OAuth, vérification de mise à jour, console et journaux. L'export de la bibliothèque utilise le format JSON propre à l'application, pas forcément celui du `library.json` du bureau.
- Testée par son auteur sur un seul appareil ; d'autres appareils et versions d'Android peuvent se comporter autrement. Ouvrez une issue avec le message d'erreur affiché dans l'application.

## Mentions légales

Sans affiliation avec Thingiverse, Printables, MakerWorld, Thangs, Cults ou MyMiniFactory. Respectez la licence de chaque modèle. Publiée sous GPL-3.0, comme le projet principal (voir `LICENSE`).
