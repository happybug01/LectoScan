# LectoScan

Application Android qui ne se contente pas de photographier des pages : elle **extrait le texte proprement** (OCR embarqué, même sur des photos un peu floues) et le remet en forme dans le format choisi (**TXT, PDF ou DOCX**), avec les images, tableaux et statistiques conservés à leur place.

## Fonctionnement

- **Mode Livre** : on cadre la **double page ouverte** ; l'application détecte la gouttière centrale, coupe la photo en deux pages (gauche/droite, dans le bon ordre) et enregistre les deux pages d'un coup, comme on tourne les pages d'un livre.
- **Mode Document** : une page à la fois.
- **Capture automatique « vrai lecteur »** : la caméra analyse les images en continu ; dès que le texte est détecté, stable et suffisamment net, la photo est prise toute seule.
- **Contrôle qualité à chaque page** : après chaque capture, l'OCR vérifie que le texte est bien extrait (nombre de caractères, blocs détectés, score de netteté). Si la qualité est insuffisante, l'appli le signale et propose de reprendre la photo — ou de garder quand même. Quand c'est bon, un bandeau indique **« vous pouvez tourner la page »**.
- **Sauvegarde en temps réel** : chaque page est écrite immédiatement sur le disque (image) et en base (texte + positions) dans une transaction. Crash, batterie vide, fermeture de l'appli : on **reprend exactement où on en était** depuis l'accueil (bouton « Reprendre »).
- **Annulation sécurisée** : annuler un scan l'envoie en **corbeille** (restaurable pendant 7 jours, purge automatique ensuite), donc une erreur ne fait pas tout perdre.
- **Mise à jour in-app** : sur l'accueil, « Vérifier les mises à jour » interroge la dernière release GitHub ; si une nouvelle version existe, un appui télécharge l'APK en arrière-plan (barre de progression) puis lance l'installation. Aucun téléchargement si l'app est déjà à jour. (Android exige l'APK complet signé pour une mise à jour, donc pas de téléchargement partiel possible ; la vérification, facultative, ne contacte que GitHub et n'envoie aucune donnée personnelle.)
- **Export propre** :
  - `.txt` : texte nettoyé (césures supprimées, espaces normalisées), pages séparées par des sauts de page ;
  - `.pdf` : chaque page scannée devient une page A4 fidèle à la feuille (image nettoyée noir/blanc avec images/graphiques à leur place) + texte OCR superposé aux coordonnées d'origine pour un rendu net ;
  - `.docx` : images des pages intégrées + texte reconnu en vrais paragraphes éditables, espacés selon la mise en page.
  - L'export se fait dans `Téléchargements/LectoScan/`.

## Traitement d'image (photos floues)

Avant l'OCR : redimensionnement, **contraste automatique** (étirement d'histogramme), **netteté par masque flou**, **recadrage automatique** sur le contenu. Un **score de flou** (variance du Laplacien) évalue chaque photo. Pour l'export « document propre » : niveaux de gris + **seuillage adaptatif** (robuste aux ombres d'un livre ouvert).

## Stack technique

- Kotlin, Jetpack Compose, Material 3
- CameraX (aperçu + `ImageCapture` + `ImageAnalysis`)
- ML Kit Text Recognition (modèle Latin **embarqué** dans l'APK → OCR 100 % hors-ligne, reconnaît le français)
- Room (SQLite) pour la persistance immédiate page par page
- `PdfDocument` (PDF) et génération OOXML à la main (DOCX), zéro dépendance d'export externe

## Build de l'APK

Prérequis : JDK 17 + Android Studio (ou SDK Android avec `ANDROID_HOME` renseigné).

```bash
# Génère le wrapper si le jar n'est pas présent, puis compile :
gradle wrapper        # à faire une seule fois si gradle-wrapper.jar manque
./gradlew assembleDebug
# APK : app/build/outputs/apk/debug/LectoScan.apk
./gradlew assembleRelease   # APK signé à configurer (keystore) pour diffusion
```

Ouvrir simplement le dossier dans Android Studio fonctionne aussi (Gradle 8.7, AGP 8.5.2, Kotlin 2.0.21, `compileSdk 34`, `minSdk 26`).

## Compatibilité

**Android 9 (API 28) jusqu'au dernier Android.** `minSdk = 28` dans `app/build.gradle.kts` ; `targetSdk = 34` fonctionne tel quel sur les Android récents (rétro-compatibilité assurée par le système).

Cette compatibilité est **protégée automatiquement pour toutes les futures versions de l'app** :
- la CI échoue si `minSdk` descend sous 28 (garde-fou `minSdk >= 28`) ;
- la CI fait tourner `./gradlew :app:lintDebug` avec `checkOnly("NewApi", "InlinedApi")` : toute utilisation d'une API supérieure à 28 sans garde `Build.VERSION.SDK_INT` fait échouer le build ;
- les accès stockage sont déjà bifurqués : MediaStore `Downloads` (API 29+) avec `IS_PENDING`, sinon `MediaStore.Files` + `WRITE_EXTERNAL_STORAGE` (Android 9 uniquement, `maxSdkVersion="28"`).

## APK prêt à l'emploi

Les APK compilés par la CI sont dans le dépôt : [`apk/LectoScan.apk`](apk/LectoScan.apk) (installable directement, Android 8.0+) et [`apk/LectoScan-release-unsigned.apk`](apk/LectoScan-release-unsigned.apk) (à signer pour diffusion).

## CI / APK compilé automatiquement

Un workflow GitHub Actions (`.github/workflows/build-apk.yml`) tourne à chaque push/PR :
- exécute les **tests unitaires** (`./gradlew testDebugUnitTest`) ;
- compile **l'APK debug et l'APK release (non signé)** ;
- publie les APK en **artefact** téléchargeable (onglet *Actions* → run → *lectoscan-apk*) et le rapport de tests (*unit-test-report*).

Lien direct du dernier run : onglet [Actions](https://github.com/happybug01/LectoScan/actions/workflows/build-apk.yml) du dépôt.

## Tests

Suite de tests unitaires (JUnit 4 + Robolectric pour `Bitmap`/`Rect`) couvrant le nettoyage du texte, le contrôle qualité OCR, la détection de double page, le aller-retour JSON des blocs, le prétraitement d'image (flou, contraste, seuillage, recadrage, niveaux de gris, netteté), les exporteurs TXT/DOCX, les formats d'export et les titres de session livre (partie vs livre complet avec couvertures) :

```bash
./gradlew testDebugUnitTest
# rapport : app/build/reports/tests/testDebugUnitTest/index.html
```

## Structure

```
app/src/main/java/com/lectoscan/
├── LectoScanApp.kt            # Application + purge automatique de la corbeille
├── MainActivity.kt            # Navigation (accueil / caméra / corbeille / export)
├── di/AppContainer.kt         # Instanciation base + repository + moteur OCR
├── data/                      # Room : sessions, pages, DAO, repository (sauvegarde temps réel)
├── scan/                      # OCR ML Kit, prétraitement image, qualité, détection double page
├── export/                    # Exporteurs TXT / PDF / DOCX
├── util/                      # Nettoyage du texte, cible MediaStore
└── ui/                        # Compose : accueil, caméra auto, corbeille, export
```

## Permissions

- `CAMERA` : demandée à l'exécution.
- `WRITE_EXTERNAL_STORAGE` : uniquement sur Android 8.0 et moins (les exports passent par MediaStore `Downloads` sinon).
