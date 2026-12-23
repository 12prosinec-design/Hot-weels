package sk.peghunter.app

data class Bi(val en: String, val sk: String) {
    fun of(l: Lang) = l.t(en, sk)
}

data class Topic(val title: Bi, val body: List<Bi>)
data class Digest(val date: String, val title: Bi, val body: Bi, val url: String)

/** Written for this app. Figures come from the sources listed in the README. */
object Content {
    const val DATA_DATE = "2026-12-22"

    val digest = listOf(
        Digest(
            "2026-12-15",
            Bi("2027: Supers for cases A to F are known", "2027: poznáme Supery z kartónov A až F"),
            Bi(
                "'64 Lincoln Continental (A), BMW M4 GT3 (B), Aston Martin DB5 Safari (C), '87 Dodge D100 (D), '88 Mitsubishi Starion (E) and Ferrari 12Cilindri (F). Mattel publishes no official list, so later cases may still change.",
                "'64 Lincoln Continental (A), BMW M4 GT3 (B), Aston Martin DB5 Safari (C), '87 Dodge D100 (D), '88 Mitsubishi Starion (E) a Ferrari 12Cilindri (F). Mattel oficiálny zoznam nevydáva, takže neskoršie kartóny sa ešte môžu zmeniť.",
            ),
            "https://hotwheelshub.com/2027-hot-wheels-treasure-hunts/",
        ),
        Digest(
            "2026-12-22",
            Bi("2026 is complete: the Ferrari F40 leads", "Ročník 2026 je kompletný: vedie Ferrari F40"),
            Bi(
                "The F40 Competizione sells for about $153 on card. The '67 Firebird 400 (about $92) and Porsche 911 Carrera RS 2.7 (about $88) follow.",
                "F40 Competizione sa v blistri predáva asi za 153 $. Nasledujú '67 Firebird 400 (asi 92 $) a Porsche 911 Carrera RS 2.7 (asi 88 $).",
            ),
            "https://hotwheelstreasure.com/super-treasure-hunts/2026",
        ),
        Digest(
            "2026-10-22",
            Bi("The first 2027 cars are on the pegs", "Prvé autá 2027 sú už v obchodoch"),
            Bi(
                "Collectors logged the first 2027 cars in Türkiye on 19 October, then in Mexico and the US. Case A holds the yellow El Segundo Coupe Treasure Hunt.",
                "Zberatelia zaznamenali prvé autá 2027 v Turecku 19. októbra, potom v Mexiku a USA. V kartóne A je žltý Treasure Hunt El Segundo Coupe.",
            ),
            "https://hunt64.app/blog/2027-hot-wheels-treasure-hunt-list",
        ),
    )

