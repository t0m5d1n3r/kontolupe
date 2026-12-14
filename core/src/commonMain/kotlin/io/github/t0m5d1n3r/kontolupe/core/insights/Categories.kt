package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Transaction

/*
 * Kategorisierung der Umsätze, 1:1 aus der Finance Console übernommen (app/public/shared.mjs:
 * DEFAULT_RULES, MERCHANTS, classify, looksLikePerson, Heuristik). Die Kategorienamen sind
 * deutsche Schlüssel wie in der Web-App; die Oberfläche übersetzt die eingebauten Namen.
 */

/** Für welche Umsätze eine Regel gilt. */
enum class RuleDirection { ALL, IN, OUT }

/**
 * Regel: Die erste passende Regel gewinnt. Suchbegriffe durch Kommas getrennt. Begriffe mit weniger als
 * 6 Zeichen müssen am Wortanfang stehen, längere dürfen überall vorkommen; ein Leerzeichen am Ende
 * („kauf “) verlangt ein ganzes Wort. „typ:xyz“ prüft die Umsatzart der Bank.
 */
data class CategoryRule(val cat: String, val dir: RuleDirection, val words: String)

/** Woher eine Zuordnung kommt: eigene Konten, Regel, Händlerverzeichnis, Schätzung oder Rest. */
enum class CategorySource { OWN, RULE, DICT, AUTO, OTHER }

data class Classification(val cat: String, val source: CategorySource)

object Categories {
    const val UMBUCHUNG = "Umbuchung (eigene Konten)"
    const val OTHER_IN = "Sonstige Eingänge"
    const val OTHER_OUT = "Sonstige Ausgaben"
    const val TO_PERSONS = "Überweisungen an Privatpersonen"
    const val FROM_PERSONS = "Geld von Privatpersonen"
    const val FROM_COMPANIES = "Zahlungen von Firmen & Institutionen"
    const val BILLS = "Rechnungen & Verträge (sonstige)"

    /** Trenner zwischen „Sonstige Ausgaben“ und der Zahlungsart. */
    const val KIND_SEPARATOR = " · "
    const val KIND_CARD = "Kartenzahlung"
    const val KIND_DEBIT = "Lastschrift"
    const val KIND_STANDING = "Dauerauftrag"
    const val KIND_TRANSFER = "Überweisung"

    private fun r(cat: String, dir: RuleDirection, words: String) = CategoryRule(cat, dir, words)
    private val I = RuleDirection.IN
    private val O = RuleDirection.OUT
    private val A = RuleDirection.ALL

