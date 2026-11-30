# Pack de soumission — LectoScan v1.0

Tout est pré-rempli pour soumettre l'APK sur les sites de dépôt d'APK (APKPure, Uptodown, APKMirror) et plus tard sur les vrais stores (Google Play, Galaxy Store).

## 1. Infos de l'app

- **Nom** : LectoScan
- **Package** : `com.lectoscan`
- **Version** : 1.0 (versionCode 1)
- **Android min** : 9 (API 28) — fonctionne jusqu'aux dernières versions (targetSdk 34)
- **APK à soumettre** (signé, installable) :
  https://github.com/happybug01/LectoScan/releases/download/v1.0.0/LectoScan.apk
  (107 218 983 octets ≈ 102 Mo)
- **Page de la release** : https://github.com/happybug01/LectoScan/releases/tag/v1.0.0
- **Catégorie** : Productivité
- **Âge** : tout public | **Publicités** : non | **Achats in-app** : non | **Compte requis** : non
- **Données** : 100 % hors-ligne, aucune donnée collectée ni envoyée, stockage local uniquement

## 2. Textes de la fiche (copier-coller)

**Titre (max 30)** : `LectoScan`

**Description courte FR (max 80)** :
`Scannez livres et documents : le texte extrait proprement, même flou.`

**Description courte EN (max 80)** :
`Scan books & documents: clean extracted text, even from blurry photos.`

**Description longue FR** (voir `store-listing-fr.md`) : Livres en double page avec détection auto, choix « livre en entier » (couvertures incluses) ou « partie du livre » ; documents page par page ; photo automatique dès que la page est nette (sinon on vous demande de la refaire) ; fonctionne même sur photo un peu floue ; sauvegarde à chaque page (reprise après crash/batterie) ; annulation = corbeille restaurable 7 jours ; export TXT / PDF (mise en page identique à la feuille, images et tableaux en place) / DOCX ; 100 % hors-ligne ; Android 9+.

**Description longue EN** (voir `store-listing-en.md`) : idem en anglais.

**Nouveautés (v1.0)** : première version — scan de livres (double page) et documents, OCR sur l'appareil, export TXT/PDF/DOCX, sauvegarde automatique page par page.

## 3. Assets (liens directs, branche vibe/lectoscan-60b6df)

Base : `https://raw.githubusercontent.com/voiture2307/LectoScan/vibe/lectoscan-60b6df/store-assets/`

- Icône 512 : `icon_512.png`
- Feature graphic 1024x500 : `feature_graphic_1024x500.png`
- Promo 180x120 : `promo_graphic_180x120.png`
- Captures téléphone 1080x1920 : `phone_1_home_1080x1920.png`, `phone_2_choix_livre_1080x1920.png`, `phone_3_camera_1080x1920.png`, `phone_4_export_1080x1920.png`
- Captures tablette 1920x1200 : `tablet_1_home_1920x1200.png`, `tablet_2_camera_1920x1200.png`

Dossier complet (aperçu visuel) : https://github.com/voiture2307/LectoScan/tree/vibe/lectoscan-60b6df/store-assets

## 4. Procédure par site

### APKPure — https://apkpure.com/submit-apk
1. Ouvrir la page, déposer `LectoScan.apk` (ou coller l'URL de la release).
2. Renseigner : nom `LectoScan`, « What's new » = nouveautés v1.0 ci-dessus.
3. Soumettre → review manuelle par l'équipe APKPure (chaque APK est vérifié avant publication).

### Uptodown — uploader l'APK sur https://uptodown.com
1. Compte développeur (gratuit) → « Upload app ».
2. Uploader `LectoScan.apk`, remplir nom + description courte/longue (FR), catégorie Productivité.
3. Ajouter icône 512 + captures téléphone (liens ci-dessus, ou fichiers téléchargés depuis GitHub).
4. Publier → scan VirusTotal + review éditoriale.

### APKMirror — https://www.apkmirror.com/apk-upload/
1. Remplir « Your name » (public) + « Your email » (privé) + « What's new ».
2. Déposer `LectoScan.apk` → review manuelle + vérification de la signature.
3. ⚠️ Les nouvelles apps peu connues sont parfois refusées ; réessayer plus tard ou passer par APKPure/Uptodown d'abord.

### Vrais stores (ensuite, pour de vrais installs)
- **Google Play** (25 $ une fois + vérification d'identité) : il faudra un APK **release signé**. Activer « Play App Signing » : uploader l'AAB/APK, Google signe avec sa clé. Le build debug actuel sert pour les sites d'APK.
- **Samsung Galaxy Store** (gratuit, split 80/20 depuis mai 2025) : compte vendeur Samsung, même APK release signé + fiche + captures.
- Créer un **keystore de release** une bonne fois (keytool), le garder précieusement (obligatoire pour toutes les mises à jour).

## 5. Sécurité / bonnes pratiques

- Ne soumettre que l'APK signé venant de la release GitHub officielle.
- Surveiller les clones : si une copie modifiée apparaît sous le nom LectoScan, faire un takedown (DMCA) sur le site concerné.
- Ne jamais publier la clé de signature (keystore) — elle reste locale / dans les secrets CI.
