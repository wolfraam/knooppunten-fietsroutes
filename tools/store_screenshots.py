#!/usr/bin/env python3
"""Maakt de schermafbeeldingen voor de Play Store, in het Nederlands en Engels.

Gebruik:
    ./gradlew assembleDebug
    python3 tools/store_screenshots.py                  # beide talen
    python3 tools/store_screenshots.py --taal en-GB     # één taal

Verwacht één draaiende emulator met Android 13 of hoger (bij meerdere: zet ANDROID_SERIAL) en
internet voor de kaart. Let op: de app en zijn gegevens op die emulator worden gewist.
Zonder videokaart: start de emulator met `-gpu swangle`. Met `-gpu swiftshader` ontbreken soms de
positiepijl en straatnamen op de kaart.

De beelden komen in fastlane/metadata/android/<taal>/images/phoneScreenshots en vervangen wat daar
staat. Bekijk ze voor je ze commit; uploaden doet de workflow "Winkelvermelding".

De app wordt bediend op de teksten uit strings.xml, dus een gewijzigde tekst breekt het script niet.
Knooppunten worden aangetikt op hun plek op de kaart, berekend uit de coördinaten.
"""
import argparse
import math
import os
import re
import shlex
import struct
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
import zlib
from pathlib import Path

PROJ = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(PROJ / "tools"))
import simulate_route as sim  # noqa: E402
import ui  # noqa: E402

APP = "io.github.wolfraam.knooppunten"
APK = PROJ / "app/build/outputs/apk/debug/app-debug.apk"
METADATA = PROJ / "fastlane/metadata/android"
LANGUAGES = {"nl-NL": "values-nl", "en-GB": "values"}

# 9:16 en minstens 1080x1920: de maat die Google vraagt om de app te kunnen aanbevelen.
WIDTH, HEIGHT, DENSITY = 1080, 1920, 420

# Zoom na het kiezen van een zoekresultaat (KnooppuntMap.kt: DETAIL_ZOOM, voor een stad één minder).
DETAIL_ZOOM = 13
# Midden van de kop van de speld boven de plaats (EditMapLayers.kt: PIN_HEIGHT_DP - PIN_HEAD_RADIUS_DP).
PIN_HEAD_DP = 24

# Elke route: (plaats om naartoe te gaan, knooppunt om daar aan te tikken). De laatste route staat
# bovenaan in de lijst en wordt gebruikt voor de andere beelden. De emulator geeft altijd koers noord
# door: waar de rit voor het navigatiebeeld eindigt (RIDE_SECONDS) moet de route dus ongeveer die kant
# op gaan, anders draait de kaart verkeerd om.
ROUTES = [
    [("Breukelen", "84"), ("Loenen aan de Vecht", "51")],
    [("Lage Vuursche", "34"), ("Soest", "41")],
    [("Hilversum", "55"), ("'s-Graveland", "11"), ("Nieuw-Loosdrecht", "28"), ("Hilversum", "55")],
]
CLOCK = (10, 30)
RIDE_KMH = 19
RIDE_SECONDS = 100

SERIAL = None


def adb(*args, timeout=120, binary=False):
    cmd = [sim.find_adb(), "-s", SERIAL, *args]
    result = subprocess.run(cmd, capture_output=True, timeout=timeout)
    if result.returncode != 0:
        sys.exit(f"Mislukt: adb {' '.join(args)}\n{result.stderr.decode('utf-8', 'replace')}")
    return result.stdout if binary else result.stdout.decode("utf-8", "replace")


def shell(*args):
    return adb("shell", shlex.join(args))


def load_strings(folder):
    root = ET.parse(PROJ / f"app/src/main/res/{folder}/strings.xml").getroot()
    return {s.get("name"): re.sub(r"\\(.)", r"\1", s.text or "") for s in root.iter("string")}


def load_places():
    places = {}
    for line in (PROJ / "app/src/main/assets/plaatsen.tsv").read_text(encoding="utf-8").splitlines():
        parts = line.split("\t")
        if len(parts) >= 5 and not line.startswith("#"):
            places.setdefault(parts[0], (parts[1], float(parts[3]), float(parts[4])))
    return places