    // Reihenfolge ist wichtig: die erste passende Regel gewinnt (spezielle vor allgemeinen, PayPal zuletzt).
    val DEFAULT_RULES: List<CategoryRule> = listOf(
        // ---- Eingänge ----
        r("Gehalt & Einkommen", I, "gehalt, lohn, bezüge, bezuege, besoldung, vergütung, verguetung, honorar, provision, entgelt, rente, pension, versorgungsbezug, rentenversicherung, rentenzahlung, drv bund, arbeitslosengeld, bundesagentur für arbeit, elterngeld, krankengeld, mutterschaftsgeld"),
        r("Kindergeld & Sozialleistungen", I, "kindergeld, familienkasse, wohngeld, bürgergeld, buergergeld, jobcenter, bafög, bafoeg, unterhalt, unterhaltsvorschuss"),
        r("Zinsen & Dividenden", I, "zinsen, zins, habenzins, dividende, ausschüttung, ausschuettung, ertragsgutschrift, kupon, coupon, typ:zinsen, typ:dividende, typ:kupon"),
        r("Steuererstattung", I, "finanzamt, steuererstattung, bundeskasse, einkommensteuer"),
        r("Erstattungen & Rückzahlungen", I, "erstattung, rückerstattung, rueckerstattung, rückzahlung, rueckzahlung, retoure, refund, storno, rückbuchung, rueckbuchung, rücklastschrift, ruecklastschrift, gutschrift ihrer rücksendung, cashback, bonus, beitragsrückerstattung, leistungsabrechnung, krankenkasse, versicherung"),
        r("Mieteinnahmen", I, "miete, mieteinnahme, mietzahlung, nebenkostenvorauszahlung"),
        r("Verkäufe (privat)", I, "kleinanzeigen, vinted, ebay, momox, rebuy, wirkaufens"),
        // ---- beide Richtungen ----
        r(UMBUCHUNG, A, "umbuchung, eigenes konto, eigene konten, kontoübertrag, kontouebertrag, übertrag auf, uebertrag auf, tagesgeld, festgeld, extrakonto, kreditkartenabrechnung, visa-abrechnung, abrechnung visa, kreditkarte"),
        r("Wertpapiere & Sparen", A, "wertpapier, wp-abrechnung, sparplan, wertpapierkauf, kauf , verkauf, trade republic, scalable, flatex, consorsbank, smartbroker, justtrade, bausparkasse, bausparvertrag, lbs, schwäbisch hall, schwaebisch hall, wüstenrot, wuestenrot, bitpanda, coinbase, bison, krypto, typ:wertpapier"),
        r("Steuern & Abgaben", A, "finanzamt, steuer, bundeskasse, stadtkasse, gemeindekasse, kreiskasse, landeshauptkasse, kfz-steuer, grundsteuer, hundesteuer, zoll, bußgeld, bussgeld, verwarnungsgeld"),
        // ---- Ausgaben ----
        r("Wohnen", O, "miete, kaltmiete, warmmiete, mietzahlung, hausgeld, hausverwaltung, wohnungsbau, wohnungsgesellschaft, wohnungsgenossenschaft, baugenossenschaft, wohnbau, vonovia, leg immobilien, deutsche wohnen, nebenkosten, betriebskosten, müllabfuhr, muellabfuhr, abfallwirtschaft, schornsteinfeger, grundbesitzabgaben"),
        r("Energie & Wasser", O, "stadtwerke, strom, energie, erdgas, gasversorgung, wasserversorgung, wasserwerk, abwasser, e.on, eon, vattenfall, enbw, rwe, eprimo, yello, lichtblick, tibber, octopus, naturstrom, ostrom, entega, mainova, n-ergie, swm, heizöl, heizoel, fernwärme, fernwaerme, gasag, evm, ewe"),
        r("Telefon & Internet", O, "telekom, vodafone, o2, telefonica, 1&1, 1und1, congstar, unitymedia, freenet, mobilcom, klarmobil, drillisch, winsim, fraenk, aldi talk, lidl connect, netcologne, m-net, pyur, tele columbus, deutsche glasfaser, blau.de, simyo, ay yildiz, ortel, netzclub"),
        r("Versicherungen", O, "versicherung, versich., allianz, huk, ergo , axa, debeka, devk, generali, r+v, signal iduna, gothaer, zurich, lvm, provinzial, hdi, wwk, alte leipziger, nürnberger, nuernberger, continentale, barmenia, hansemerkur, hanse merkur, cosmosdirekt, haftpflicht, hausrat, württembergische, wuerttembergische, vhv, arag, roland rechtsschutz, rechtsschutz, verti, da direkt, getsafe, wgv"),
        r("Gesundheit", O, "apotheke, arzt, ärzt, zahnarzt, zahnärzt, praxis, klinik, krankenhaus, physiotherapie, physio, optiker, fielmann, apollo, hörgerät, aok, techniker krankenkasse, barmer, dak, ikk, bkk, krankenkasse, docmorris, shop apotheke, medpex, sanicare, labor, heilpraktiker, privatärztliche, medizinisch"),
        r("Lebensmittel & Drogerie", O, "rewe, edeka, e center, aldi, lidl, netto , netto marken, netto-marken, penny, kaufland, norma , norma filiale, globus, tegut, marktkauf, nahkauf, famila, denns, alnatura, bio company, dm-drogerie, dm drogerie, dm fil, dm-markt, rossmann, budni, bäckerei, baeckerei, backhaus, metzgerei, fleischerei, getränke, getraenke, flaschenpost, picnic, knuspr, hellofresh, wochenmarkt, hofladen, spar , coop, migros"),
        r("Restaurant & Café", O, "lieferando, mcdonalds, mcdonald, burger king, restaurant, ristorante, trattoria, pizzeria, pizza, cafe, café, coffee, starbucks, bistro, imbiss, döner, doener, kebab, kfc, subway, vapiano, wolt, uber eats, gaststätte, gaststaette, gasthaus, gasthof, brauhaus, biergarten, backwerk, nordsee, dean & david, sushi, bar , kantine, mensa"),
        r("Mobilität & Auto", O, "aral, shell, esso, jet tankstelle, jet dankt, totalenergies, agip, avia, star tankstelle, tankstelle, omv, bft, orlen, raiffeisen tank, deutsche bahn, db vertrieb, db fernverkehr, bahn.de, bvg, mvg, hvv, vbb, rmv, vrs, kvb, üstra, uestra, deutschlandticket, flixbus, flixtrain, uber, bolt, free now, freenow, share now, miles mobility, lime, adac, a.t.u, autowerkstatt, werkstatt, autohaus, reifen, parkhaus, parken, apcoa, easypark, parkster, contipark, maut, sixt, europcar, hertz, avis, tüv, tuev, dekra, ionity, ladestation, autowäsche, waschstraße, kfz"),
        r("Online-Handel", O, "amazon, amzn, otto gmbh, otto.de, otto versand, ebay, temu, aliexpress, kaufland.de, galaxus, idealo, klarna, wish.com, etsy"),
        r("Kleidung & Schuhe", O, "zalando, about you, h&m, hm.com, primark, c&a, deichmann, tk maxx, snipes, peek & cloppenburg, p&c, breuninger, shein, bonprix, vinted, esprit, s.oliver, jack & jones, only store, zara, mango, uniqlo, humanic, görtz, goertz, footlocker, foot locker, nike, adidas, puma"),
        r("Elektronik & Technik", O, "mediamarkt, media markt, saturn, cyberport, alternate, notebooksbilliger, conrad, apple store, gravis, mindfactory, caseking, euronics, reichelt"),
        r("Haushalt, Möbel & Baumarkt", O, "ikea, home24, westwing, wayfair, poco, roller gmbh, xxxlutz, höffner, hoeffner, porta möbel, obi, bauhaus, hornbach, toom, hagebau, globus baumarkt, action, tedi, kik, woolworth, tchibo, depot gmbh, jysk, dänisches bettenlager, thomas philipps, nanu-nana, butlers"),
        r("Abos & Medien", O, "netflix, spotify, disney, apple.com, itunes, google play, google one, google storage, google *, youtube, dazn, sky , rundfunk, beitragsservice, ard zdf, audible, kindle, joyn, rtl+, rtl plus, paramount, crunchyroll, deezer, tidal, playstation, xbox, nintendo, steam, microsoft, adobe, dropbox, icloud, chatgpt, openai, anthropic, patreon, zeitung, abo , abonnement, spiegel, faz, süddeutsche, sueddeutsche, readly, blinkist, duolingo, waipu, zattoo, magentatv"),
        r("Freizeit, Sport & Reisen", O, "fitness, mcfit, clever fit, fitx, urban sports, john reed, kino, cinemaxx, cineplex, uci, cinestar, theater, konzert, eventim, ticketmaster, museum, schwimmbad, therme, freibad, sportverein, turnverein, mitgliedsbeitrag, vereinsbeitrag, booking.com, airbnb, expedia, hotel, lufthansa, eurowings, ryanair, easyjet, condor, tui, holidaycheck, ab-in-den-urlaub, ferienwohnung, fewo, decathlon, intersport, sportscheck, thalia, hugendubel, buchhandlung, lotto, tipico"),
        r("Bildung & Kinder", O, "schule, kita, kindergarten, kindertagesstätte, hort, volkshochschule, vhs, universität, universitaet, hochschule, studiengebühr, semesterbeitrag, studierendenwerk, studentenwerk, nachhilfe, musikschule, babyone, mytoys, smyths, spielwaren, taschengeld"),
        r("Haustier", O, "fressnapf, zooplus, tierarzt, tierklinik, futterhaus, tiernahrung, hundeschule"),
        r("Spenden", O, "spende, unicef, caritas, diakonie, rotes kreuz, drk, greenpeace, wwf, ärzte ohne grenzen, aerzte ohne grenzen, misereor, brot für die welt, sos-kinderdorf, plan international, welthungerhilfe, tafel"),
        r("Kredit & Finanzierung", O, "kredit, darlehen, tilgung, ratenzahlung, rate , finanzierung, ratepay, santander, targobank, creditplus, auxmoney, smava, barclays, hanseatic, leasing, consors finanz, bnp paribas, cofidis, advanzia"),
        r("Bankgebühren", O, "kontoführung, kontofuehrung, gebühr, gebuehr, rechnungsabschluss, kontoabschluss, sollzins, dispozins, überziehungszins, ueberziehungszins, auslandseinsatz, kartenpreis, jahresgebühr, verwahrentgelt, typ:abschluss, typ:entgelt"),
        r("Bargeld", O, "geldautomat, bargeld, barauszahlung, bar-auszahlung, auszahlung gaa, gaa, atm, cash group, typ:gaa, typ:geldautomat, typ:auszahlung"),
        r("PayPal (Händler unbekannt)", O, "paypal"),
    )

