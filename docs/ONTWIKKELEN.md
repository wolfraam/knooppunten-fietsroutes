# Ontwikkelen

Uitleg voor wie aan de app werkt. Zie de [README](README.md) voor wat de app doet.

## Techniek

- Kotlin, Jetpack Compose (Material 3), minSdk 26
- Room voor de opslag van routes
- Alle kaarten (bewerkscherm, navigatie, routekaartjes): MapLibre met de vectortegels van de
  BRT-Achtergrondkaart van het Kadaster (via PDOK), zodat straatnamen rechtop blijven als de kaart
  meedraait. De stijl (`app/src/main/assets/pdok-pastel.json`) is de PDOK-stijl "standaard" met
  eigen palet "Zonlicht": getinte grond, donkerder gebouwen, witte straten met een donkere rand, en
  ook stoepen/pleinen/bospaden en sloten; opnieuw maken met `python3 tools/make_pastel_style.py`
- Knooppuntdata meegeleverd in `app/src/main/assets/knooppunten.csv`

## Talen

De app is er in het Nederlands en Engels en volgt de taal van de telefoon; op Android 13+ is de taal
ook per app te kiezen. In elke andere taal is de app Engels. De Engelse naam is "Dutch Cycle Junctions"
(onder het pictogram "Junctions").

- Schermteksten: `res/values/strings.xml` (Engels) en `res/values-nl/strings.xml`. Een nieuwe tekst
  hoort in allebei.
- Gesproken zinnen: `navigation/VoicePhrases.kt`, per taal hele zinnen.
- Getallen, routenamen, plaatssoorten en GPX kiezen de taal via `Language.kt`.

## Bouwen

```sh
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests
./gradlew installDebug           # installeren op een aangesloten toestel
```

## Publiceren

Release-builds worden met R8 verkleind en worden ondertekend met de uploadsleutel.
Die staat niet in git; zet hem in `keystore.properties` in de projectmap:

