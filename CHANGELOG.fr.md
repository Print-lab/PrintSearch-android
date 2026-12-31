# Journal des modifications

[English](CHANGELOG.md) · **Français** · [Deutsch](CHANGELOG.de.md)

## 0.6.0 (depuis la 0.5.0)

PrintSearch pour Android rattrape PrintSearch 0.6.0 pour tout ce qui a un sens sur un téléphone.

### Ajouté

- **Clé d'API pour un serveur PrintSearch.** *Paramètres → Se connecter à un serveur PrintSearch → Clé d'API.* Créez la clé sur l'ordinateur (*Paramètres → Clé API et MCP*, PrintSearch 0.6.0 ou plus récent) et saisissez-la dans l'application : le téléphone cherche alors comme votre compte, avec vos propres connexions, même si le serveur a des comptes, et la clé n'ouvre rien d'autre. Elle est envoyée dans `Authorization: Bearer`, chiffrée avec une clé du Keystore Android, masquée dans les messages d'erreur et jamais exportée. Un serveur plus ancien que la 0.6.0 l'ignore simplement.
- **Thème.** *Paramètres → Général → Thème :* système (par défaut), clair ou sombre.
- **Couleur principale.** *Paramètres → Général :* les six couleurs de l'application de bureau ou n'importe quel `#rrggbb`. La couleur est adaptée pour rester lisible sur le fond, avec le même calcul que le bureau, et le texte posé dessus passe du blanc au noir si besoin.
- **Bouton Partager** sur chaque résultat : la feuille de partage du système avec le titre et le lien.
- **Interrupteurs** à la place des cases à cocher pour les réglages oui/non (historique de recherche, options d'import, inclure la bibliothèque dans un export). Les cases restent pour choisir des collections dans une liste.
- **Les sites décochés restent décochés** après un redémarrage de l'application.

### Modifié

- Sous chaque résultat, **Ouvrir**, **Collections** et **Partager** sont trois boutons-icônes de même largeur. Le bouton texte « Open » était écrasé à une lettre par ligne dans la grille à deux colonnes.
- Un serveur qui répond HTTP 401 ou 403 obtient maintenant un message qui dit quoi faire (créer et saisir une clé d'API, ou activer *Accès réseau* sur l'ordinateur). Le texte d'aide des paramètres du serveur explique la clé d'API.

### Non repris (bureau uniquement)

- Le serveur MCP, la création de comptes et la connexion par mot de passe (la clé d'API la remplace pour chercher), les boutons J'aime et Collection en ligne et l'option pour les masquer, et la disposition des sites sur une seule ligne sur grand écran.

### Technique

- `versionName` 0.6.0, `versionCode` 6.