    private fun m(cat: String, s: String): Pair<String, List<String>> =
        cat to s.split(',').map { it.trimStart() }.filter { it.isNotBlank() }

    /** Großes Verzeichnis deutscher/europäischer Ketten und Händler (Kartenzahlungen). Gleiche Trefferlogik wie Regeln. */
    internal val MERCHANTS: List<Pair<String, List<String>>> = listOf(
        m("Lebensmittel & Drogerie", "rewe, edeka, e-center, e center, marktkauf, aldi, lidl, netto , netto marken, penny, kaufland, norma , globus, tegut, nahkauf, famila, combi markt, k+k, hit markt, real , v-markt, v markt, wasgau, feneberg, bünting, buenting, jibi, citti, sky markt, hieber, denns, alnatura, basic bio, bio company, vollcorner, superbiomarkt, ebl naturkost, dm-drogerie, dm drogerie, dm markt, dm fil, dm , rossmann, müller drogerie, mueller drogerie, budni, budnikowsky, drogerie, edeka center, spar express, rewe to go, rewe city, nah und gut, nah & gut, getränke hoffmann, getraenke hoffmann, trinkgut, fristo, logo getränke, orterer, hol ab, flaschenpost, durstexpress, picnic, knuspr, gorillas, flink, getir, hellofresh, marley spoon, rapunzel, metro , selgros, transgourmet, asia markt, asiamarkt, go asia, türkischer markt, cagdas, bäckerei, baeckerei, backstube, backhaus, backshop, bakery, boulangerie, kamps, ditsch, wiener feinbäcker, steinecke, ihle, lila bäcker, junge die bäckerei, bäckerei junge, schäfer's, schaefers, sternenbäck, k&u bäckerei, malzers, oebel, harry brot, metzgerei, fleischerei, metzger, schlachterei, wurst, käserei, kaeserei, obst, gemüse, gemuese, hofladen, wochenmarkt, feinkost, kiosk, späti, spaeti, tabak, lotto-toto, presse & buch, press & books, zeitschriften, tankstellenshop"),
        m("Restaurant & Café", "mcdonald, mc donald, burger king, kfc, subway, five guys, hans im glück, hans im glueck, peter pane, l'osteria, losteria, vapiano, block house, maredo, nordsee, dean & david, dean&david, backwerk, coffee fellows, starbucks, tchibo coffee, balzac, espresso house, caffè nero, cafe nero, costa coffee, einstein kaffee, woyton, segafredo, bagel brothers, wienerwald, kochlöffel, kochloeffel, pizza hut, domino, call a pizza, joey's, joeys pizza, smileys, lieferando, wolt, uber eats, ubereats, deliveroo, foodora, too good to go, toogoodtogo, burgerme, burger me, ikea restaurant, ikea bistro, mensa, kantine, studierendenwerk, studentenwerk, sushi, ramen, pho , thai , asia imbiss, döner, doener, kebab, kebap, falafel, gyros, pizzeria, ristorante, trattoria, osteria, taverna, bistro, brasserie, gasthaus, gasthof, gaststätte, gaststaette, wirtshaus, brauhaus, bräu, braeu, biergarten, weinstube, kneipe, eiscafe, eiscafé, eisdiele, gelateria, confiserie, konditorei, café, cafe , cafe, coffee, kaffee, rösterei, roesterei, restaurant, imbiss, grill, burger, curry, snack, food, bowl, poke, bar , pub , lounge, cocktail, steakhouse, autohof, rasthof, raststätte, raststaette, tank & rast, serways, marché, marche mövenpick"),
        m("Mobilität & Auto", "aral, shell, esso, jet , jet tank, totalenergies, total , agip, eni , avia, star tankstelle, orlen, omv, bft, hem , hem tankstelle, westfalen tankstelle, oil!, oil tank, q1 , tamoil, classic tankstelle, team tankstelle, sb tank, tankstelle, tankcenter, tank , ladestation, ionity, enbw mobility, tesla supercharger, tesla , fastned, allego, elli , ewe go, maingau, plugsurfing, chargepoint, deutsche bahn, db vertrieb, db fernverkehr, db regio, db bahn, bahn.de, db automat, s-bahn, u-bahn, bvg, mvg, mvv, hvv, vbb, rmv, vrs, kvb, vrr, vgn, vvs, kvv, dvb, lvb, üstra, uestra, rheinbahn, bogestra, dsw21, swb , swa , vag , vgf, ssb, rnv, nahverkehr, verkehrsbetrieb, verkehrsverbund, deutschlandticket, d-ticket, flixbus, flixtrain, blablacar, uber , bolt , free now, freenow, taxi, mytaxi, share now, sharenow, miles mobility, we share, weshare, sixt, europcar, hertz, avis, enterprise rent, buchbinder, starcar, lime , tier , voi , dott , nextbike, call a bike, parkhaus, parkhäuser, parken, parking, parkplatz, parkautomat, parkster, easypark, paybyphone, park now, parknow, apcoa, contipark, q-park, qpark, interparking, peter park, maut, vignette, asfinag, autobahn, adac, a.t.u, atu , pitstop, euromaster, vergölst, vergoelst, reifen, werkstatt, autohaus, kfz, autoteile, kfzteile24, motointegrator, autodoc, waschstraße, waschstrasse, waschanlage, car wash, carwash, mr. wash, mr wash, tüv, tuev, dekra, gtü, gtue, zulassungsstelle"),
        m("Kleidung & Schuhe", "h&m, h & m, hm.com, primark, c&a, c & a, zara, bershka, pull&bear, pull & bear, stradivarius, massimo dutti, mango, uniqlo, new yorker, only , vero moda, jack & jones, jack&jones, s.oliver, s oliver, esprit, tom tailor, marc o'polo, marc o polo, street one, cecil, gerry weber, olymp, hugo boss, boss store, tommy hilfiger, calvin klein, levi, lacoste, guess, superdry, hollister, abercrombie, gap , adidas, nike, puma, reebok, asics, new balance, skechers, deichmann, görtz, goertz, reno schuhe, siemes, schuh, salamander, snipes, foot locker, footlocker, jd sports, sidestep, tk maxx, tkmaxx, takko, kik , ernsting, nkd, woolworth textil, peek & cloppenburg, peek&cloppenburg, p&c, anson, breuninger, galeria, karstadt, kaufhof, engelhorn, sinnleffers, wöhrl, woehrl, hirmer, ludwig beck, aldi textil, zalando, about you, aboutyou, shein, bonprix, otto mode, asos, vinted, outlet, designer outlet, modehaus, fashion, boutique, bekleidung, textil"),
        m("Elektronik & Technik", "mediamarkt, media markt, media-markt, saturn, expert , euronics, conrad, cyberport, notebooksbilliger, alternate, mindfactory, caseking, reichelt, apple store, apple.com/de, gravis, samsung, xiaomi, huawei, logitech, telekom shop, vodafone shop, o2 shop, handyshop, handy shop, gamestop, game stop, pc spezialist, berlet, medimax, ep: , ep:, electronic partner, lidl connect"),
        m("Haushalt, Möbel & Baumarkt", "ikea, obi , obi markt, bauhaus, hornbach, toom, hagebau, hellweg, globus baumarkt, bauking, raiffeisen markt, sonderpreis baumarkt, pflanzen kölle, pflanzen koelle, dehner, gartencenter, gärtnerei, gaertnerei, blumen, florist, fleurop, poco, roller , xxxlutz, xxl lutz, höffner, hoeffner, porta , segmüller, segmueller, möbel kraft, moebel kraft, mömax, moemax, sconto, opti-wohnwelt, jysk, dänisches bettenlager, home24, westwing, wayfair, depot gmbh, butlers, nanu-nana, nanu nana, action , tedi , tedi gmbh, euroshop, mäc geiz, maec geiz, thomas philipps, kodi , tchibo, woolworth, rofu, smyths, kaufhaus, søstrene grene, sostrene grene, flying tiger, hema , clas ohlson, wmf , zwilling, villeroy, rituals, yankee candle, schlüsseldienst, schuster, änderungsschneiderei, reinigung, wäscherei, waescherei, waschsalon"),
        m("Gesundheit", "apotheke, apo , pharmacy, docmorris, shop apotheke, shop-apotheke, medpex, sanicare, mycare, aponeo, fielmann, apollo optik, apollo-optik, krass optik, pro optik, optiker, optik, kind hörgeräte, kind hoergeraete, amplifon, geers, hörgeräte, hoergeraete, sanitätshaus, sanitaetshaus, orthopädie, orthopaedie, arztpraxis, zahnarztpraxis, praxis, klinik, krankenhaus, labor, physio, ergotherapie, logopädie, logopaedie, heilpraktiker, osteopath, dr. med, dr.med"),
        m("Körperpflege & Friseur", "friseur, frisör, frisoer, barber, barbershop, haarstudio, hair , haircut, klier, essanelle, ryf , cut & color, kosmetik, nagelstudio, nails, beauty, waxing, douglas, flaconi, parfümerie, parfuemerie, parfümerie pieper, mueller parfuemerie, the body shop, lush , kiko, rituals cosmetics, massage, wellness, solarium, sonnenstudio, tattoo, piercing"),
        m("Freizeit, Sport & Reisen", "decathlon, intersport, sportscheck, sport scheck, sport 2000, karstadt sports, bike , fahrrad, radhaus, zweirad, rose bikes, bike24, bergfreunde, globetrotter, jack wolfskin, mcfit, mc fit, clever fit, fitx, fitness first, john reed, urban sports, easyfit, kieser, ai fitness, injoy, sportpark, schwimmbad, hallenbad, freibad, therme, sauna, kletterhalle, boulder, bowling, minigolf, trampolin, lasertag, escape, kino, cinemaxx, cineplex, cinestar, uci , yorck, filmtheater, theater, oper , konzert, philharmonie, eventim, ticketmaster, reservix, adticket, museum, ausstellung, zoo , tierpark, wildpark, freizeitpark, europa-park, europapark, phantasialand, legoland, heide park, playmobil, sea life, booking.com, airbnb, expedia, hotels.com, trivago, hrs , hotel, hostel, motel, pension , gasthof hotel, a&o , meininger, ibis, motel one, b&b hotel, nh hotel, holiday inn, marriott, hilton, accor, lufthansa, eurowings, ryanair, easyjet, condor, tuifly, wizz, sunexpress, klm, air france, flughafen, airport, duty free, heinemann, tui , dertour, alltours, check24 reise, holidaycheck, ab-in-den-urlaub, camping, campingplatz, ferienwohnung, fewo, ferienhaus, skipass, bergbahn, seilbahn, lotto, lottoland, tipico, bwin, spielbank, casino, spielhalle, merkur spielothek, thalia, hugendubel, mayersche, osiander, buchhandlung, bücher, buecher, weltbild, spielwaren, toys, lego, games workshop, modellbau, hobby, bastel, idee. creativmarkt, idee creativ, gerstaecker, boesner, musikhaus, thomann, just music"),
        m("Abos & Medien", "netflix, spotify, disney plus, disneyplus, disney+, apple.com/bill, apple com bill, itunes, icloud, google play, google one, google storage, youtube, dazn, sky deutschland, wow tv, joyn, rtl+, rtlplus, paramount, crunchyroll, deezer, tidal, audible, kindle, amazon prime, prime video, amazon digital, amazon music, playstation, psn , xbox, microsoft, nintendo, steam, steampowered, epic games, ea.com, blizzard, ubisoft, twitch, adobe, dropbox, chatgpt, openai, anthropic, claude.ai, midjourney, github, notion, canva, patreon, onlyfans, readly, blinkist, duolingo, babbel, waipu, zattoo, magenta tv, dyn media, spiegel, zeit online, faz, süddeutsche, sueddeutsche, bild plus, welt plus, handelsblatt, heise, golem"),
        m("Online-Handel", "amazon, amzn, otto , otto.de, ebay, temu, aliexpress, alibaba, wish , etsy, kaufland.de, galaxus, idealo, check24, real.de, lidl.de, aldi-onlineshop, tchibo.de, bol.com, cdiscount, vente-privee, veepee, limango, westwing, avocadostore, shopify, wix , klarna, afterpay, ratepay, billpay, computop"),
        m("Haustier", "fressnapf, das futterhaus, futterhaus, zooplus, zoo & co, zoo zajac, tierarzt, tierklinik, tierpraxis, tierbedarf, hundesalon, hundeschule, reitstall, reitverein"),
        m("Bildung & Kinder", "babyone, baby one, mytoys, smyths toys, toys r us, spielzeug, kita, kindergarten, schule, schulbedarf, schreibwaren, mcpaper, mc paper, nanu, volkshochschule, vhs , musikschule, nachhilfe, schülerhilfe, schuelerhilfe, studienkreis, universität, universitaet, hochschule"),
        m("Spenden", "spende, donation, unicef, caritas, diakonie, rotes kreuz, drk , greenpeace, wwf , nabu , bund e.v., amnesty, ärzte ohne grenzen, aerzte ohne grenzen, msf , sos-kinderdorf, welthungerhilfe, tafel, betterplace, gofundme"),
        m("Bargeld", "geldautomat, atm , cash group, cashpool, bargeld, barauszahlung, cashback auszahlung"),
    )

