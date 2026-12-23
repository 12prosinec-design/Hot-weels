# Peg Hunter

Android aplikácia pre zberateľov Hot Wheels, v slovenčine a angličtine.
*An Android app for Hot Wheels collectors, in Slovak and English.*

**Stiahnuť / Download:** [najnovšie APK / latest APK](https://github.com/12prosinec-design/Hot-weels/releases/latest) (Android 9+)

| | | | |
|---|---|---|---|
| ![](docs/screens/home.jpg) | ![](docs/screens/detail.jpg) | ![](docs/screens/hunt.jpg) | ![](docs/screens/garage.jpg) |

## Čo vie

- **Sken**: prečíta z karty názov, číslo a kód hračky priamo v telefóne, bez internetu. Autá bez obalu rozpozná Google Gemini s tvojím vlastným kľúčom.
- **Databáza**: 322 vzácnych a nových áut v aplikácii. Ročníky 2000–2027 aj s fotkami sa sťahujú z Hot Wheels Wiki, tri najnovšie samé pri prvom spustení.
- **Ceny**: trhová cena, odporúčaný nákup, výkup a cena bez obalu v EUR, CZK alebo USD podľa kurzu ECB.
- **Garáž**: stav, nákupná cena, zisk, fotky, zoznam hľadaných áut, výmena, záloha a export do tabuľky.
- **Lov**: Treasure Hunty podľa kartónov, najcennejšie kusy, test „Je to Super?“ a kde hľadať.
- **Novinky a príručka** pre zberateľa.

## Čo sú ceny

Ceny Super Treasure Huntov sú priemery predajov na americkom eBay k 22. 12. 2026. Kde predaj nepoznáme, aplikácia ukáže len rozsah pre triedu rarity a označí ho ako odhad. Nákup do (80 %), výkup (predvolene 50 %) a cena bez obalu (60 %) sú vypočítané, nie zistené.

## Zostavenie

Každá zmena vo vetve `main` spustí testy, zostaví APK, vyskúša ho na emulátore a vydá ho v Releases. Lokálne: `./gradlew assembleRelease`.

Kľúč `app/sideload.keystore` je verejný a slúži len na to, aby sa nová verzia nainštalovala cez starú. Na Google Play použi vlastný súkromný kľúč.

## Zdroje a práva

- Katalóg a fotky: [Hot Wheels Wiki](https://hotwheels.fandom.com) (text CC BY-SA). Fotky patria ich autorom a aplikácia ich len zobrazuje z wiki.
- Ceny a zoznamy: [hotwheelstreasure.com](https://hotwheelstreasure.com/super-treasure-hunt-values), [hotwheelshub.com](https://hotwheelshub.com/2027-hot-wheels-list/), [collexstash.com](https://www.collexstash.com/en/news/hot-wheels-2026-guide-cases-treasure-hunts-premium), [164custom.com](https://164custom.com/hot-wheels/super-treasure-hunt/2019.html), [hwtreasure.com](https://www.hwtreasure.com/2024-super/), [luxe.digital](https://luxe.digital/scene/most-expensive-hot-wheels.md), [underpricedai.com](https://underpricedai.com/blog/hot-wheels-sold-prices-2026-what-23-483-single-pieces-went-for)
- Novinky: HW Headline, Orange Track Diecast, Diecast Society. Kurzy: ECB.

Nezávislý projekt, nie je spojený so spoločnosťou Mattel. Hot Wheels je ochranná známka Mattel.
