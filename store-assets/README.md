# Visuels de présentation LectoScan (stores)

Régénérer : `pip install pillow matplotlib` puis `python3 generate_assets.py`

| Fichier | Taille | Usage |
|---|---|---|
| `icon_512.png` | 512×512 | Icône app (Google Play, obligatoire) |
| `feature_graphic_1024x500.png` | 1024×500 | Image de présentation (obligatoire Play) |
| `promo_graphic_180x120.png` | 180×120 | Promo legacy (optionnel) |
| `phone_1..4_*_1080x1920.png` | 1080×1920 | Captures téléphone (2 à 8 requises) |
| `tablet_1..2_*_1920x1200.png` | 1920×1200 | Captures tablette 10" (optionnel) |

Textes de fiche : `store-listing-fr.md`, `store-listing-en.md`.

## Upload Google Play Console
1. Fiche de l'app → graphismes : icône 512, feature graphic 1024×500, 2–8 captures
   téléphone (9:16 ou 16:9), captures tablette si dispo.
2. Textes : copier depuis `store-listing-fr.md`.
3. APK/AAB signé requis pour la publication (le `LectoScan-release-unsigned.apk`
   sert uniquement aux tests internes) : créer un keystore dans Android Studio
   (Build → Generate Signed Bundle/APK) puis uploader l'AAB signé.

## Upload App Store Connect (si iOS plus tard)
Captures par taille d'écran requises (6,7", 6,5", 5,5"…) — à produire depuis un
simulateur ou un appareil réel.