    // ---------------- Heuristik für alles, was keine Regel trifft ----------------
    private val COMPANY = jsRegex("""\b(gmbh|ag|kg|ohg|ug|mbh|se|e\.\s?k\.?|e\.\s?v\.?|eg|gbr|ltd|limited|inc|llc|corp|s\.?a\.?r\.?l|sarl|s\.?a\.?|b\.?v\.?|n\.?v\.?|plc|holding|group|gruppe|bank|sparkasse|volksbank|kasse|versicherung|service|services|handel|vertrieb|verwaltung|zentrale|werke|stadt|gemeinde|amt|verlag|shop|store|markt|center|studio|praxis|kanzlei|apotheke|hotel|restaurant|café|cafe|bäckerei|systems|solutions|consulting|media|online|international|europe|deutschland|germany|co\.)\b""", ignoreCase = true)
    private val TITLES = jsRegex("""(^|\s)(herrn?|frau|dr\.?|prof\.?|med\.?|und|u\.|&)(?=\s|$)""", ignoreCase = true)
    private val NOT_A_NAME = jsRegex("""\d|@|\*|\.(com|de|net)\b""", ignoreCase = true)
    private val NAME_PART = Regex("""^[\p{Lu}][\p{L}'.-]*$""")
    private val NAME_PARTICLE = Regex("""^(von|van|de|der|zu|di|da|le|la)$""", RegexOption.IGNORE_CASE)
    private val SPACES2 = Regex("""\s{2,}""")
    private val SPACES = Regex("""\s+""")

