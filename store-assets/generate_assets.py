#!/usr/bin/env python3
"""Génère les visuels de présentation de LectoScan pour les stores (Google Play / App Store).

Sorties dans ce dossier :
- icon_512.png                    icône 512x512 (Google Play)
- feature_graphic_1024x500.png    image de présentation 1024x500 (obligatoire Play)
- promo_graphic_180x120.png       promo legacy 180x120 (optionnel)
- phone_1..4_1080x1920.png        captures téléphone 1080x1920 (2 mini, 8 maxi)
- tablet_1..2_1920x1200.png       captures tablette 10" 1920x1200
- store-listing-fr.md / -en.md    textes de la fiche store

Polices : DejaVu via matplotlib (pip install matplotlib), sinon police par défaut.
"""
import os
import glob

from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))

PRIMARY = (21, 101, 192)      # #1565C0
PRIMARY_DARK = (13, 71, 161)
SECONDARY = (0, 131, 143)
BG = (247, 249, 252)
SURFACE = (255, 255, 255)
TEXT = (33, 33, 33)
TEXT_MUTED = (97, 97, 97)
GREEN = (46, 125, 50)


def load_fonts():
    candidates = []
    try:
        import matplotlib
        ttf_dir = os.path.join(os.path.dirname(matplotlib.__file__), "mpl-data", "fonts", "ttf")
        candidates.append(ttf_dir)
    except Exception:
        pass
    candidates += ["/usr/share/fonts/truetype/dejavu"]
    regular = bold = None
    for d in candidates:
        r = os.path.join(d, "DejaVuSans.ttf")
        b = os.path.join(d, "DejaVuSans-Bold.ttf")
        if os.path.exists(r) and regular is None:
            regular = r
        if os.path.exists(b) and bold is None:
            bold = b
    if regular is None:
        regular = "default"
    if bold is None:
        bold = regular
    cache = {}

    def get(size, bold_=False):
        key = (size, bold_)
        if key not in cache:
            path = bold if bold_ and bold != "default" else regular
            cache[key] = ImageFont.truetype(path, size) if path != "default" else ImageFont.load_default(size=size)
        return cache[key]

    return get


FONT = load_fonts()


def text_size(draw, s, font):
    bbox = draw.textbbox((0, 0), s, font=font)
    return bbox[2] - bbox[0], bbox[3] - bbox[1]




