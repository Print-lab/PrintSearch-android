# PrintSearch pour Android

[English](README.md) · **Français** · [Deutsch](README.de.md)

Compagnon Android natif de [PrintSearch](https://github.com/Print-lab/PrintSearch) : une seule barre de recherche pour les modèles d'impression 3D de **Thingiverse, Printables, MakerWorld, Thangs, Cults et MyMiniFactory**. Kotlin + Jetpack Compose, GPL-3.0. La langue de l'application se choisit dans les Paramètres sur toutes les versions d'Android (anglais, français, allemand). L'interface, les couleurs (clair/sombre), les textes (anglais, français, allemand) et les icônes de sites viennent du `web/index.html` de l'application de bureau ; les fournisseurs sont des portages de ses `src/providers/*.rs`.

> Codé avec l'aide d'une IA. **Pas encore compilé ni exécuté sur un appareil.** Sans affiliation avec les sites ; respectez la licence de chaque modèle.

## Compilation

Chaîne d'outils : Android Studio avec **AGP 9.4.0**, **Gradle 9.6.0**, JDK 17 ou plus récent (le JDK fourni avec Android Studio convient), Compose BOM 2026.08.00, `compileSdk` 37 (Studio propose d'installer la SDK Platform 37), Kotlin intégré (plus de plugin `kotlin-android`).

1. Ouvrez ce dossier dans Android Studio. S'il manque le jar du wrapper Gradle, laissez Studio synchroniser ou lancez `gradle wrapper --gradle-version 9.6.0`.
2. Lancez sur un appareil/émulateur (Android 8.0+), ou `./gradlew assembleDebug`.
3. Copiez le fichier `LICENSE` (GPL-3.0) du dépôt principal dans ce dossier.

Performance : une build **debug** est plusieurs fois plus lente qu'une build release (aucune optimisation, surcoût de Compose en debug). Pour juger la vitesse de démarrage, choisissez *Build → Select Build Variant → release* (elle est signée avec la clé de debug et se lance directement depuis Studio).

### « Invalid Gradle JDK configuration found / Undefined java.home on gradle/config.properties »

Android Studio garde le JDK Gradle du projet dans `gradle/config.properties` (`java.home=...`, propre à la machine, ignoré par git). L'avertissement signifie que ce fichier n'a pas de `java.home`. Deux solutions :

- *Paramètres → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK* : choisissez un JDK 17+ (par exemple le `jbr` intégré), puis synchronisez ; Studio réécrit le fichier ; ou
- modifiez `gradle/config.properties` et ajoutez la ligne `java.home=/chemin/vers/jdk` (sous Linux, le JDK fourni avec Studio est en général `<dossier d'Android Studio>/jbr`).

## Deux modes de recherche (Paramètres)

- **Rechercher sur ce téléphone** : l'application interroge elle-même les sites.
- **Se connecter à un serveur PrintSearch** : l'application appelle `GET /api/search` de votre serveur (application de bureau ou sans écran). Aucune clé n'est nécessaire sur le téléphone. Sur le serveur, lancez PrintSearch avec `PRINTSEARCH_BIND=0.0.0.0` et ajoutez l'adresse utilisée par le téléphone à `PRINTSEARCH_ALLOWED_HOSTS` ; le port est fixe (8787) et peut être omis dans l'application. Les autres ordinateurs peuvent seulement chercher : jetons et likes restent sur le serveur. Le `http://` simple n'est accepté que sur un réseau local.

L'application n'envoie que `q`, `sites`, `limit` et `page` : le serveur rejette toute autre valeur de `price` (`all|free|paid`) ou de `sort` avec une erreur HTTP 400, et le filtrage/tri se fait de toute façon sur le téléphone, donc changer un filtre ne demande pas de nouvelle requête.

## Sites (mode autonome)

| Site | Méthode | Prérequis |
|---|---|---|
| Thingiverse | API officielle, sinon le site lu dans une WebView | App Token (facultatif) |
| Printables | GraphQL non officiel (`searchPrints2`) | rien |
| MakerWorld, Thangs | page de résultats lue dans une WebView hors écran | rien (un anti-robot peut la bloquer) |
| Cults | GraphQL officiel, auth Basic | nom d'utilisateur + clé d'API |
| MyMiniFactory | API v2 officielle | clé d'API |

Les sites à clé sont ignorés, avec un avis, tant qu'aucune clé n'est enregistrée. Les clés sont chiffrées avec une clé du Keystore Android et sont masquées dans les messages d'erreur.

## Sécurité et robustesse

- Clés : chiffrées avec une clé du Keystore Android (AES-256-GCM ; la bibliothèque security-crypto, dépréciée, n'est plus utilisée, donc les clés enregistrées avec la version 0.1 sont à ressaisir) ; si le Keystore est indisponible, elles restent en mémoire et les Paramètres affichent un avertissement. Sauvegardes désactivées.
- Réseau : réponses limitées à 5 Mo, redirections https→http refusées, appels annulés avec la recherche ; serveurs en `http://` seulement sur plages privées/loopback/CGNAT, `.local` ou noms sans point.
- Les données des sites/serveurs sont assainies : seuls les liens http(s) s'ouvrent ; les miniatures passent en https (sauf serveur local).
- Lecteur WebView : https uniquement, navigation limitée au site, pas d'accès fichiers, pas de pont JS, Safe Browsing activé.
- Résultats mis en cache 10 minutes (60 entrées) ; *Paramètres → Avancé* vide le cache.

## Non vérifié

- Rien n'a été compilé ni exécuté sur un appareil.
- Le lecteur WebView (MakerWorld, Thangs, repli Thingiverse) reprend le script d'extraction du bureau, mais une WebView Android n'est pas un Chrome sans interface : mise en page, chargement différé et anti-robots peuvent se comporter autrement.
- Non implémenté : like / ajout à une collection, connexion OAuth, vérification de mise à jour, console et journaux.