    /** Sieht der Name nach einer Privatperson aus? („Max Mustermann“, „Mustermann, Erika“, „Herrn Dr. Max Muster“) */
    fun looksLikePerson(name: String): Boolean {
        val n = name.replace(TITLES, " ").replace(SPACES2, " ").trim()
        if (n.isEmpty() || n.length > 45 || NOT_A_NAME.containsMatchIn(n) || COMPANY.containsMatchIn(name)) return false
        val parts = n.replaceFirst(",", " ").split(SPACES).filter { it.isNotEmpty() }
        return parts.size in 2..5 && parts.all { NAME_PART.matches(it) || NAME_PARTICLE.matches(it) }
    }

    private fun h(cat: String, re: String) = cat to jsRegex(re)

    private val HEUR_OUT: List<Pair<String, Regex>> = listOf(
        h("Beratung, Recht & Steuerberatung", """rechtsanwalt|anwält|anwaelt|kanzlei|notar|steuerberat|lohnsteuerhilfe|inkasso|gerichtskasse|justizkasse"""),
        h("Behörden & Gebühren", """stadtverwaltung|stadt |gemeinde(?!werk)|landkreis|kreisverwaltung|landratsamt|bürgeramt|buergeramt|standesamt|ordnungsamt|zulassungsstelle|landesamt|bundesamt|landeskasse|bundesagentur|\bamt\b|behörde|behoerde|gebührenbescheid|verwaltungsgebühr|personalausweis|reisepass"""),
        h("Vereine & Mitgliedsbeiträge", """e\.\s?v\.|\bverein|stiftung|kirchengemeinde|förderverein|foerderverein|gewerkschaft|mitglied|beitrag 20\d\d|jahresbeitrag"""),
        h("Handwerker & Dienstleistungen", """handwerk|elektro|sanitär|sanitaer|heizungsbau|heizung |installat|maler|dachdecker|tischlerei|schreinerei|zimmerei|bauunternehm|gartenbau|gärtner|landschaftsbau|gebäudereinigung|reinigung|hausmeister|umzug|schlüsseldienst|schluesseldienst|kaminkehrer|wartung|reparatur|montage|fliesen|glaserei|schlosserei"""),
        h("Körperpflege & Friseur", """friseur|frisör|frisoer|barber|haarstudio|hair|kosmetik|nagelstudio|nails|massage|beauty|parfümerie|parfuemerie|douglas|flaconi|wellness|spa\b|tattoo"""),
        h("Restaurant & Café", """bäck|baeck|konditor|kaffee|coffee|espresso|eiscafe|eiscafé|gelato|grill|küche|kueche|kitchen|burger|pizza|asia|sushi|thai|wok|ramen|bistro|\bbar\b|\bpub\b|lounge|kneipe|imbiss|snack|food|dining|steakhouse|taverna|osteria|trattoria|curry|kebap|kebab|falafel|bowl|eatery|mensa|kantine|catering"""),
        h("Gesundheit", """apothek|pharma|medic|medizin|dental|zahn|ortho|therapie|therapeut|praxis|\bdr\.|dr\. med|klinik|labor|optik|akustik|sanitätshaus|sanitaetshaus|pflege"""),
        h("Mobilität & Auto", """tank|fuel|petrol|benzin|diesel|parking|parkhaus|parkplatz|garage|\bauto|kfz|car wash|carwash|waschanlage|reifen|taxi|cab\b|ticket|fahrkarte|verkehrsbetrieb|verkehrsverbund|nahverkehr|mobility|rental|mietwagen|charging|laden.*strom"""),
        h("Freizeit, Sport & Reisen", """hotel|hostel|motel|resort|ferien|urlaub|reise|travel|airline|airways|airport|flughafen|booking|camping|museum|zoo\b|tierpark|freizeitpark|kino|cinema|theater|konzert|festival|ticket|bowling|kletter|golf|sport|fitness|gym\b|schwimm|bad\b|therme|sauna|lotto|casino|wett"""),
        h("Lebensmittel & Drogerie", """supermarkt|lebensmittel|getränk|getraenk|feinkost|metzger|fleischer|obst|gemüse|gemuese|bio ?markt|biomarkt|naturkost|drogerie|kiosk|späti|spaeti|tabak|weinhandel|vinothek"""),
        h("Haushalt, Möbel & Baumarkt", """baumarkt|möbel|moebel|einrichtung|küchen|kuechen|deko|haushalt|garten|blumen|florist|gärtnerei|gaertnerei|raumausstatt|teppich|matratzen|betten"""),
        h("Kleidung & Schuhe", """mode|fashion|textil|bekleidung|schuh|shoes|outfit|jeans|boutique|sportswear"""),
        h("Elektronik & Technik", """elektronik|electronic|computer|handy|mobilfunk|technik|tech\b|software|hardware|apple|samsung|gaming"""),
        h("Bildung & Kinder", """schule|akademie|academy|seminar|kurs\b|kurse|weiterbildung|fortbildung|bücher|buecher|buch|verlag|bibliothek|spielzeug|spielwaren|kinder|baby"""),
        h("Abos & Medien", """abo\b|abonnement|subscription|membership|mitgliedschaft|premium|cloud|streaming|magazin|zeitschrift|zeitung|news"""),
        h("Online-Handel", """www\.|\.com\b|\.de\b|\.eu\b|\.net\b|online|\bshop\b|webshop|marketplace|mktp|versand"""),
        h("Einkäufe (Geschäfte, sonstige)", """markt|kaufhaus|warenhaus|galeria|center|outlet|store|laden|filiale|handel|retail"""),
    )
    private val HEUR_IN: List<Pair<String, Regex>> = listOf(
        h("Einnahmen aus Rechnungen / Selbständigkeit", """rechnung|re\.?-?nr|rg\.?-?nr|invoice|honorar|auftrag|projekt|leistung vom|leistungszeitraum"""),
        h("Geschenke & Privat", """geschenk|geburtstag|weihnacht|hochzeit|taufe|ostern|danke|für dich|fuer dich"""),
        h("Erstattungen & Rückzahlungen", """auslage|anteil|zurück|zurueck|rückzahlung|rueckzahlung|ausgleich|erstatt|gutschrift|kaution"""),
    )
    private val CARD = Regex("karte|visa|card|debit|girocard|maestro")
    private val BILL = jsRegex("""rechnung|re\.?-?nr|rg\.?-?nr|invoice|kunden-?nr|kundennummer|vertrags-?nr|vertragsnummer|mandat""")
    private val DEBIT = Regex("lastschrift|belastung|einzug")
    private val STANDING = Regex("dauerauftrag|standing")
    private val TRANSFER = Regex("überweisung|ueberweisung|übertrag|uebertrag|transfer|gutschrift")