def icon_book(d, x, y, size, fill=TEXT):
    d.rectangle((x, y + size * 0.1, x + size, y + size), outline=fill, width=max(2, size // 14))
    d.line((x + size * 0.5, y + size * 0.1, x + size * 0.5, y + size), fill=fill, width=max(2, size // 14))
    d.line((x + size * 0.15, y + size * 0.35, x + size * 0.42, y + size * 0.35), fill=fill, width=max(2, size // 16))
    d.line((x + size * 0.58, y + size * 0.35, x + size * 0.85, y + size * 0.35), fill=fill, width=max(2, size // 16))


def icon_doc(d, x, y, size, fill=TEXT):
    d.rectangle((x, y, x + size, y + size), outline=fill, width=max(2, size // 14))
    d.polygon([(x + size * 0.6, y), (x + size, y + size * 0.4), (x + size * 0.6, y + size * 0.4)], fill=fill)
    for i in range(3):
        yy = y + size * (0.35 + i * 0.2)
        d.line((x + size * 0.15, yy, x + size * 0.85, yy), fill=fill, width=max(2, size // 16))


def icon_trash(d, x, y, size, fill=TEXT):
    d.rectangle((x + size * 0.2, y + size * 0.25, x + size * 0.8, y + size), outline=fill, width=max(2, size // 14))
    d.line((x + size * 0.1, y + size * 0.25, x + size * 0.9, y + size * 0.25), fill=fill, width=max(2, size // 14))
    d.line((x + size * 0.35, y, x + size * 0.65, y), fill=fill, width=max(2, size // 14))


def icon_camera(d, x, y, size, fill=(255, 255, 255)):
    d.rounded_rectangle((x, y + size * 0.25, x + size, y + size), radius=size // 8, outline=fill, width=max(2, size // 14))
    d.rectangle((x + size * 0.3, y, x + size * 0.7, y + size * 0.3), fill=fill)
    d.ellipse((x + size * 0.3, y + size * 0.4, x + size * 0.7, y + size * 0.8), outline=fill, width=max(2, size // 14))


def draw_text_center(draw, box, s, font, fill=TEXT):
    x0, y0, x1, y1 = box
    w, h = text_size(draw, s, font)
    draw.text(((x0 + x1 - w) / 2, (y0 + y1 - h) / 2 - 2), s, font=font, fill=fill)


def wrap(draw, s, font, max_w):
    words = s.split()
    lines, cur = [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if text_size(draw, t, font)[0] <= max_w:
            cur = t
        else:
            if cur:
                lines.append(cur)
            cur = w
    if cur:
        lines.append(cur)
    return lines


def rrect(draw, box, radius, fill=None, outline=None, width=1):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)


def status_bar(draw, W, dark=False):
    fill = (255, 255, 255) if dark else TEXT
    draw.text((40, 18), "9:41", font=FONT(28, True), fill=fill)
    # batterie / wifi factices
    draw.rounded_rectangle((W - 130, 22, W - 50, 40), radius=4, outline=fill, width=2)
    draw.rectangle((W - 126, 26, W - 80, 36), fill=fill)
    draw.text((W - 190, 18), "5G", font=FONT(24, True), fill=fill)


def top_bar(draw, W, title, back=True):
    draw.rectangle((0, 0, W, 120), fill=SURFACE)
    draw.line((0, 120, W, 120), fill=(230, 230, 230), width=2)
    if back:
        draw.text((40, 38), "←", font=FONT(48, True), fill=TEXT)
    draw.text((120 if back else 40, 36), title, font=FONT(40, True), fill=TEXT)


def home_screen(W=1080, H=1920):
    img = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(img)
    status_bar(d, W)
    top_bar(d, W, "LectoScan", back=False)
    # actions: corbeille
    icon_trash(d, W - 100, 30, 48, fill=TEXT)
    # header dégradé
    for i in range(300):
        t = i / 300
        c = tuple(int(PRIMARY[k] + (SECONDARY[k] - PRIMARY[k]) * t) for k in range(3))
        d.line((0, 120 + i, W, 120 + i), fill=c)
    d.text((40, 160), "LectoScan", font=FONT(64, True), fill=(255, 255, 255))
    d.text((40, 245), "Scannez, lisez, exportez — le texte propre, pas la photo.", font=FONT(30), fill=(255, 255, 255))
    # carte session
    card = (40, 470, W - 40, 780)
    rrect(d, card, 24, fill=SURFACE, outline=(225, 225, 225), width=2)
    # vignette
    rrect(d, (70, 500, 210, 640), 12, fill=(230, 240, 250))
    for i in range(5):
        d.line((90, 530 + i * 22, 190, 530 + i * 22), fill=(120, 150, 190), width=4)
    d.text((240, 505), "Livre complet du 29/11/2026", font=FONT(34, True), fill=TEXT)
    icon_book(d, 240, 552, 36, fill=TEXT_MUTED)
    d.text((290, 560), "Livre — couvertures incluses · 24 pages · modif. 23:58", font=FONT(26), fill=TEXT_MUTED)
    # boutons
    rrect(d, (70, 680, 400, 750), 35, outline=PRIMARY, width=3)
    draw_text_center(d, (70, 680, 400, 750), "▶ Reprendre (24)", FONT(28, True), PRIMARY)
    rrect(d, (420, 680, 640, 750), 35, outline=PRIMARY, width=3)
    draw_text_center(d, (420, 680, 640, 750), "↓ Exporter", FONT(28, True), PRIMARY)
    d.text((680, 695), "Annuler", font=FONT(28), fill=(180, 40, 40))
    # deuxième carte
    card2 = (40, 810, W - 40, 1010)
    rrect(d, card2, 24, fill=SURFACE, outline=(225, 225, 225), width=2)
    rrect(d, (70, 840, 210, 980), 12, fill=(235, 245, 238))
    for i in range(5):
        d.line((90, 870 + i * 22, 190, 870 + i * 22), fill=(130, 180, 140), width=4)
    d.text((240, 845), "Document du 28/11/2026", font=FONT(34, True), fill=TEXT)
    icon_doc(d, 240, 892, 36, fill=TEXT_MUTED)
    d.text((290, 900), "Document — page simple · 3 pages · Terminé", font=FONT(26), fill=TEXT_MUTED)
    # FAB
    d.ellipse((W - 190, H - 190, W - 70, H - 70), fill=PRIMARY)
    d.text((W - 148, H - 152), "+", font=FONT(56, True), fill=(255, 255, 255))
    return img


def dialog_new_scan(W=1080, H=1920):
    img = home_screen(W, H)
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, W, H), fill=(0, 0, 0, 120))
    # voile via calque
    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 130))
    img.paste(Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB"), (0, 0))
    d = ImageDraw.Draw(img)
    box = (60, 500, W - 60, 1250)
    rrect(d, box, 32, fill=SURFACE)
    d.text((100, 540), "Nouveau scan", font=FONT(48, True), fill=TEXT)
    d.text((100, 620), "Que voulez-vous scanner ?", font=FONT(30), fill=TEXT_MUTED)
    b1 = (100, 700, W - 100, 900)
    rrect(d, b1, 20, outline=PRIMARY, width=3)
    icon_book(d, 140, 730, 52, fill=TEXT)
    d.text((210, 735), "Un livre — je photographie les 2 pages", font=FONT(30, True), fill=TEXT)
    d.text((210, 790), "en même temps", font=FONT(30), fill=TEXT)
    b2 = (100, 930, W - 100, 1130)
    rrect(d, b2, 20, outline=PRIMARY, width=3)
    icon_doc(d, 140, 960, 52, fill=TEXT)
    d.text((210, 965), "Un document — une page à la fois", font=FONT(30, True), fill=TEXT)
    d.text((100, 1180), "Fermer", font=FONT(30), fill=PRIMARY)
    return img


def dialog_book_scope(W=1080, H=1920):
    img = home_screen(W, H)
    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 130))
    img.paste(Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB"), (0, 0))
    d = ImageDraw.Draw(img)
    box = (60, 430, W - 60, 1420)
    rrect(d, box, 32, fill=SURFACE)
    d.text((100, 470), "Quel livre scanner ?", font=FONT(48, True), fill=TEXT)
    d.text((100, 550), "Scannez le livre en entier ou seulement une partie ?", font=FONT(28), fill=TEXT_MUTED)
    b1 = (100, 640, W - 100, 950)
    rrect(d, b1, 20, fill=(230, 240, 255), outline=PRIMARY, width=3)
    icon_book(d, 140, 678, 46, fill=PRIMARY)
    d.text((200, 690), "Le livre en entier", font=FONT(34, True), fill=PRIMARY)
    for i, line in enumerate(wrap(d, "Couverture avant + toutes les double-pages + couverture arrière", FONT(26), W - 300)):
        d.text((140, 760 + i * 36), line, font=FONT(26), fill=TEXT_MUTED)
    b2 = (100, 990, W - 100, 1180)
    rrect(d, b2, 20, outline=PRIMARY, width=3)
    icon_doc(d, 140, 1028, 46, fill=TEXT)
    d.text((200, 1040), "Une partie du livre seulement", font=FONT(34, True), fill=TEXT)
    d.text((100, 1330), "Annuler", font=FONT(30), fill=PRIMARY)
    return img


def camera_screen(W=1080, H=1920):
    img = Image.new("RGB", (W, H), (20, 22, 26))
    d = ImageDraw.Draw(img)
    status_bar(d, W, dark=True)
    top_bar(d, W, "Livre complet du 29/11/2026", back=True)
    # pastille compteur
    rrect(d, (W - 260, 30, W - 110, 90), 30, fill=(214, 230, 247))
    draw_text_center(d, (W - 260, 30, W - 110, 90), "24 pages", FONT(26, True), PRIMARY_DARK)
    # viseur : page blanche avec lignes de texte
    page = (110, 240, W - 110, 1500)
    rrect(d, page, 8, fill=(252, 252, 250))
    import random
    random.seed(7)
    y = 300
    while y < 1420:
        w = random.randint(int((W - 220) * 0.55), W - 220)
        d.line((160, y, 160 + w, y), fill=(60, 60, 60), width=7)
        y += 34
    # coins de cadrage
    arm, t = 90, 8
    for cx, cy, sx, sy in [(110, 240, 1, 1), (W - 110, 240, -1, 1), (110, 1500, 1, -1), (W - 110, 1500, -1, -1)]:
        d.line((cx, cy, cx + sx * arm, cy), fill=(255, 255, 255), width=t)
        d.line((cx, cy, cx, cy + sy * arm), fill=(255, 255, 255), width=t)
    # pastille d'aide
    rrect(d, (140, 190, W - 140, 260), 35, fill=(255, 255, 255, 220))
    draw_text_center(d, (140, 190, W - 140, 260), "Livre complet — couvertures avant/arrière incluses", FONT(26, True), TEXT)
    # carte statut verte
    card = (40, 1560, W - 40, 1720)
    rrect(d, card, 24, fill=GREEN)
    d.text((70, 1590), "✓", font=FONT(44, True), fill=(255, 255, 255))
    d.text((140, 1585), "Double page enregistrée (24 au total)", font=FONT(30, True), fill=(255, 255, 255))
    d.text((140, 1635), "— vous pouvez tourner la page", font=FONT(28), fill=(220, 240, 220))
    # bouton rond
    d.ellipse((W / 2 - 70, H - 160, W / 2 + 70, H - 20), outline=PRIMARY, width=8)
    d.ellipse((W / 2 - 54, H - 144, W / 2 + 54, H - 36), fill=PRIMARY)
    icon_camera(d, int(W / 2) - 30, H - 132, 60)
    return img


def export_screen(W=1080, H=1920):
    img = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(img)
    status_bar(d, W)
    top_bar(d, W, "Exporter")
    d.text((40, 160), "Livre complet du 29/11/2026", font=FONT(44, True), fill=TEXT)
    d.text((40, 225), "24 pages scannées — le texte extrait est nettoyé et remis en page.", font=FONT(28), fill=TEXT_MUTED)
    d.text((40, 300), "Format d'export :", font=FONT(34, True), fill=TEXT)
    options = [
        ("TXT (.txt)", "Texte brut — texte propre uniquement", False),
        ("PDF (.pdf)", "Mise en page identique à la feuille", True),
        ("DOCX (.docx)", "Word — images conservées + texte éditable", False),
    ]
    y = 360
    for label, sub, selected in options:
        d.ellipse((50, y + 8, 90, y + 48), outline=PRIMARY, width=4)
        if selected:
            d.ellipse((62, y + 20, 78, y + 36), fill=PRIMARY)
        d.text((110, y), label, font=FONT(32, True), fill=TEXT)
        d.text((110, y + 44), sub, font=FONT(24), fill=TEXT_MUTED)
        y += 110
    # champ nom
    rrect(d, (40, y + 20, W - 40, y + 130), 16, fill=SURFACE, outline=(180, 180, 180), width=2)
    d.text((70, y + 40), "Nom du fichier", font=FONT(24), fill=TEXT_MUTED)
    d.text((70, y + 75), "lectoscan_20261129_2358", font=FONT(30), fill=TEXT)
    d.text((W - 140, y + 75), ".pdf", font=FONT(30), fill=TEXT_MUTED)
    # bouton
    btn = (40, y + 170, W - 40, y + 270)
    rrect(d, btn, 50, fill=PRIMARY)
    draw_text_center(d, btn, "↓ Exporter en .pdf", FONT(34, True), (255, 255, 255))
    d.text((40, y + 310), "Exporté : Téléchargements/LectoScan/", font=FONT(26), fill=PRIMARY)
    return img


def phone_mock(d, x, y, w, h):
    """Petit téléphone stylisé pour le feature graphic."""
    rrect(d, (x, y, x + w, y + h), int(w * 0.08), fill=(15, 18, 24), outline=(60, 66, 78), width=4)
    screen = (x + int(w * 0.05), y + int(h * 0.04), x + int(w * 0.95), y + int(h * 0.96))
    rrect(d, screen, int(w * 0.04), fill=BG)
    d.rectangle((screen[0], screen[1], screen[2], screen[1] + int(h * 0.07)), fill=SURFACE)
    d.text((screen[0] + 10, screen[1] + 8), "LectoScan", font=FONT(int(w * 0.045), True), fill=PRIMARY)
    for i in range(3):
        yy = screen[1] + int(h * 0.12) + i * int(h * 0.16)
        rrect(d, (screen[0] + 10, yy, screen[2] - 10, yy + int(h * 0.11)), 8, fill=SURFACE, outline=(225, 225, 225))
        d.line((screen[0] + 22, yy + 18, screen[2] - 60, yy + 18), fill=(150, 160, 170), width=3)
        d.line((screen[0] + 22, yy + 38, screen[2] - 90, yy + 38), fill=(190, 196, 205), width=3)
    d.ellipse((screen[0] + w * 0.38, screen[3] - int(h * 0.09), screen[0] + w * 0.62, screen[3] - int(h * 0.02)), fill=PRIMARY)


def feature_graphic():
    W, H = 1024, 500
    img = Image.new("RGB", (W, H), PRIMARY)
    d = ImageDraw.Draw(img)
    for i in range(H):
        t = i / H
        c = tuple(int(PRIMARY[k] + (PRIMARY_DARK[k] - PRIMARY[k]) * t) for k in range(3))
        d.line((0, i, W, i), fill=c)
    d.text((60, 120), "LectoScan", font=FONT(110, True), fill=(255, 255, 255))
    d.text((64, 260), "Du papier au texte propre.", font=FONT(52, True), fill=(220, 235, 255))
    d.text((64, 340), "Scannez un livre (2 pages à la fois) ou un document :", font=FONT(30), fill=(200, 220, 245))
    d.text((64, 385), "le texte est extrait proprement, même sur photo floue.", font=FONT(30), fill=(200, 220, 245))
    phone_mock(d, 700, 40, 280, 430)
    return img


def icon_512():
    S = 512
    img = Image.new("RGB", (S, S), PRIMARY)
    d = ImageDraw.Draw(img)
    rrect(d, (S * 0.18, S * 0.14, S * 0.82, S * 0.88), 40, fill=(255, 255, 255))
    # pli du coin
    d.polygon([(S * 0.60, S * 0.14), (S * 0.82, S * 0.36), (S * 0.60, S * 0.36)], fill=PRIMARY)
    # lignes de texte
    for i, w in enumerate([0.52, 0.52, 0.40]):
        y = S * (0.42 + i * 0.11)
        d.rounded_rectangle((S * 0.28, y, S * 0.28 + S * w, y + S * 0.045), radius=6, fill=PRIMARY)
    return img


def promo():
    W, H = 180, 120
    img = Image.new("RGB", (W, H), PRIMARY)
    d = ImageDraw.Draw(img)
    d.text((14, 30), "LectoScan", font=FONT(30, True), fill=(255, 255, 255))
    d.text((14, 72), "Papier → texte", font=FONT(20), fill=(210, 228, 250))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    assets = {
        "icon_512.png": icon_512(),
        "feature_graphic_1024x500.png": feature_graphic(),
        "promo_graphic_180x120.png": promo(),
        "phone_1_home_1080x1920.png": home_screen(),
        "phone_2_choix_livre_1080x1920.png": dialog_book_scope(),
        "phone_3_camera_1080x1920.png": camera_screen(),
        "phone_4_export_1080x1920.png": export_screen(),
        "tablet_1_home_1920x1200.png": home_screen(1920, 1200),
        "tablet_2_camera_1920x1200.png": camera_screen(1920, 1200),
    }
    for name, img in assets.items():
        img.save(os.path.join(OUT, name))
        print("généré:", name, img.size)


if __name__ == "__main__":
    main()