    val guide = listOf(
        Topic(
            Bi("How to spot a Super Treasure Hunt", "Ako spoznať Super Treasure Hunt"),
            listOf(
                Bi("Paint: deep, candy-like Spectraflame. Tilt the card: it shines like coloured metal, while ordinary paint stays flat.", "Lak: hlboký cukríkový Spectraflame. Nakloň blister: leskne sa ako farebný kov, bežný lak ostane plochý."),
                Bi("Tyres: real rubber Real Riders with a separate rim. This is the fastest sign.", "Pneumatiky: skutočná guma Real Riders so samostatným diskom. Najrýchlejší znak."),
                Bi("Logo: a small TH hidden in the graphics on the car.", "Logo: malé TH ukryté v grafike na aute."),
                Bi("Card: newer Supers have a gold circle-flame behind the car. Judge the car first, because the rest of the card looks the same as the regular one.", "Karta: novšie Supery majú za autom zlatý plameň v kruhu. Najprv však posudzuj auto, zvyšok karty vyzerá rovnako ako pri bežnej verzii."),
                Bi("Code: the toy code differs from the regular car. The regular '64 Lincoln of 2027 is JNY14, the Super is JPD26. The scanner reads it for you.", "Kód: Super má iný kód ako bežné auto. Bežný '64 Lincoln z 2027 je JNY14, Super je JPD26. Skener ho prečíta za teba."),
            ),
        ),
        Topic(
            Bi("Regular Treasure Hunt", "Obyčajný Treasure Hunt"),
            listOf(
                Bi("A flame-in-circle symbol on the car, but ordinary paint and plastic wheels.", "Na aute je symbol plameňa v kruhu, no lak je bežný a kolesá plastové."),
                Bi("One regular and one Super belong to every case letter: 15 of each per year. A single case does not have to contain either.", "Ku každému písmenu kartónu patrí jeden TH a jeden Super, teda 15 a 15 za rok. Konkrétny kartón však nemusí obsahovať ani jeden."),
            ),
        ),
        Topic(
            Bi("Other lines worth money", "Ďalšie série, ktoré majú hodnotu"),
            listOf(
                Bi("Premium (Car Culture, Boulevard, Pop Culture): metal body and base, rubber tyres. Usually affordable.", "Premium (Car Culture, Boulevard, Pop Culture): kovová karoséria aj spodok, gumené pneumatiky. Väčšinou cenovo dostupné."),
                Bi("Chase: a rare variant hidden in a premium set, marked 0/5.", "Chase: vzácna verzia ukrytá v prémiovej sade, označená 0/5."),
                Bi("Red Line Club (RLC): sold only to members on Mattel Creations. The rarest runs sell for thousands.", "Red Line Club (RLC): predáva sa len členom na Mattel Creations. Najvzácnejšie série stoja tisíce."),
                Bi("Redline 1968–1977: a red stripe on the tyre. Check grandparents' attics and flea markets.", "Redline 1968–1977: červený prúžok na pneumatike. Hľadaj na povalách a blších trhoch."),
                Bi("Errors: missing print, wrong wheels, car upside down in the blister. Only factory-sealed errors carry real value.", "Chybové kusy: chýbajúca potlač, iné kolesá, auto naopak v blistri. Skutočnú hodnotu majú len továrensky zatavené."),
            ),
        ),
        Topic(
            Bi("Where to hunt", "Kde hľadať"),
            listOf(
                Bi("Supermarkets and toy shops, best on the morning after delivery. Ask staff which day new boxes are opened.", "Hypermarkety a hračkárstva, najlepšie ráno po závoze. Opýtaj sa personálu, v ktorý deň vykladajú nové kartóny."),
                Bi("Look behind the front cars, on lower shelves and in bargain bins. Others hide finds there.", "Pozri aj za predné autá, na spodné police a do výpredajových košov. Iní si tam nálezy odkladajú."),
                Bi("Petrol stations, discount stores and small-town shops are searched less often.", "Čerpacie stanice, diskonty a obchody v menších mestách prehľadáva menej ľudí."),
                Bi("Diecast swap meets, flea markets and local classifieds: whole childhood collections are often sold in one lot.", "Zberateľské burzy, blšie trhy a inzeráty: celé detské zbierky sa často predávajú naraz."),
                Bi("Online: compare with sold listings, not asking prices. Anyone can ask for anything.", "Online: porovnávaj s ukončenými predajmi, nie s inzerovanou cenou. Pýtať si môže každý čokoľvek."),
            ),
        ),
        Topic(
            Bi("How to read the card", "Ako čítať kartu"),
            listOf(
                Bi("Collector number, such as 63/250: position in the year's basic range.", "Zberateľské číslo, napríklad 63/250: poradie v základnom ročníku."),
                Bi("Series number, such as 3/5: position in the small series.", "Číslo série, napríklad 3/5: poradie v malej sérii."),
                Bi("Toy code, such as JJM17: identifies the exact release. It is in small print on the card.", "Kód hračky, napríklad JJM17: určuje presné vydanie. Je malým písmom na karte."),
                Bi("The year on the base is when the casting was designed, not when your car was made.", "Rok na spodku auta hovorí, kedy vznikol odliatok, nie kedy bolo auto vyrobené."),
                Bi("The case letter is only on the shipping box, not on the card.", "Písmeno kartónu je len na prepravnej krabici, na karte ho nenájdeš."),
            ),
        ),
        Topic(
            Bi("Avoid fakes and bad buys", "Ako sa vyhnúť falzifikátom"),
            listOf(
                Bi("Swapped wheels are the most common trick: a regular car on rubber tyres. Check paint, TH logo and code together.", "Najčastejší trik sú vymenené kolesá: bežné auto na gumách. Over naraz lak, logo TH aj kód."),
                Bi("Look at the base: drilled rivets mean the car has been opened.", "Pozri spodok: odvŕtané nity znamenajú, že auto niekto otváral."),
                Bi("Inspect the blister edge for glue, bubbles and a second seal line.", "Skontroluj okraj blistra, či na ňom nie je lepidlo, bubliny alebo druhá línia zatavenia."),
                Bi("For expensive cars ask for a photo of the base, the card back and a note with today's date.", "Pri drahých kusoch si vypýtaj fotku spodku, zadnej strany karty a lístka s dnešným dátumom."),
            ),
        ),
        Topic(
            Bi("How prices work here", "Ako tu fungujú ceny"),
            listOf(
                Bi("Market price: for Supers an average of real eBay sales on card, from $DATA_DATE. It is a US price; a local buyer may pay less.", "Trhová cena: pri Superoch priemer reálnych predajov na eBay v blistri, stav k $DATA_DATE. Je to americká cena, u nás môže byť nižšia."),
                Bi("Without a known sale the app shows only a rough range for the rarity class and marks it clearly.", "Ak predaj nie je známy, aplikácia ukáže len hrubý rozsah podľa triedy rarity a jasne to označí."),
                Bi("Buy up to: 80% of market price, so there is room for shipping and error.", "Kúpiť do: 80 % trhovej ceny, aby ostala rezerva na poštu a omyl."),
                Bi("Trade-in: what a shop or reseller may offer. You set the percentage in Settings.", "Výkup: koľko ti môže ponúknuť obchod alebo priekupník. Percento si nastavíš v Nastaveniach."),
                Bi("You can enter your own value for any car you own.", "Pri každom svojom aute si môžeš zadať vlastnú hodnotu."),
            ),
        ),
        Topic(
            Bi("Storage", "Uskladnenie"),
            listOf(
                Bi("Keep cards out of the sun: UV light fades the paint and yellows the blister.", "Blistre drž mimo slnka: UV svetlo vyblednie lak a blister zožltne."),
                Bi("Use protectors for anything over €20. A bent corner costs about a quarter of the value.", "Na všetko nad 20 € použi ochranný obal. Ohnutý roh zoberie približne štvrtinu hodnoty."),
                Bi("Dry room, stable temperature, no cellar.", "Suchá miestnosť so stálou teplotou, nie pivnica."),
            ),
        ),
    )
}