    /** Alle Kategorienamen, die ohne eigene Regeln vorkommen können (für Auswahllisten und Übersetzungen). */
    val BUILT_IN: List<String> = buildList {
        DEFAULT_RULES.forEach { add(it.cat) }
        MERCHANTS.forEach { add(it.first) }
        HEUR_OUT.forEach { add(it.first) }
        HEUR_IN.forEach { add(it.first) }
        addAll(listOf(TO_PERSONS, FROM_PERSONS, FROM_COMPANIES, BILLS, OTHER_IN, OTHER_OUT))
    }.distinct()

    /** Kategorien, die die Heuristik schätzt (nicht sicher zugeordnet). */
    val HEURISTIC: Set<String> = (HEUR_OUT.map { it.first } + HEUR_IN.map { it.first } + listOf(TO_PERSONS, FROM_PERSONS, FROM_COMPANIES, BILLS)).toSet()

    fun isOther(cat: String): Boolean = cat.startsWith(OTHER_IN) || cat.startsWith(OTHER_OUT)

    internal fun heuristic(t: Transaction, typ: String, hay: String): String? {
        val outgoing = t.amount.isNegative
        val card = CARD.containsMatchIn(typ)
        val list = if (outgoing) HEUR_OUT else HEUR_IN
        // „Haarstudio Lisa“ ist keine Person: der Name enthält ein Branchenwort
        val nameLower = " ${t.counterparty.lowercase()} "
        val person = looksLikePerson(t.counterparty) && HEUR_OUT.none { it.second.containsMatchIn(nameLower) }
        // Bei Personen nur den Verwendungszweck auswerten (Namen wie „Becker“ sollen nicht „Bäckerei“ treffen)
        val text = if (person) " ${t.purpose} ".lowercase() else hay
        for ((cat, re) in list) if (re.containsMatchIn(text)) return cat
        if (person && !card) return if (outgoing) TO_PERSONS else FROM_PERSONS
        if (!outgoing && t.counterparty.isNotEmpty() && COMPANY.containsMatchIn(t.counterparty)) return FROM_COMPANIES
        if (outgoing && !card && BILL.containsMatchIn(text)) return BILLS
        return null
    }

