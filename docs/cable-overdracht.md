# Cable: schone UI en strakke App Store + Play-beelden

## 1. Prompt

```
Maak de UI en de store-beelden van Cable strak en consistent volgens docs/cable-overdracht.md.
Cable is: een trainingsapp voor mensen met een Vitruvian V-Form of Trainer+: oefening kiezen, gewicht vanuit je 1RM, herhalingen en historie per lifter. Platforms: iPhone, iPad, Android en web. Talen: en.
Merkkleur: #E5252A. Wat nu niet lukt: {beschrijf of voeg screenshots toe}.

Werkwijze:
1. Bekijk eerst de huidige schermen (screenshots) en noem de 5 grootste stoorzenders. Niets herbouwen.
2. Pas de UI-regels uit sectie 2 toe in kleine stappen; per stap voor/na-screenshot (licht en donker).
3. Maak daarna de store-beelden met het script uit sectie 3 (echte app-schermen, demo-gegevens).
4. Vul de store-teksten in volgens sectie 4 en controleer de checklist in sectie 5.
Eén fase tegelijk. Geen nieuwe functies. Geen app-build voor alleen beelden of teksten.
```

## 2. UI-regels

- Eén merkkleur voor acties en accent; verder neutraal. Alle kleuren als tokens, met licht én donker.
- Maximaal 5 tekstmaten: kop 22, tekst 17, klein 15, voetnoot 13, label 11. Alleen grote cijfers en paginatitels wijken af.
- Per scherm één doel en één primaire knop. Boven de vouw alleen wat nodig is om te handelen.
- Uitleg zit achter een (i), niet in een alinea op het scherm.
- Eén woord per begrip, gewone taal. Houd een korte woordenlijst bij (wel / niet).
- Geen emoji's in de UI; één iconenset. Elk icoon zonder tekst krijgt een label.
- Lege schermen zeggen wat je er gaat zien en hoe ("Na 3 dagen zie je hier …"), nooit een lege grafiek.
- Raakvlakken minimaal 44 x 44 pt, contrast minimaal 4,5:1, tekst schaalt mee met de systeemgrootte.
- Kaarten, hoekradius en witruimte overal gelijk (bv. 8/12/16/24).

```css
:root{--accent:#E5252A;--bg:#F2F2F7;--card:#fff;--fg:#1C1C1E;--muted:#46464C;--r:16px;
  --fs-xl:1.375rem;--fs-l:1.0625rem;--fs-m:.9375rem;--fs-s:.8125rem;--fs-xs:.6875rem}
@media (prefers-color-scheme:dark){:root{--bg:#000;--card:#1C1C1E;--fg:#F5F5F7;--muted:#CFCFD4}}
```

## 3. Store-beelden

### Formaten (PNG of JPEG, staand)

| Doel | Pixels | Nodig | Aantal |
|---|---|---|---|
| iPhone 6,3" | 1206 × 2622 | ja | 1–10 |
| iPhone 6,9" | 1320 × 2868 | aanbevolen (anders 6,5" nodig) | 1–10 |
| iPad 13" | 2064 × 2752 | als de app op iPad draait | 1–10 |
| Play telefoon | 1080 × 1920 | ja | 2–8 |
| Play feature graphic | 1024 × 500 | ja | 1 |
| Play icoon | 512 × 512 (PNG met alfa) | ja | 1 |
| App Store-icoon | 1024 × 1024 (zonder alfa) | ja, in de build | 1 |

Screenshots en feature graphic: platte RGB, geen transparantie.

### Verhaal (volgorde)
1. Belofte in max. 6 woorden. 2. Kernactie. 3. Resultaat in één blik. 4–7. Eén functie per beeld. 8. Vertrouwen of volhouden.
De eerste 3 zie je in de zoekresultaten; die moeten los begrijpelijk zijn. Kop max. 2 regels, één woordgroep in de merkkleur, subregel 1 zin.

### Vaste stijlregels
- Echte app-schermen met verzonnen, realistische gegevens. Geen persoonsgegevens, meldingen, testtekst of lege staten.
- Zelfde achtergrond, letter en kopplek in alle beelden. Statusbalk netjes (9:41, vol).
- Geen functies tonen die niet live zijn. Geen prijzen, "gratis", "#1", "nieuw", awards of "download nu" (Play verbiedt dit).
- Play raadt telefoonkaders af; het script zet ze daar standaard uit. Op Play geen iPhone-kader of Apple-namen.
- Elk beeld staat op zichzelf; niets over de rand laten lopen.

### Script

`store/maak.cjs` (Node + Playwright, lettertype Inter) maakt alle beelden. De app-schermen staan in `store/raw/en/<iphone|ipad|android>/` en komen uit de echte app met verzonnen gegevens, via `store/capture.cjs`.

- `node store/capture.cjs iphone` (of `ipad`, `android`): schermen opnieuw opnemen.
- `node store/maak.cjs` (of met een naam erachter: `iphone-6.9`, `play-phone`, `feature`): beelden maken in `store/out/en/` (niet in git).

Bekijk na het draaien elk beeld zelf: niets afgesneden, tekst leesbaar als miniatuur.

## 4. Store-teksten

| Veld | App Store | Google Play |
|---|---|---|
| Naam | 30: `Cable: {kernwoord}` | 30: idem |
| Subtitel / korte tekst | 30: `{actie + resultaat}` | 80: `{Doe X}. {Cable doet Y}.` |
| Promotietekst | 170: belofte + 3 acties | n.v.t. |
| Trefwoorden | 100, komma's, niets dubbel met naam/subtitel, geen merknamen | n.v.t. (staat in de beschrijving) |
| Beschrijving | 4000 | 4000 |
| Verder | support-URL, privacy-URL | privacy-URL, contactmail |

Sjabloon beschrijving (platte tekst, kopjes in hoofdletters):

```
{Probleem opgelost in 1 zin}. {Hoe: 3 werkwoorden}.

{KERNFUNCTIE}
"{Voorbeeld uit het echte gebruik}." {Wat Cable daarmee doet.}

{FUNCTIE 2}
{2 zinnen, voordeel eerst.}

PRIVACY
{Wat wel en niet gebeurt met gegevens, alleen wat echt klopt.}

{GRATIS EN BETAALD}
{Wat gratis is, wat betaald is, hoe opzeggen. Voorwaarden: URL}
```

De ingevulde teksten staan in `docs/store/LISTING.md`.

## 5. Checklist voor indienen
- [ ] Alle beelden `OK`, juiste volgorde, per taal geüpload.
- [ ] Schermen tonen alleen bestaande functies; Play-beelden tonen de Android-app.
- [ ] Privacyformulieren (App Privacy, Data safety) kloppen met wat de app echt verzamelt.
- [ ] Demo-account en reviewnotitie ingevuld als er een login is.
- [ ] Controleer de actuele eisen bij [Apple](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications) en [Google](https://support.google.com/googleplay/android-developer/answer/9866151); ze veranderen.
