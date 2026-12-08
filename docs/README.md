# Knooppunten Fietsroutes

Android-app waarmee je fietsroutes maakt van Nederlandse fietsknooppunten, en je erlangs laat leiden.

**[Download in de Google Play Store](https://play.google.com/store/apps/details?id=io.github.wolfraam.knooppunten)**

<p>
  <img src="../fastlane/metadata/android/nl-NL/images/phoneScreenshots/2_edit.png" width="250" alt="Knooppunten kiezen op de kaart">
  <img src="../fastlane/metadata/android/nl-NL/images/phoneScreenshots/3_route.png" width="250" alt="Overzicht van een route">
  <img src="../fastlane/metadata/android/nl-NL/images/phoneScreenshots/1_navigate.png" width="250" alt="Navigeren naar het volgende knooppunt">
</p>

## Wat kan de app?

- **Route maken:** tik je start en je bestemming aan op de kaart. De knooppunten ertussen vult de
  app zelf in.
- **Navigeren:** je ziet steeds het volgende knooppunt en hoe ver het nog is, als je wilt met
  gesproken aanwijzingen.
- **Offline:** download de kaart van je route, dan heb je onderweg geen internet nodig.
- **Delen:** bewaar of deel je route als GPX-bestand.
- **Talen:** Nederlands en Engels.

Geen account, geen reclame en geen tracking. Zie de [privacyverklaring](PRIVACY.md).

## Zelf bouwen

```sh
./gradlew installDebug
```

Meer over de techniek, testen, publiceren en het bijwerken van de data staat in
[ONTWIKKELEN.md](ONTWIKKELEN.md).

## Licentie

De code valt onder de [Apache License 2.0](../LICENSE). Voor de meegeleverde data gelden andere
licenties:

- Knooppunten en plaatsen: © OpenStreetMap-bijdragers,
  [ODbL](https://opendatacommons.org/licenses/odbl/1-0/)
- Kaart en kaartstijl (bewerkt): © Kadaster,
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.nl)