    /** „Sonstige“ nach Zahlungsart aufschlüsseln, damit klar ist, was dahinter steckt. */
    internal fun fallback(t: Transaction, typ: String): String {
        val base = if (t.amount.isNegative) OTHER_OUT else OTHER_IN
        val kind = when {
            CARD.containsMatchIn(typ) -> KIND_CARD
            DEBIT.containsMatchIn(typ) -> KIND_DEBIT
            STANDING.containsMatchIn(typ) -> KIND_STANDING
            TRANSFER.containsMatchIn(typ) -> KIND_TRANSFER
            else -> ""
        }
        return if (kind.isNotEmpty()) "$base$KIND_SEPARATOR$kind" else base
    }

    internal fun isCard(typ: String): Boolean = CARD.containsMatchIn(typ)
}

/**
 * Ordnet Umsätze Kategorien zu. [rules] werden von oben nach unten geprüft (die erste passende gewinnt),
 * Zahlungen an oder von [ownIbans] sind Umbuchungen. Ergebnisse werden je Umsatz zwischengespeichert.
 */
class Categorizer(
    val rules: List<CategoryRule> = Categories.DEFAULT_RULES,
    ownIbans: Collection<String> = emptyList(),
) {
    private val own: Set<String> = ownIbans.filter { it.isNotBlank() }.map(::normIban).toSet()
    private val cache = HashMap<Transaction, Classification>()

    fun categorize(t: Transaction): String = classify(t).cat

    fun classify(t: Transaction): Classification = cache.getOrPut(t) { compute(t) }

    private fun compute(t: Transaction): Classification {
        val outgoing = t.amount.isNegative
        if (t.counterpartyIban.isNotEmpty() && normIban(t.counterpartyIban) in own) {
            return Classification(Categories.UMBUCHUNG, CategorySource.OWN)
        }
        val hay = " ${t.counterparty} ${t.purpose} ".lowercase()
        val typ = " ${t.typeText} ${t.typeKey} ".lowercase()
        val normH = normHay(hay)
        for (r in rules) {
            if (ruleHits(r, outgoing, hay, typ, normH)) return Classification(r.cat, CategorySource.RULE)
        }
        // eingebautes Händlerverzeichnis (nach den Regeln, vor der Schätzung)
        if (outgoing && (Categories.isCard(typ) || !Categories.looksLikePerson(t.counterparty))) {
            for ((cat, words) in Categories.MERCHANTS) {
                for (w in words) if (hit(normH, w) || hit(hay, w)) return Classification(cat, CategorySource.DICT)
            }
        }
        Categories.heuristic(t, typ, hay)?.let { return Classification(it, CategorySource.AUTO) }
        return Classification(Categories.fallback(t, typ), CategorySource.OTHER)
    }

    companion object {
        private val TYP = Regex("""^\s*typ:(.+)$""", RegexOption.IGNORE_CASE)

        /** Passt [r] auf einen Umsatz? Gleiche Prüfung wie beim Kategorisieren (Richtung, Suchbegriffe, „typ:“). */
        private fun ruleHits(r: CategoryRule, outgoing: Boolean, hay: String, typ: String, normH: String): Boolean {
            if (r.dir == RuleDirection.IN && outgoing) return false
            if (r.dir == RuleDirection.OUT && !outgoing) return false
            for (w in r.words.split(',')) {
                val m = TYP.matchEntire(w)
                val found = if (m != null) hit(typ, m.groupValues[1]) else hit(hay, w.trimStart()) || hit(normH, w.trimStart())
                if (found) return true
            }
            return false
        }

        /** Trifft die Regel [r] den Umsatz [t]? (Unabhängig davon, ob eine frühere Regel gewinnen würde.) */
        fun ruleMatches(r: CategoryRule, t: Transaction): Boolean {
            val hay = " ${t.counterparty} ${t.purpose} ".lowercase()
            return ruleHits(r, t.amount.isNegative, hay, " ${t.typeText} ${t.typeKey} ".lowercase(), normHay(hay))
        }

        // Zahlungsdienst-Präfixe („SUMUP *CAFE X“, „SQ *BAR“, „PAYPAL *SHOP“) entfernen, Trennzeichen zu Leerzeichen
        internal val PROCESSORS =jsRegex("""\b(sumup|sum up|sq|square|ztl|zettle|izettle|paypal|pp|lsp|stripe|crv|vr pay|vrpay|payone|adyen|mollie|klarna|google|apple pay|nayax|wpy|wl|ccv|concardis|nexi|unzer|sp|tst|dnh|gpay|amzn mktp)\s*\*\s*""")
        private val SEPARATORS = Regex("""[._*#/\\|+]+""")
        private val SPACES2 = Regex("""\s{2,}""")

        internal fun normHay(hay: String): String =
            " " + hay.lowercase().replace(PROCESSORS, " ").replace(SEPARATORS, " ").replace(SPACES2, " ").trim() + " "

        internal fun normIban(s: String): String = s.filterNot { it.isWhitespace() }.uppercase()

        private fun isWordChar(c: Char?): Boolean = c != null && c.isLetterOrDigit()

        /** Kurze Begriffe (< 6 Zeichen) nur am Wortanfang, längere überall. Leerzeichen am Ende („kauf “) = ganzes Wort. */
        internal fun hit(hay: String, raw: String): Boolean {
            val whole = raw.endsWith(' ')
            val k = raw.trim().lowercase()
            if (k.isEmpty()) return false
            val anywhere = k.length >= 6 && !whole
            var i = hay.indexOf(k)
            while (i != -1) {
                val startOk = anywhere || !isWordChar(hay.getOrNull(i - 1)) || !isWordChar(k[0])
                val endOk = !whole || !isWordChar(hay.getOrNull(i + k.length))
                if (startOk && endOk) return true
                i = hay.indexOf(k, i + 1)
            }
            return false
        }
    }
}