```properties
storeFile=/pad/naar/upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

(of via de omgevingsvariabelen `KNOOPPUNTEN_KEYSTORE`, `KNOOPPUNTEN_KEYSTORE_PASSWORD`,
`KNOOPPUNTEN_KEY_ALIAS` en `KNOOPPUNTEN_KEY_PASSWORD`). Een nieuwe sleutel maken:

```sh
keytool -genkeypair -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
./gradlew bundleRelease          # app/build/outputs/bundle/release/app-release.aab voor de Play Store
```

### Release via GitHub Actions

De workflow `.github/workflows/release.yml` bouwt een ondertekende bundle zodra je op GitHub
een release publiceert: *Releases › Draft a new release*, maak een nieuwe tag aan (bijv. `v1.0`) en
kies *Publish release*. Een concept opslaan of alleen een tag pushen start geen build.

De `versionName` komt uit de tag (`1.0`), de `versionCode` wordt `major*10000 + minor*100 + patch`
(`v1.0` → 10000, `v1.0.3` → 10003), dus tags moeten steeds hoger worden. De `.aab` en `mapping.txt`
staan daarna als download bij de release (onder *Assets*); upload de bundle met de hand in de
Play Console en voeg `mapping.txt` toe voor leesbare crashrapporten.

Eenmalig de secrets instellen (Settings › Secrets and variables › Actions):

| Secret | Inhoud |
|---|---|
| `KEYSTORE_BASE64` | uitvoer van `base64 -w0 upload.jks` |
| `KNOOPPUNTEN_KEYSTORE_PASSWORD` | wachtwoord van de keystore |
| `KNOOPPUNTEN_KEY_ALIAS` | alias, bijv. `upload` |
| `KNOOPPUNTEN_KEY_PASSWORD` | wachtwoord van de sleutel |

Lokaal bouwen zonder tag geeft `versionCode` 1 en `versionName` 0.1; geef ze anders mee met
`./gradlew bundleRelease -PversionCode=200 -PversionName=0.2`.

### Winkelvermelding (teksten en schermafbeeldingen)

De teksten en schermafbeeldingen in de Play Store komen uit `fastlane/metadata/android`, in `nl-NL` en
`en-GB` (die laatste gaat ook naar Amerikaans Engels). Pas ze hier aan en niet in de Play Console: de
volgende upload overschrijft wat daar staat. Pictogram en feature graphic staan niet in de repo en
blijven zoals ze in de Console staan.

| Bestand | Maximaal |
|---|---|
| `title.txt` | 30 tekens |
| `short_description.txt` | 80 tekens |
| `full_description.txt` | 4000 tekens |
| `images/phoneScreenshots/*.png` | 8 beelden, op volgorde van naam |

Nieuwe schermafbeeldingen maken, in beide talen (met een draaiende emulator, Android 13 of hoger; de
gegevens van de app op die emulator worden gewist):

```sh
./gradlew assembleDebug
python3 tools/store_screenshots.py
```

Bekijk de beelden, commit ze en push naar `main`. Start daarna op GitHub *Actions › Winkelvermelding ›
Run workflow*. Standaard is dat een proef: Google controleert alles, maar er verandert niets. Zet het
vinkje uit om te publiceren; Google kan de wijziging eerst beoordelen. Dit staat los van een release
van de app. Tijdens een gefaseerde uitrol (twee releases tegelijk in productie) weigert fastlane de
upload; wacht dan tot de uitrol klaar is.

De workflow logt zonder sleutelbestand in bij Google (Workload Identity, alleen vanaf `main` van deze
repo). Nodig zijn een serviceaccount in Google Cloud dat in de Play Console is uitgenodigd met het recht
om de winkelvermelding te beheren, en twee variabelen (Settings › Secrets and variables › Actions ›
Variables):

| Variabele | Inhoud |
|---|---|
| `GCP_SERVICE_ACCOUNT` | e-mailadres van het serviceaccount |
| `GCP_WORKLOAD_IDENTITY_PROVIDER` | `projects/…/locations/global/workloadIdentityPools/github/providers/github` |

Wat de app zelf regelt:

- **Over de app** (Instellingen › Over de app): versie, bronnen met hun licenties, privacy en de
  opensourcelicenties. De lijst met bibliotheken maakt de AboutLibraries-plugin bij het bouwen
  (heeft internet nodig voor de licentieteksten). De notice van de native kaartmotor staat in
  `app/src/main/assets/licenties/maplibre-native-android.md` (uit `platform/android/LICENSE.md`
  van maplibre-native); vervang die bij een nieuwe MapLibre-versie.
- **Bronvermelding** op elke kaart; tikken toont de bronnen met links naar de licenties.
- **Back-up**: alleen routes en instellingen; de offline kaarten niet (die zijn groot en kunnen
  opnieuw gedownload worden).

Nodig in de Play Console (niet in de code):

- Privacyverklaring: [PRIVACY.md](PRIVACY.md), bijvoorbeeld als link naar dit bestand op GitHub
  (de repository moet dan openbaar zijn) of via GitHub Pages.
- Gegevensveiligheid: geen gegevens verzameld of gedeeld (locatie wordt alleen op het toestel
  gebruikt).
- Verklaring voor de voorgrondservice met type `location` (navigatie met het scherm uit), met een
  korte video van de navigatie.
- Inhoudsclassificatie, doelgroep, pictogram van 512×512 en een feature graphic van 1024×500.

## Navigatie testen in de emulator

Beide scripts sturen nep-GPS naar de emulator (`adb emu geo fix`); `--droog`
toont alleen de posities, `--help` geeft alle opties.

```sh
python3 tools/simulate_route.py 55 31          # rit langs knooppunt 55 en 31 (Hilversum)
python3 tools/simulate_detour.py 55 31         # rit, 250 m van de route af, terug en verder
python3 tools/simulate_detour.py 55 31 --kant links --uit 400 --parallel 600
```

`simulate_detour.py` volgt op de terugweg het terugkeerpunt zoals de app het
berekent, en toont per positie wat de app hoort te laten zien
("230 m terug naar de route, dan naar 31").

## Knooppuntdata bijwerken

De data komt uit OpenStreetMap (via de Overpass API) en wordt gegenereerd met:

```sh
python3 tools/generate_knooppunten.py
```

Het script haalt Nederland in vakken op, voegt de OSM-nodes die bij hetzelfde
knooppunt horen samen en leidt de verbindingen af uit de fietsnetwerk-relaties.
Per verbinding bewaart het ook het pad over de weg (kortste weg over de wegen
van de relatie, vereenvoudigd tot op ~4 m), zodat de kaart de lijnen over de
fietspaden tekent. Zie het script voor het bestandsformaat.

Overpass is vaak overbelast. Het script probeert het daarom opnieuw, splitst een
vak dat blijft mislukken in kleinere vakken en bewaart elk opgehaald vak in
`build/overpass-cache`, zodat een afgebroken download bij een herstart verder
gaat. Leeg die map voor verse data.

Met `KNOOPPUNTEN_DUMP=dump.json` bewaart het script de opgehaalde OSM-data; met
`python3 tools/generate_knooppunten.py dump.json` kun je daarna opnieuw
genereren zonder te downloaden. `KNOOPPUNTEN_OUT=pad.csv` schrijft naar een
ander bestand dan de asset.

Data © OpenStreetMap-bijdragers, beschikbaar onder de
[ODbL](https://www.openstreetmap.org/copyright). Achtergrondkaart: Kaartgegevens © Kadaster.

## Aandachtspunten

- Verbindingen volgen de fietspaden uit OSM. Is een netwerk-relatie in OSM
  onvolledig, of zitten in de route twee knooppunten na elkaar die niet
  rechtstreeks verbonden zijn, dan is de lijn recht.
- De PDOK-kaart dekt alleen Nederland: buiten de grens is de achtergrond leeg
  (de knooppunten en de route worden wel getekend).
