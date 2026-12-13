// Erzeugt core/src/commonTest/.../insights/WebExpected.kt: Erwartungswerte aus der Finance Console
// (Kontolupe Server) fuer die Kotlin-Vergleichstests. Liest die Web-App nur.
//
//   node tools/web-expected.mjs ../finance-console > core/src/commonTest/kotlin/io/github/t0m5d1n3r/kontolupe/core/insights/WebExpected.kt
import path from 'node:path';
import { pathToFileURL } from 'node:url';
if (!process.argv[2]) { console.error('Aufruf: node tools/web-expected.mjs <Pfad zur Finance Console>'); process.exit(2); }
process.env.TZ ||= 'Europe/Berlin'; // Datumsrechnung der Web-App nutzt die lokale Zeitzone
const A = pathToFileURL(path.resolve(process.argv[2], 'app') + '/').href;
const { makeData } = await import(A + 'demo/data.mjs');
const I = await import(A + 'public/insights.mjs');
const S = await import(A + 'public/shared.mjs');

const c = (x) => Math.round(x * 100);
const q = (s) => JSON.stringify(s);
const today = new Date(2026, 11, 11);
const data = makeData(today);
S.setOwnIbans(data.accounts.map((a) => a.account.iban));
const tx = data.tx;
const out = [];
out.push(`// count=${tx.length} sumCents=${tx.reduce((s, t) => s + c(Number(t.amount.value)), 0)}`);

// Kategorien je Umsatz-Referenz
out.push('val webDemoCategories = mapOf(');
for (const t of tx) out.push(`    ${q(t.reference)} to ${q(S.categorize(t))},`);
out.push(')');

// Monatsauswertung November 2026
const nov = tx.filter((t) => t.bookingDate.startsWith('2026-11'));
const sm = S.summarize(nov);
out.push(`// summarize Nov: in=${c(sm.in)} out=${c(sm.out)} count=${sm.count}`);
out.push('val webNovCategories = listOf(');
for (const x of sm.categories) out.push(`    Triple(${q(x.cat)}, ${c(x.sum)}L, ${x.count}),`);
out.push(')');

// Budgets
const bs = I.budgetStatus(tx, S.DEFAULT_RULES, { 'Lebensmittel & Drogerie': 300, 'Abos & Medien': 20 }, today);
out.push('val webBudgets = listOf(');
for (const b of bs) out.push(`    WebBudget(${q(b.cat)}, ${c(b.limit)}L, ${c(b.cur)}L, ${c(b.prev)}L, ${c(b.ly)}L, ${c(b.projected)}L, ${q(b.level || '')}),`);
out.push(')');

// Wiederkehrende Zahlungen
for (const inc of [false, true]) {
  const rec = S.recurring(tx.filter((t) => t.bookingStatus !== 'NOTBOOKED'), { incoming: inc });
  out.push(`val webRecurring${inc ? 'In' : 'Out'} = listOf(`);
  for (const r of rec) out.push(`    WebRec(${q(r.key)}, ${q(r.interval)}, ${c(r.amount)}L, ${c(r.perMonth)}L, ${r.count}, ${q(r.last)}, ${q(r.next)}, ${r.gapDays}, ${r.directDebit}),`);
  out.push(')');
}

// Radar
const rad = I.radar(tx, today);
out.push('val webRadar = listOf(');
for (const a of rad) out.push(`    WebAlert(${q(a.type)}, ${q(a.level)}, ${q(a.name)}, ${q(a.key)}, ${q(a.date)}), // ${a.text}`);
out.push(')');

// Prognose
const fc = I.forecast(4200.5, tx, today);
out.push(`// forecast start=${c(fc.start)} end=${c(fc.end)} low=${c(fc.low)} sumIn=${c(fc.sumIn)} sumOut=${c(fc.sumOut)} varDaily=${c(fc.varDaily)} remaining=${fc.remaining} points=${fc.points.length}`);
out.push('val webForecastEvents = listOf(');
for (const e of fc.events) out.push(`    Triple(${q(e.d)}, ${c(e.a)}L, ${q(e.name)}),`);
out.push(')');
out.push('val webForecastPoints = listOf(' + fc.points.map((p) => c(p.y) + 'L').join(', ') + ')');

