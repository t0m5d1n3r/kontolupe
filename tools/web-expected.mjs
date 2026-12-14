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
// ---------------- Etappe 3: Steuern, Depot, Postbox ----------------
const kq = (s) => JSON.stringify(String(s)).replace(/\$/g, '\\$'); // Kotlin-String (auch "$" maskiert)
const dbl = (x) => (Number.isInteger(x) ? x.toFixed(1) : String(x));
const R = S.DEFAULT_RULES;

// Steuer-Übersicht je Bereich
for (const y of [2026, 2025]) {
  const g = I.taxSummary(tx, y, R);
  out.push(`val webTax${y} = listOf(`);
  for (const x of g) out.push(`    WebTaxGroup(${kq(x.id)}, ${x.items.length}, ${c(x.sum)}L, listOf(${x.items.map((t) => kq(t.reference)).join(', ')})),`);
  out.push(')');
}
// Beleg-Checkliste: Profilvorschlag und Stand ohne / mit Bearbeitung
{
  const g = I.taxSummary(tx, 2026, R);
  const prof = I.suggestProfile(g);
  out.push(`val webProfile2026 = mapOf(${Object.entries(prof).map(([k, v]) => `${kq(k)} to ${v}`).join(', ')})`);
  const checks = { lstb: 'done', kv: 'done', sanierung: 'na', krypto: 'na' };
  for (const [name, ch] of [['Open', {}], ['Edited', checks]]) {
    const s = I.checklistStatus(g, prof, ch);
    out.push(`// checklist${name} total=${s.total} done=${s.done} open=${s.open}`);
    out.push(`val webChecklist${name} = WebChecklist(${s.total}, ${s.done}, ${s.open}, listOf(`);
    for (const i of s.items) out.push(`    WebCheck(${kq(i.id)}, ${i.hits}, ${c(i.sum)}L, ${i.relevant}, ${kq(i.state)}),`);
    out.push('))');
  }
}
// Steuer-Paket: CSV und ausgewählte Postbox-Dokumente (buildTaxPack mit nachgebauter Bank)
{
  const { buildTaxPack } = await import(A + 'automation.mjs');
  const { fakeCd } = await import(A + 'demo/data.mjs');
  const d2 = makeData(today);
  d2.docs.push(
    { documentId: 'X1', name: 'Ex-post-Kosteninformation 2025', dateCreation: '2026-03-02', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X2', name: 'Steuerliche Mitteilung Vorabpauschale 2025', dateCreation: '2026-01-06', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X3', name: 'Depotauszug zum 31.12.2025', dateCreation: '2026-01-03', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X4', name: 'Kontoauszug Nr. 3/2026', dateCreation: '2026-04-01', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X5', name: 'Rechnungsabschluss vom 30.09.2026', dateCreation: '2026-10-01', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X6', name: 'Dividendengutschrift iShares Core MSCI World', dateCreation: '2025-12-20', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X7', name: 'Finanzreport Nr. 12 per 01.12.2025', dateCreation: '2026-01-02', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X8', name: 'Kosteninformation 2024', dateCreation: '2026-02-01', mimeType: 'application/pdf', advertisement: false },
    { documentId: 'X9', name: 'Ertragsgutschrift Werbung', dateCreation: '2026-02-01', mimeType: 'application/pdf', advertisement: true },
  );
  out.push(`val webPackDocs = listOf(`);
  for (const d of d2.docs) out.push(`    WebDoc(${kq(d.documentId)}, ${kq(d.name)}, ${kq(d.dateCreation)}, ${d.advertisement}),`);
  out.push(')');
  for (const y of [2026, 2025]) {
    const pack = await buildTaxPack(fakeCd(d2), y, { rules: R, notes: {}, settings: {} }, { withDocs: true });
    const files = pack.files.map((f) => f.name).filter((n) => n.includes('/postbox/')).map((n) => n.split('/postbox/')[1]).sort();
    out.push(`val webPackFiles${y} = listOf(${files.map(kq).join(', ')})`);
    if (y === 2026) out.push(`val webTaxCsv2026 = ${kq(pack.files.find((f) => f.name.endsWith('.csv')).data)}`);
  }
}
// Dokumentart und Dateiname
{
  const names = ['Finanzreport Nr. 11 per 01.11.2026', 'Dividendengutschrift iShares Core MSCI World', 'Werbung: Neue Konditionen', 'Jahressteuerbescheinigung 2025',
    'Wertpapierabrechnung Kauf SAP SE', 'Wertpapierabrechnung Verkauf iShares Core MSCI World IE00B4L5Y983', 'Ex-post-Kosteninformation 2025',
    'Steuerliche Mitteilung Vorabpauschale 2025', 'Depotauszug zum 31.12.2025', 'Kontoauszug Nr. 3/2026', 'Ertragsgutschrift ISIN DE0007164600',
    'Mitteilung über Kapitalmaßnahme', 'Ausschüttung Fonds XY', 'Bestätigung Freistellungsauftrag', '', '  Hinweis ', 'Kosteninformation für 2025 – Wertpapiere',
    'Rechnungsabschluss vom 30.09.2026', 'Ertragsausschüttung Deka 2026', 'Steuerbescheinigung 2025 für Privatkonten'];
  out.push('val webDocTypes = listOf(');
  for (const n of names) out.push(`    ${kq(n)} to ${kq(S.docType({ name: n }))},`);
  out.push(')');
  const files = [['Finanzreport Nr. 11 per 01.11.2026', '2026-11-02', 'application/pdf'], ['a/b:c*?"<>|d', '', 'application/pdf'], ['', '2026-01-01', 'text/html'],
    ['  Viel   Platz  ', '2026-05-05', 'application/pdf'], ['X'.repeat(120), '2026-01-02', 'application/pdf']];
  out.push('val webDocFiles = listOf(');
  for (const [n, d, m] of files) out.push(`    Triple(${kq(n)}, ${kq(d)}, ${kq(S.docFileName({ name: n, dateCreation: d }, m === 'text/html' ? 'html' : 'pdf'))}),`);
  out.push(')');
}
// Dividenden-Kalender, Freistellungsauftrag, Kosten
{
  const div = I.dividendCalendar(tx, R, today);
  out.push(`// dividends last12=${c(div.last12)}`);
  out.push(`val webDivMonths = listOf(${div.months.map((m) => `Triple(${kq(m.month)}, ${c(m.paid)}L, ${c(m.expected)}L)`).join(', ')})`);
  const inc = (list) => list.map((x) => `WebIncome(${kq(x.d)}, ${c(x.a)}L, ${kq(x.name)}, ${kq(x.kind)})`).join(', ');
  out.push(`val webDivUpcoming = listOf(${inc(div.upcoming)})`);
  out.push(`val webDivReceived = listOf(${inc(div.received)})`);
  for (const f of [1000, 100]) { const s = I.fsaStatus(tx, R, 2026, f); out.push(`// fsa${f} income=${c(s.income)} used=${c(s.used)} rest=${c(s.rest)} exceeded=${s.exceeded}`); }
  for (const y of [2026, 2025]) {
    const cs = I.costSummary(tx, R, y);
    out.push(`// cost${y} total=${c(cs.total)} items=${cs.items.length}`);
    out.push(`val webCostKinds${y} = listOf(${cs.kinds.map((k) => `${kq(k.kind)} to ${c(k.sum)}L`).join(', ')})`);
  }
  // Erträge mit verschiedenen Verwendungszwecken (Name und Art)
  const cases = [['comdirect bank AG', 'Dividendengutschrift iShares Core MSCI World WKN A0RPWH', 'Kupon/Dividende'],
    ['comdirect bank AG', 'Ertragsgutschrift ISIN IE00B4L5Y983 Stk. 120 per 15.03.2026', 'Übertrag / Überweisung'], ['comdirect bank AG', 'Zinsgutschrift', 'Abschluss'],
    ['comdirect bank AG', 'Habenzinsen 01.01.-31.03.2026', 'Abschluss'], ['Bundesrepublik', 'Kupon 2,5% Bundesanleihe 2030', 'Übertrag / Überweisung'],
    ['comdirect bank AG', '', 'Kupon/Dividende'], ['', '', 'Kupon/Dividende'], ['Fonds AG', 'Ausschüttung Zinsfonds', 'Übertrag / Überweisung']];
  const ctx = cases.map(([n, p, typeText], i) => ({ reference: 'I' + i, bookingStatus: 'BOOKED', bookingDate: '2026-03-15', amount: { value: '10', unit: 'EUR' }, remitter: { holderName: n }, remittanceInfo: p, transactionType: { key: 'TRANSFER', text: typeText } }));
  out.push('val webIncomeCases = listOf(');
  for (const [i, [n, p, typeText]] of cases.entries()) {
    // capitalIncome ist nicht exportiert: über den Kalender (Ertrag liegt in den letzten 12 Monaten)
    const hit = I.dividendCalendar([ctx[i]], R, new Date(2026, 5, 1)).received[0];
    out.push(`    WebIncomeCase(${kq(n)}, ${kq(p)}, ${kq(typeText)}, ${hit ? kq(hit.name) : 'null'}, ${hit ? kq(hit.kind) : 'null'}),`);
  }
  out.push(')');
}
// Vorabpauschale und Aufteilung mit den Demo-Positionen
{
  const fsa = I.fsaStatus(tx, R, 2026, 1000);
  for (const [bz, rest] of [[2.53, fsa.rest], [2.29, 0], [3.1, 50]]) {
    const vp = I.vorabpauschale(data.positions, bz, rest);
    out.push(`// vorab bz=${bz} rest=${rest} vp=${c(vp.vp)} taxable=${c(vp.taxable)} tax=${c(vp.tax)} rows=${vp.rows.map((r) => `${r.isin}:${c(r.vp)}:${r.tf}:${c(r.taxable)}`).join(',')}`);
  }
  const alloc = (name, meta, targets) => {
    const al = I.allocation(data.positions, meta, targets);
    const sl = (xs) => `listOf(${xs.map((x) => `WebSlice(${kq(x.label)}, ${c(x.v)}L, ${dbl(x.pct)})`).join(', ')})`;
    out.push(`val webAlloc${name} = WebAllocation(${sl(al.type)}, ${sl(al.region)}, ${sl(al.sector)}, listOf(${al.hints.map((x) => `WebHint(${kq(x.region)}, ${dbl(x.target)}, ${dbl(x.actual)}, ${dbl(x.diffPct)}, ${c(x.diffEur)}L)`).join(', ')}), ${dbl(al.tgtSum)})`);
  };
  alloc('Plain', {}, {});
  alloc('Targets', { DE0007164600: { region: '', sector: 'Technologie' }, IE00BKM4GZ66: { region: 'Asien/Pazifik', sector: '' } }, { 'Welt (gemischt)': 60, 'Schwellenländer': 30, 'Deutschland': 10 });
  // Region, Art, Fonds und Teilfreistellung einzelner Wertpapiere
  const pos = [['iShares Core MSCI World UCITS ETF', 'IE00B4L5Y983', 'ETF'], ['iShares Core MSCI EM IMI UCITS ETF', 'IE00BKM4GZ66', 'ETF'], ['Xtrackers DAX UCITS ETF', 'LU0274211480', 'ETF'],
    ['iShares Core EURO STOXX 50', 'IE0008471009', 'ETF'], ['iShares Core S&P 500 UCITS ETF', 'IE00B5BMR087', 'ETF'], ['Vanguard FTSE Japan', 'IE00B95PGT31', 'ETF'],
    ['Xtrackers MSCI China', 'LU0514695690', 'ETF'], ['iShares Global Clean Energy', 'IE00B1XNHC34', 'ETF'], ['Apple Inc.', 'US0378331005', 'SHARE'], ['Nestlé SA', 'CH0038863350', 'SHARE'],
    ['Toyota', 'JP3633400001', 'SHARE'], ['Vale', 'BRVALEACNOR0', 'SHARE'], ['Unbekannt AG', 'XS1234567890', ''], ['Deka Immobilien Europa', 'DE0009809566', 'FUND'],
    ['Some Bond 2030', 'DE0001102580', 'BOND'], ['Gold ETC', 'DE000A0S9GB0', 'ETC'], ['Turbo Call DAX', 'DE000HG1ABC1', 'WARRANT'], ['ARERO Der Weltfonds', 'LU0360863863', 'FUND'],
    ['iShares Global Aggregate Bond', 'IE00B3F81409', 'ETF'], ['Amundi Multi-Asset Portfolio', 'LU1234567890', 'FUND'], ['Tesla', 'US88160R1014', 'STOCK'], ['xyz', '', ''],
    ['Allianz Rentenfonds', 'DE0008471400', ''], ['US Treasury Bond ETF', 'IE00BYZ28V50', 'ETF']];
  out.push('val webPositions = listOf(');
  for (const [n, isin, typ] of pos) {
    const p = { instrument: { name: n, isin, staticData: { instrumentType: typ } }, currentValue: { value: '1000', unit: 'EUR' } };
    out.push(`    WebPos(${kq(n)}, ${kq(isin)}, ${kq(typ)}, ${kq(I.autoRegion(p))}, ${kq(I.autoType(p))}, ${I.isFund(p)}, ${dbl(I.partialExemption(p))}),`);
  }
  out.push(')');
}

// ---------------- Etappe 4: Suchbegriff für Regeln aus einem Umsatz ----------------
{
  out.push('val webKeywords = mapOf(');
  for (const t of tx) out.push(`    ${kq(t.reference)} to ${kq(S.suggestKeyword(t))},`);
  out.push(')');
  const kwCases = [
    // name, Verwendungszweck, Betrag
    ['PayPal (Europe) S.a r.l. et Cie, S.C.A.', 'PP.1234.PP . Ihr Einkauf bei Zalando SE, Artikel 4711', -49.9],
    ['PayPal Europe', 'PP.5678.PP 1004567890123 Musikhaus Thomann Bestellung', -129],
    ['Klarna Bank AB', 'Zahlung an Otto GmbH & Co KG. Rechnung 123', -80],
    ['', 'REWE MARKT//BERLIN/DE 2026-11-02T10:12:13 KFN 1 VJ 1234', -23.45],
    ['VISA Debitkarte', 'SUMUP *CAFE ROSA//HAMBURG/DE Kartenzahlung', -4.5],
    ['', 'Kartenzahlung girocard 12.11.2026 Edeka Center Nr. 4711 sagt danke', -61.2],
    ['SQ *BAR CENTRAL', 'Kartenverfügung', -12],
    ['Stadtwerke Muster GmbH', 'Abschlag Strom Kd-Nr 123456', -79],
    ['Hausverwaltung Schmidt e.V.', 'Miete', -1200],
    ['A', 'x', -1],
    ['Deutsche Telekom AG', 'Rechnung 01/2026', -39.95],
    ['Max Mustermann', 'Danke fürs Essen', 25],
    ['DB Vertrieb GmbH', 'Fahrkarte 2026-11-03', -59],
    ['Amazon EU S.a.r.l.', 'AMZN Mktp DE*AB12CD', -19.99],
  ];
  out.push('val webKeywordCases = listOf(');
  for (const [name, p, amount] of kwCases) {
    const t = { amount: { value: String(amount) }, [amount < 0 ? 'creditor' : 'remitter']: { holderName: name }, remittanceInfo: p };
    out.push(`    Triple(${kq(name)}, ${kq(p)}, ${kq(S.suggestKeyword(t))}),`);
  }
  out.push(')');
}

const header = `package io.github.t0m5d1n3r.kontolupe.core.insights

// Erwartungswerte aus der Finance Console (app/public/shared.mjs, insights.mjs, automation.mjs), erzeugt mit
// tools/web-expected.mjs aus makeData(2026-12-11) und einzelnen Faellen. Betraege in Cent (Math.round(x * 100)).
// Nicht von Hand aendern, sondern neu erzeugen, wenn sich die Logik in der Finance Console aendert.

internal data class WebBudget(val cat: String, val limit: Long, val cur: Long, val prev: Long, val ly: Long, val projected: Long, val level: String)
internal data class WebRec(val key: String, val interval: String, val amount: Long, val perMonth: Long, val count: Int, val last: String, val next: String, val gapDays: Number, val directDebit: Boolean)
internal data class WebAlert(val type: String, val level: String, val name: String, val key: String, val date: String)
internal data class Case(val name: String, val purpose: String, val typeText: String, val typeKey: String, val cents: Long, val iban: String, val cat: String, val src: String)
internal data class WebTaxGroup(val id: String, val count: Int, val sum: Long, val refs: List<String>)
internal data class WebCheck(val id: String, val hits: Int, val sum: Long, val relevant: Boolean, val state: String)
internal data class WebChecklist(val total: Int, val done: Int, val open: Int, val items: List<WebCheck>)
internal data class WebDoc(val id: String, val name: String, val date: String, val ad: Boolean)
internal data class WebIncome(val date: String, val cents: Long, val name: String, val kind: String)
internal data class WebIncomeCase(val counterparty: String, val purpose: String, val typeText: String, val name: String?, val kind: String?)
internal data class WebSlice(val label: String, val cents: Long, val pct: Double)
internal data class WebHint(val region: String, val target: Double, val actual: Double, val diffPct: Double, val diffEur: Long)
internal data class WebAllocation(val type: List<WebSlice>, val region: List<WebSlice>, val sector: List<WebSlice>, val hints: List<WebHint>, val targetSum: Double)
internal data class WebPos(val name: String, val isin: String, val type: String, val region: String, val assetType: String, val fund: Boolean, val tf: Double)

internal object WebExpected {
`;
process.stdout.write(header + out.map((l) => '    ' + l).join('\n') + '\n}\n');
