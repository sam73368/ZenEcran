"""Touche l'élément dont le texte (ou la description) correspond, via uiautomator.
Si l'élément est hors de l'écran (ou caché par la barre du bas), fait défiler puis réessaie.
Usage : tap.py "Libellé" """
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

label = sys.argv[1]
ANYWHERE = "--any" in sys.argv  # accepte un élément n'importe où à l'écran (barres d'onglets d'autres applis)


def screen_size():
    out = subprocess.run(["adb", "shell", "wm", "size"], capture_output=True, text=True).stdout
    m = re.findall(r"(\d+)x(\d+)", out)
    return (int(m[-1][0]), int(m[-1][1])) if m else (1080, 2400)


W, H = screen_size()
SAFE_TOP, SAFE_BOTTOM = int(H * 0.06), int(H * 0.80)

for attempt in range(8):
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    raw = subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True).stdout
    try:
        root = ET.fromstring(raw)
    except ET.ParseError:
        continue
    found = None
    for n in root.iter("node"):
        if n.get("text") == label or n.get("content-desc") == label:
            b = [int(x) for x in re.findall(r"-?\d+", n.get("bounds", ""))]
            if len(b) == 4:
                found = ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
                # Les onglets du bas sont toujours visibles : on les accepte même près du bas.
                if ANYWHERE or SAFE_TOP <= found[1] <= SAFE_BOTTOM or found[1] > H * 0.85:
                    if not ANYWHERE and found[1] > H * 0.85 and label not in ("Accueil", "Limites", "Horaires", "Contenu", "Réglages"):
                        continue
                    subprocess.run(["adb", "shell", "input", "tap", str(found[0]), str(found[1])])
                    print("touché", label, found)
                    sys.exit(0)
    # Pas visible : faire défiler vers le bas (ou vers le haut si l'élément est au-dessus).
    if found and found[1] < SAFE_TOP:
        subprocess.run(["adb", "shell", "input", "swipe", str(W // 2), str(int(H * 0.35)), str(W // 2), str(int(H * 0.70)), "300"])
    else:
        subprocess.run(["adb", "shell", "input", "swipe", str(W // 2), str(int(H * 0.70)), str(W // 2), str(int(H * 0.35)), "300"])
print("introuvable :", label)
sys.exit(1)