// Prognose an einem anderen Tag (Monatsanfang, Gehalt noch offen)
const today2 = new Date(2026, 10, 1);
const data2 = makeData(new Date(2026, 11, 11));
const fc2 = I.forecast(1000, data2.tx.filter((t) => t.bookingDate <= '2026-10-31'), today2);
out.push(`// forecast2 end=${c(fc2.end)} low=${c(fc2.low)} sumIn=${c(fc2.sumIn)} sumOut=${c(fc2.sumOut)} varDaily=${c(fc2.varDaily)} remaining=${fc2.remaining} events=${fc2.events.length}`);

// Ziele
const gs = I.goalStatus({ name: 'Urlaub', target: 10000, accountId: 'ACC2', deadline: '2027-06-30' }, { ACC2: 8000 }, today);
out.push(`// goal ${JSON.stringify(gs)}`);
const gs2 = I.goalStatus({ name: 'Auto', target: 5000, saved: 1250.5, deadline: '2026-12-31' }, {}, today);
out.push(`// goal2 ${JSON.stringify(gs2)}`);

// Kategorisierung einzelner Faelle
const cases = [
  // name, purpose, typeText, typeKey, amount, iban
  ['Arbeitgeber GmbH', 'Gehalt November', 'Übertrag / Überweisung', 'TRANSFER', 3500, 'DE11'],
  ['Max Mustermann', 'Miete Dezember', 'Übertrag / Überweisung', 'TRANSFER', 800, ''],
  ['Hausverwaltung Schmidt', 'Miete Wohnung', 'Lastschrift', 'DIRECT_DEBIT', -1200, ''],
  ['', 'REWE MARKT//BERLIN/DE 2026-11-02T10:00', 'Kartenverfügung', 'CARD_TRANSACTION', -23.5, ''],
  ['SUMUP *CAFE ROSA', 'Kartenzahlung', 'Kartenverfügung', 'CARD_TRANSACTION', -4.2, ''],
  ['PayPal Europe S.a.r.l. et Cie S.C.A', 'PP.1234.PP . Netflix International, Ihr Einkauf bei Netflix', 'Lastschrift', 'DIRECT_DEBIT', -13.99, ''],
  ['PayPal Europe S.a.r.l. et Cie S.C.A', 'PP.1234.PP . Kleiner Laden, Ihr Einkauf bei Kleiner Laden', 'Lastschrift', 'DIRECT_DEBIT', -19.99, ''],
  ['Erika Musterfrau', 'Geschenk Geburtstag', 'Übertrag / Überweisung', 'TRANSFER', 50, ''],
  ['Erika Musterfrau', 'Danke fürs Auslegen', 'Übertrag / Überweisung', 'TRANSFER', -30, ''],
  ['Herrn Dr. Max Becker', 'Rückzahlung Auslage', 'Übertrag / Überweisung', 'TRANSFER', 25, ''],
  ['Max Becker', 'Essen', 'Übertrag / Überweisung', 'TRANSFER', -15, ''],
  ['Haarstudio Lisa', 'Haarschnitt', 'Übertrag / Überweisung', 'TRANSFER', -35, ''],
  ['Ingenieurbüro Weber GmbH', 'Rechnung 2026-17', 'Übertrag / Überweisung', 'TRANSFER', 1200, ''],
  ['Muster AG', 'Rückerstattung Bestellung', 'Übertrag / Überweisung', 'TRANSFER', 49.9, ''],
  ['Firma Beispiel', 'Kundennummer 4711 Vertrag', 'Lastschrift', 'DIRECT_DEBIT', -88, ''],
  ['Firma Beispiel', 'irgendwas', 'Lastschrift', 'DIRECT_DEBIT', -9, ''],
  ['', '', 'Kartenverfügung', 'CARD_TRANSACTION', -9, ''],
  ['', '', '', '', 5, ''],
  ['', 'Bargeldauszahlung', 'Auszahlung GAA', 'ATM', -100, ''],
  ['comdirect bank AG', 'Kontoführungsentgelt', 'Abschluss', 'TRANSFER', -4.9, ''],
  ['comdirect bank AG', 'Habenzinsen', 'Abschluss', 'TRANSFER', 1.23, ''],
  ['Eigenes Tagesgeld', 'Sparen', 'Übertrag / Überweisung', 'TRANSFER', -500, 'DE00 9999 8888 7777 6666 55'],
  ['Finanzamt Musterstadt', 'Erstattung ESt 2025', 'Übertrag / Überweisung', 'TRANSFER', 640, ''],
  ['Finanzamt Musterstadt', 'Kfz-Steuer', 'Lastschrift', 'DIRECT_DEBIT', -120, ''],
  ['Stadtwerke Muster', 'Abschlag Strom', 'Lastschrift', 'DIRECT_DEBIT', -79, ''],
  ['Vodafone GmbH', 'Kundenkonto 123', 'Lastschrift', 'DIRECT_DEBIT', -39.99, ''],
  ['Allianz Versicherungs-AG', 'Haftpflicht', 'Lastschrift', 'DIRECT_DEBIT', -65, ''],
  ['Techniker Krankenkasse', 'Erstattung Bonusprogramm', 'Übertrag / Überweisung', 'TRANSFER', 120, ''],
  ['DB Vertrieb GmbH', 'Deutschlandticket', 'Lastschrift', 'DIRECT_DEBIT', -58, ''],
  ['ARAL Station 123', 'Tanken', 'Kartenverfügung', 'CARD_TRANSACTION', -70, ''],
  ['AMZN Mktp DE', 'Bestellung 302-111', 'Lastschrift', 'DIRECT_DEBIT', -27.4, ''],
  ['Zalando SE', 'Bestellung', 'Lastschrift', 'DIRECT_DEBIT', -60, ''],
  ['Ikea Deutschland', 'Einkauf', 'Kartenverfügung', 'CARD_TRANSACTION', -199, ''],
  ['Spotify AB', 'Spotify Premium', 'Lastschrift', 'DIRECT_DEBIT', -10.99, ''],
  ['McFit GmbH', 'Mitgliedsbeitrag', 'Lastschrift', 'DIRECT_DEBIT', -29.9, ''],
  ['Kita Sonnenschein e.V.', 'Elternbeitrag', 'Übertrag / Überweisung', 'TRANSFER', -250, ''],
  ['Fressnapf', 'Futter', 'Kartenverfügung', 'CARD_TRANSACTION', -32, ''],
  ['UNICEF', 'Spende', 'Übertrag / Überweisung', 'TRANSFER', -50, ''],
  ['Santander Consumer Bank', 'Rate 12/48', 'Lastschrift', 'DIRECT_DEBIT', -210, ''],
  ['Trade Republic Bank', 'Sparplan', 'Lastschrift', 'DIRECT_DEBIT', -100, ''],
  ['Bäckerei Müller', 'Kartenzahlung', 'Kartenverfügung', 'CARD_TRANSACTION', -6.4, ''],
  ['Café Central', 'Frühstück', 'Kartenverfügung', 'CARD_TRANSACTION', -18, ''],
  ['Pizzeria Da Mario', 'Abendessen', 'Kartenverfügung', 'CARD_TRANSACTION', -42, ''],
  ['Zahnarztpraxis Dr. Weiß', 'Rechnung', 'Übertrag / Überweisung', 'TRANSFER', -180, ''],
  ['Elektro Meier GmbH', 'Rechnung Elektroinstallation', 'Übertrag / Überweisung', 'TRANSFER', -1450, ''],
  ['Rechtsanwalt Kanzlei Schulz', 'Honorar', 'Übertrag / Überweisung', 'TRANSFER', -300, ''],
  ['Stadtverwaltung Musterstadt', 'Gebühr Personalausweis', 'Übertrag / Überweisung', 'TRANSFER', -37, ''],
  ['Turnverein 1880 e.V.', 'Beitrag 2026', 'Lastschrift', 'DIRECT_DEBIT', -60, ''],
  ['Hotel Seeblick', 'Übernachtung', 'Kartenverfügung', 'CARD_TRANSACTION', -240, ''],
  ['Shop XY', 'www.shopxy.de Bestellung', 'Kartenverfügung', 'CARD_TRANSACTION', -15, ''],
  ['Kaufhaus Nord', 'Filiale 12', 'Kartenverfügung', 'CARD_TRANSACTION', -22, ''],
  ['Kindergeld Familienkasse', 'KG-Nr. 123', 'Übertrag / Überweisung', 'TRANSFER', 255, ''],
  ['Jobcenter', 'Leistung', 'Übertrag / Überweisung', 'TRANSFER', 500, ''],
  ['Max Mustermann', 'Verkauf Fahrrad über Kleinanzeigen', 'Übertrag / Überweisung', 'TRANSFER', 150, ''],
  ['dm-drogerie markt', 'Einkauf', 'Kartenverfügung', 'CARD_TRANSACTION', -12.3, ''],
  ['ALDI SUED', 'Einkauf', 'Kartenverfügung', 'CARD_TRANSACTION', -40, ''],
  ['NETTO MARKEN-DISCOUNT', 'Einkauf', 'Kartenverfügung', 'CARD_TRANSACTION', -18, ''],
  ['Einkaufszentrum', 'Kauf', 'Kartenverfügung', 'CARD_TRANSACTION', -5, ''],
  ['Rundfunk ARD ZDF DRadio', 'Beitragsnummer 123', 'Lastschrift', 'DIRECT_DEBIT', -55.08, ''],
  ['Visa', 'Visa-Abrechnung', 'Lastschrift', 'DIRECT_DEBIT', -400, ''],
  ['Herr Müller', 'Taschengeld', 'Dauerauftrag', 'STANDING_ORDER', -20, ''],
  ['Lisa Meyer', 'Anteil Urlaub', 'Übertrag / Überweisung', 'TRANSFER', 300, ''],
  ['Lisa Meyer', 'Urlaub Anteil', 'Übertrag / Überweisung', 'TRANSFER', -300, ''],
  ['Unbekannt 123', 'xyz', 'Übertrag / Überweisung', 'TRANSFER', -10, ''],
  ['Unbekannt 123', 'xyz', 'Übertrag / Überweisung', 'TRANSFER', 10, ''],
  ['Max Mustermann', 'xyz', 'Lastschrift', 'DIRECT_DEBIT', 10, ''],
];
const own = data.accounts.map((a) => a.account.iban);
out.push('val categoryCases = listOf(');
for (const [name, p, text, key, amount, iban] of cases) {
  const t = { amount: { value: String(amount) }, [amount < 0 ? 'creditor' : 'remitter']: { holderName: name, iban }, remittanceInfo: p, transactionType: { text, key } };
  const r = S.classify(t);
  out.push(`    Case(${q(name)}, ${q(p)}, ${q(text)}, ${q(key)}, ${c(amount)}L, ${q(iban)}, ${q(r.cat)}, ${q(r.src)}),`);
}
out.push(')');
for (const n of ['Max Mustermann', 'Mustermann, Erika', 'Herrn Dr. Max Muster', 'Haarstudio Lisa', 'Arbeitgeber GmbH', 'max mustermann', 'Café Rosa', 'Anna von der Heide', 'A B C D E F', 'Jean-Luc Picard', "O'Neill Sean"])
  out.push(`// person ${q(n)} ${S.looksLikePerson(n)}`);