def write_png(path, width, height, rgba):
    """PNG zonder alfakanaal: Play weigert schermafbeeldingen met transparantie."""
    rgb = bytearray(width * height * 3)
    for channel in range(3):
        rgb[channel::3] = rgba[channel::4]
    stride = width * 3
    rows = b"".join(b"\0" + rgb[y * stride:(y + 1) * stride] for y in range(height))

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))


class App:
    def __init__(self, language, network, places):
        self.language = language
        self.strings = load_strings(LANGUAGES[language])
        self.nodes, self.paths, self.neighbours = network
        self.places = places
        self.out = METADATA / language / "images/phoneScreenshots"
        self.shots = []

    # ---- bedienen

    def visible(self, label, partial=False):
        """Midden van het eerste element met deze tekst; het zoekveld zelf telt niet mee."""
        for text, x, y, node in ui.nodes(ui.dump(SERIAL)):
            if (label in text if partial else text == label) and "EditText" not in node.get("class", ""):
                return x, y
        return None

    def wait(self, label, seconds=20, partial=False):
        deadline = time.monotonic() + seconds
        while True:
            hit = self.visible(label, partial)
            if hit:
                return hit
            if time.monotonic() > deadline:
                debug = PROJ / "build/store-screenshots-fout.png"
                debug.parent.mkdir(exist_ok=True)
                self.capture(debug)
                sys.exit(f"[{self.language}] Niet op het scherm: \"{label}\". Zie {debug}")
            time.sleep(0.5)

    def tap(self, key, seconds=20):
        self.tap_label(self.strings[key], seconds)

    def tap_label(self, label, seconds=20):
        x, y = self.wait(label, seconds)
        shell("input", "tap", str(x), str(y))
        time.sleep(1)

    def back(self):
        shell("input", "keyevent", "BACK")
        time.sleep(1.5)

    def swipe(self, up):
        low, high = str(HEIGHT * 3 // 4), str(HEIGHT // 4)
        shell("input", "swipe", str(WIDTH // 2), *((low, str(WIDTH // 2), high) if up else (high, str(WIDTH // 2), low)), "300")
        time.sleep(1.5)

    # ---- beeld

    def capture(self, path):
        raw = adb("exec-out", "screencap", binary=True)
        width, height = struct.unpack("<II", raw[:8])
        write_png(path, width, height, raw[len(raw) - width * height * 4:])

    def shot(self, name):
        clean_status_bar()
        path = self.out / f"{len(self.shots) + 1}_{name}.png"
        self.capture(path)
        self.shots.append(path)
        print(f"[{self.language}] {path.relative_to(PROJ)}", flush=True)

    # ---- stappen

    def start(self):
        shell("pm", "clear", APP)
        for permission in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"):
            shell("pm", "grant", APP, f"android.permission.{permission}")
        shell("cmd", "locale", "set-app-locales", APP, "--locales", self.language)
        shell("am", "start", "-W", "-n", f"{APP}/.MainActivity")

    def search(self, place):
        """Zoek een plaats; de kaart gaat erheen."""
        self.tap("search_place")
        shell("input", "text", place.replace(" ", "%s"))
        time.sleep(1.5)
        self.tap_label(place)
        self.wait(self.strings["done"])
        time.sleep(4)  # kaart schuift en laadt
        # De speld weghalen: die vangt anders de tik op een knooppunt eronder af.
        left, top, right, bottom = self.map_bounds()
        shell("input", "tap", str((left + right) // 2), str(round((top + bottom) / 2 - PIN_HEAD_DP * DENSITY / 160)))
        time.sleep(1)

    def map_bounds(self):
        for node in ui.dump(SERIAL).iter("node"):
            if "MapLibre" in (node.get("content-desc") or ""):  # de rest van de tekst is vertaald
                return tuple(map(int, re.findall(r"\d+", node.get("bounds"))))
        sys.exit(f"[{self.language}] Geen kaart op het scherm.")

    def tap_node(self, place, number):
        """Tik een knooppunt aan terwijl de kaart op `place` gecentreerd is."""
        kind, lat, lon = self.places[place]
        node = min((n for n in self.nodes.values() if n[0] == number), key=lambda n: sim.distance(lat, lon, *n[1:]))
        zoom = DETAIL_ZOOM - 1 if kind == "c" else DETAIL_ZOOM
        world = 512 * 2 ** zoom * DENSITY / 160

        def mercator(la, lo):
            return (lo / 360 * world, -math.log(math.tan(math.pi / 4 + math.radians(la) / 2)) / (2 * math.pi) * world)

        (x0, y0), (x1, y1) = mercator(lat, lon), mercator(*node[1:])
        left, top, right, bottom = self.map_bounds()
        x, y = (left + right) / 2 + x1 - x0, (top + bottom) / 2 + y1 - y0
        if not (left < x < right and top < y < bottom):
            sys.exit(f"Knooppunt {number} valt buiten beeld bij {place}; kies in ROUTES een plaats dichterbij.")
        before = self.route_summary()
        shell("input", "tap", str(round(x)), str(round(y)))
        time.sleep(2)
        self.wait(self.strings["junction_ref"].replace("%1$s", number), 10)
        if self.route_summary() == before:
            sys.exit(f"[{self.language}] Knooppunt {number} bij {place} is niet toegevoegd.")

    def route_summary(self):
        """De kop boven de lijst, bijv. "Route · 4 knooppunten · 7,0 km"."""
        prefix = self.strings["edit_title"].split("%")[0]
        return next((text for text, *_ in ui.nodes(ui.dump(SERIAL)) if text.startswith(prefix)), None)

    def make_route(self, stops, first):
        self.tap("create_first_route" if first else "new_route")
        # Met toestemming voor locatie (zie start) opent meteen de kaart, niet het zoekscherm.
        current = None
        for place, number in stops:
            if place != current:
                self.search(place)
                current = place
            self.tap_node(place, number)
        self.tap("done")
        self.wait(self.strings["navigate"])

    def download_map(self):
        self.tap("offline_map")
        self.swipe(up=True)
        self.tap("offline_download")
        self.wait(self.strings["offline_ready"].split("%")[0], 120, partial=True)
        self.tap("offline_map")  # weer inklappen
        self.swipe(up=False)

    def ride(self):
        """Fiets de laatste route vanaf het begin, RIDE_SECONDS lang."""
        chosen = sim.find_nodes(self.nodes, [number for _, number in ROUTES[-1]], sim.HILVERSUM)
        route = sim.full_route(self.nodes, self.paths, self.neighbours, chosen)
        points = sim.resample(sim.route_points(self.nodes, self.paths, route), RIDE_KMH / 3.6)
        for lat, lon in points[:RIDE_SECONDS]:
            self.position(lat, lon, RIDE_KMH)
            time.sleep(1)

    def position(self, lat, lon, kmh=0):
        sim.send(sim.find_adb(), lat, lon, kmh)

    def run(self):
        self.out.mkdir(parents=True, exist_ok=True)
        old = set(self.out.glob("*.png"))
        # Al voor het maken van de routes op het startpunt staan: de app kent dan bij het navigeren geen
        # oude positie van een vorige rit meer. Bij een rondje lijkt de route daarmee meteen voltooid.
        start = sim.find_nodes(self.nodes, [ROUTES[-1][0][1]], sim.HILVERSUM)[0]
        self.position(*self.nodes[start][1:])
        self.start()
        for i, stops in enumerate(ROUTES):
            self.make_route(stops, first=i == 0)
            if i < len(ROUTES) - 1:
                self.back()
                self.wait(self.strings["my_routes"])
        self.download_map()

        # Navigeren als eerste: dat beeld zien mensen in de zoekresultaten.
        # De aankomsttijd volgt de echte klok van het toestel; die moet kloppen met de statusbalk.
        set_clock(CLOCK, RIDE_SECONDS)
        self.tap("navigate")
        self.ride()
        self.shot("navigate")
        self.tap("stop")
        self.wait(self.strings["navigate"])

        # Opnieuw openen: dan past de hele route in beeld.
        self.tap("edit_junctions")
        self.wait(self.strings["done"])
        time.sleep(6)
        self.shot("edit")
        self.tap("done")
        self.wait(self.strings["navigate"])
        time.sleep(4)
        self.shot("route")

        self.back()
        self.wait(self.strings["my_routes"])
        time.sleep(4)
        self.shot("routes")

        self.tap("settings")
        self.tap("mode_screen_voice")
        time.sleep(2)
        self.shot("voice")

        for path in old - set(self.shots):
            path.unlink()


def set_clock(clock, seconds_before):
    """Zet het toestel op `seconds_before` seconden voor de tijd `clock` (uur, minuut) van vandaag."""
    epoch, hour, minute, second = map(int, shell("date", "+%s %H %M %S").split())
    midnight = epoch - hour * 3600 - minute * 60 - second
    shell("settings", "put", "global", "auto_time", "0")
    shell("cmd", "alarm", "set-time", str((midnight + clock[0] * 3600 + clock[1] * 60 - seconds_before) * 1000))


def prepare_device():
    shell("wm", "size", f"{WIDTH}x{HEIGHT}")
    shell("wm", "density", str(DENSITY))
    for scale in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        shell("settings", "put", "global", scale, "0")
    shell("svc", "power", "stayon", "true")
    shell("input", "keyevent", "KEYCODE_WAKEUP")
    shell("wm", "dismiss-keyguard")
    shell("settings", "put", "global", "sysui_demo_allowed", "1")


def clean_status_bar():
    """Vaste tijd, volle batterij, wifi en geen meldingen (demomodus van Android)."""
    for command in (["enter"], ["clock", "-e", "hhmm", "%02d%02d" % CLOCK], ["notifications", "-e", "visible", "false"],
                    ["battery", "-e", "level", "100", "-e", "plugged", "false"],
                    ["network", "-e", "wifi", "show", "-e", "level", "4", "-e", "fully", "true"],
                    ["network", "-e", "mobile", "hide"]):
        shell("am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", *command)
    time.sleep(1)


def restore_device():
    shell("am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "exit")
    shell("settings", "put", "global", "auto_time", "1")
    shell("wm", "size", "reset")
    shell("wm", "density", "reset")


def find_emulator():
    lines = subprocess.run([sim.find_adb(), "devices"], capture_output=True, text=True).stdout.splitlines()
    serials = [line.split()[0] for line in lines if line.endswith("\tdevice")]
    wanted = os.environ.get("ANDROID_SERIAL")
    emulators = [s for s in serials if s.startswith("emulator-") and wanted in (None, s)]
    if len(emulators) != 1:
        sys.exit(f"Eén emulator nodig, gevonden: {emulators or 'geen'}. Kies er een met ANDROID_SERIAL.")
    return emulators[0]


def main():
    global SERIAL
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--taal", choices=LANGUAGES, help="alleen deze taal (standaard allebei)")
    args = parser.parse_args()

    if not APK.exists():
        sys.exit("Geen debug-APK; bouw die eerst met ./gradlew assembleDebug")
    SERIAL = os.environ["ANDROID_SERIAL"] = find_emulator()
    if int(shell("getprop", "ro.build.version.sdk")) < 33:
        sys.exit("De taal per app instellen kan pas vanaf Android 13 (API 33).")

    network, places = sim.load_network(), load_places()
    adb("install", "-r", str(APK), timeout=300)
    try:
        prepare_device()
        for language in [args.taal] if args.taal else LANGUAGES:
            App(language, network, places).run()
    finally:
        restore_device()
    print("Klaar. Bekijk de beelden voor je ze commit.")


if __name__ == "__main__":
    main()
