# Google Play: privacy & compliance

Alles wat de app en de web-app nodig hebben voor Google Play, plus wat alleen jij in Play Console kunt doen.

## Wat in de code geregeld is

| Onderwerp | Hoe |
|---|---|
| Privacybeleid | `website/worker.mjs`, live op https://cable.nielsscholtes.nl/privacy. Gelinkt in Instellingen > Help (app en web, gedeelde clean-ui). |
| Oefenvideo's | De officiële Vitruvian-video's (Mux) worden nergens meer getoond (app, web, 1RM-test). In plaats daarvan een eigen demo: het lichaamsfiguur met het getrainde deel dat pulseert, plus de spieren. `ExerciseGuide.videoUrl` blijft bestaan voor eigen clips later. Mux is uit de web-CSP gehaald. |
| Betalingen | Play staat externe betaal-/donatielinks niet toe. De Play-build (`-Pplay=true`) verbergt Prijs, GoFundMe, GitHub Sponsors en de maandelijkse donatievraag. GitHub-APK en web houden ze. |
| Klassieke layout | Speelt nog de oude video's af, dus verborgen in de Play-build. |
| Rechten | Locatie alleen tot Android 11 (`maxSdkVersion=30`); Android 12+ scant met `neverForLocation`. Geen notificatie-, camera-, opslag- of contactenrechten. |
| Target SDK | 36 (Play eist minimaal 35). |
| Analytics | App: geen. Web: anonieme GoatCounter-tellingen, zonder cookies, uit bij Do Not Track/GPC en uit te zetten in Instellingen; staat in het privacybeleid. |
| Data wissen | Geen accounts of servers, dus geen account-verwijder-URL nodig. Wissen kan in de app (Backup > alles wissen, profiel verwijderen) of door te verwijderen; uitgelegd in het beleid. |
| Play-build | Actions > "Google Play bundle" > Run workflow. Geeft een ondertekende `.aab` als artifact (versionCode 10000+run). |

## Play Console: wat jij moet doen

1. **App aanmaken**: naam `Cable`, gratis, type App, categorie *Health & Fitness*.
2. **Play App Signing** aanzetten en de huidige sleutel (`phoenix-release.jks`) als *upload key* gebruiken.
   Let op: Play ondertekent met een eigen sleutel, dus de Play-versie en de GitHub-APK kunnen niet over elkaar heen worden geïnstalleerd (zelfde app-ID). Bestaande gebruikers: eerst backup maken, dan wisselen.
3. **Privacy policy URL**: https://cable.nielsscholtes.nl/privacy. Data verwijderen: https://cable.nielsscholtes.nl/delete-data
4. **Data safety** (zie hieronder).
5. **Health apps declaration**: *Fitness* (krachttraining) en *hartslag via Bluetooth-sensor*; geen Health Connect, geen medisch hulpmiddel.
6. **Foreground service declaration**: type `connectedDevice`. Uitleg: "Houdt de Bluetooth-verbinding met de Vitruvian-trainer actief tijdens een workout terwijl het scherm uit is." Voeg een korte schermopname toe (workout starten, scherm uit, trainer blijft tellen).
7. **Ads**: Ja. De Treck-melding op het trainscherm telt bij Google als advertentie voor een eigen app (keuze Niels, 25 dec: melding blijft staan).
8. **Content rating** (IARC-vragenlijst): alles "Nee" → PEGI 3 / Everyone.
9. **Target audience**: 18+ (of 16+). Niet voor kinderen.
10. **News app**: Nee. **Government app**: Nee. **Financial features**: geen.
11. **Store listing**: teksten uit `fastlane/metadata/android/en-US/` (titel, korte en lange beschrijving, screenshots). Disclaimer "unofficial, not affiliated with Vitruvian" staat er al in; gebruik geen Vitruvian-logo of -foto's.
12. **Contactgegevens**: e-mailadres verplicht (wordt publiek getoond); overweeg een apart adres.
13. **Testen**: nieuwe persoonlijke accounts moeten eerst een *closed test* draaien met minstens 12 testers, 14 dagen aaneen, voordat Production aangevraagd kan worden.
14. **Upload**: `.aab` uit de workflow naar de closed-test-track.

## Automatisch uploaden

Actions > "Google Play bundle" > Run workflow op branch `play-store`, en kies bij *upload* wat er naar Play moet: de build (interne test), de winkelvermelding (`play/store/`) of allebei. *Check production* laat zien of de interne build naar productie kan, zonder iets te wijzigen. *Release to production* doet het echt: alleen na akkoord van Niels, en het uploadaccount heeft er het recht *Release to production* voor nodig.

Eenmalig instellen, zonder sleutels of geheimen (de workflow logt in via GitHub zelf):

1. Open https://shell.cloud.google.com met het Google-account van Play Console en plak:
   `bash <(curl -fsSL https://raw.githubusercontent.com/NielsNotsmurf/Cable-4-Vitruvian/master/play/setup-google-cloud.sh)`
2. Zet het getoonde projectnummer in `play/google-cloud.env` (niet geheim), op `master` en `play-store`.
3. Play Console > Gebruikers en rechten > Nieuwe gebruikers uitnodigen: `cable-play-upload@cable-play-79429520.iam.gserviceaccount.com`, met voor de app Cable alleen *View app information (read-only)*, *Release apps to testing tracks* en *Manage store presence*.

Installatiecijfers: kies bij de workflow `install reports`. Die leest alleen de rapporten van Google (3 tot 7 dagen vertraging) en bewaart ze versleuteld, omdat deze repo openbaar is. Hiervoor moet het account in Play Console *View app information* op accountniveau hebben.

## Data safety-antwoorden

- *Verzamelt of deelt je app gebruikersgegevens?* **Nee.** Alles blijft op het apparaat (on-device verwerking telt niet als verzamelen).
- *Is alle data versleuteld tijdens verzending?* Niet van toepassing (er wordt niets verstuurd). Indien gevraagd: Ja (HTTPS voor de oefenbibliotheek-update).
- *Kunnen gebruikers vragen om verwijdering?* Ja: data staat alleen op het apparaat en wordt gewist via de app of door te verwijderen.
- Geen advertentie-ID, geen derde-partij-SDK's die data verzamelen.

### Vanaf 2.1 (met inloggen en sync)

- *Verzamelt of deelt je app gebruikersgegevens?* **Ja, verzamelt; deelt niet.** Cloudflare verwerkt het voor Cable en telt niet als delen.
- Alles hieronder: optioneel, doel *App functionality* (e-mailadres ook *Account management*), niet tijdelijk verwerkt.
  - Personal info: *Name* (profielnaam), *Email address*, *User IDs*.
  - Health and fitness: *Fitness info* (workouts, 1RM's), *Health info* (hartslag per workout).
- *Versleuteld tijdens verzending?* Ja.
- *Account aanmaken?* Ja, met e-mailadres en een code. Verwijder-URL: https://nielsnotsmurf.github.io/Cable-4-Vitruvian/delete-account/

## Openstaand risico

- De oefennamen en de lange "How to do it"-teksten komen uit de openbare exercise library (gebaseerd op Vitruvian). Namen zijn prima; als je helemaal zeker wil zijn, vervang de lange teksten later door eigen teksten (de korte samenvattingen zijn al door Cable zelf gegenereerd).