// eigene Regel vor den Standardregeln
const rules2 = [{ cat: 'Hobby', dir: 'out', words: 'modellbau, rewe ' }, ...S.DEFAULT_RULES];
for (const [name, p, amount] of [['REWE Markt GmbH', 'REWE SAGT DANKE', -20], ['Modellbau Kramer', 'Bausatz', -40], ['REWE Markt GmbH', 'Rückgabe', 20]]) {
  const t = { amount: { value: String(amount) }, [amount < 0 ? 'creditor' : 'remitter']: { holderName: name }, remittanceInfo: p, transactionType: { text: 'Kartenverfügung', key: 'CARD' } };
  out.push(`// rule ${q(name)} ${amount} -> ${q(S.categorize(t, rules2))}`);
}
const header = `package io.github.t0m5d1n3r.kontolupe.core.insights

// Erwartungswerte aus der Finance Console (app/public/shared.mjs, insights.mjs), erzeugt mit
// tools/web-expected.mjs aus makeData(2026-12-11) und einzelnen Faellen. Betraege in Cent (Math.round(x * 100)).
// Nicht von Hand aendern, sondern neu erzeugen, wenn sich die Logik in der Finance Console aendert.

internal data class WebBudget(val cat: String, val limit: Long, val cur: Long, val prev: Long, val ly: Long, val projected: Long, val level: String)
internal data class WebRec(val key: String, val interval: String, val amount: Long, val perMonth: Long, val count: Int, val last: String, val next: String, val gapDays: Number, val directDebit: Boolean)
internal data class WebAlert(val type: String, val level: String, val name: String, val key: String, val date: String)
internal data class Case(val name: String, val purpose: String, val typeText: String, val typeKey: String, val cents: Long, val iban: String, val cat: String, val src: String)

internal object WebExpected {
`;
process.stdout.write(header + out.map((l) => '    ' + l).join('\n') + '\n}\n');
