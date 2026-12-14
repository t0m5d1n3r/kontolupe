// Erzeugt die Texte der Etappe 3 (Steuern, Depot-Analysen, Postbox) in allen 12 Sprachen.
//
//   node tools/web-strings.mjs <Pfad zur Finance Console>
//
// Die meisten Texte gibt es schon in der Web-App (app/public/locales/*.json, Schlüssel = keyId des deutschen
// Textes); die Übersetzungen werden von dort übernommen, damit beide Apps dieselben Begriffe verwenden.
// Texte, die es nur in der Android-App gibt, stehen unten in APP_ONLY mit allen Übersetzungen.
//
// Ausgabe:
//   app/src/main/res/values*/strings_web.xml          benannte Texte (R.string.…) und Texte des Kerns (w_<keyId>)
//   app/src/main/kotlin/…/ui/WebTexts.kt               Zuordnung deutscher Kerntext → R.string.w_<keyId>
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const web = process.argv[2];
if (!web) { console.error('Aufruf: node tools/web-strings.mjs <Pfad zur Finance Console>'); process.exit(2); }
const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const P = (f) => pathToFileURL(join(web, 'app', 'public', f)).href;
const { keyId } = await import(P('i18n.mjs'));
const I = await import(P('insights.mjs'));

const LANGS = ['en', 'de', 'fr', 'es', 'it', 'nl', 'pl', 'pt', 'tr', 'ru', 'uk', 'zh'];
const FOLDER = { en: 'values', zh: 'values-b+zh+Hans' };
const loc = Object.fromEntries(LANGS.map((l) => [l, JSON.parse(readFileSync(join(web, 'app', 'public', 'locales', l + '.json'), 'utf8'))]));

// ---------------------------------------------------------------- Texte des Kerns (deutsch im Kotlin-Code)
const CORE = new Set();
const add = (s) => { if (s) CORE.add(s); };
for (const g of I.TAX_GROUPS) { add(g.label); add(g.anlage); add(g.hint); }
for (const c of I.TAX_CHECKLIST) { add(c.sec); add(c.label); add(c.hint); }
for (const [, label] of I.TAX_PROFILE) add(label);
for (const r of I.REGIONS) add(r);
for (const s of ['Technologie', 'Gesundheit', 'Finanzen', 'Industrie', 'Konsum', 'Energie', 'Versorger', 'Immobilien', 'Rohstoffe', 'Telekommunikation', 'breit gestreut', 'nicht zugeordnet']) add(s);
for (const s of ['ETF', 'Fonds', 'Anleihe', 'Zertifikat/ETC', 'Aktie', 'Sonstige', 'Kapitalertrag']) add(s);

// ---------------------------------------------------------------- benannte Texte der App
// Wert = deutscher Text der Web-App (Übersetzung von dort) oder Objekt mit allen Sprachen (nur Android).
const NAMED = {
  more_tax: 'Steuern',
  more_postbox: 'Postbox',
  depot_sec_positions: 'Positionen',
  depot_sec_allocation: 'Aufteilung',
  depot_price: 'Kurs',
  depot_purchase_value: 'Einstandswert',
  dividend_title: 'Dividenden- und Zinskalender',
  dividend_last12: 'Erträge letzte 12 Monate',
  dividend_expected: 'erwartet (gleiche Termine wie im Vorjahr)',
  dividend_none: 'Keine Erträge in den letzten 12 Monaten gefunden.',
  dividend_interest: 'Zinsen',
  dividend_dividend: 'Dividende/Ausschüttung',
  fsa_title: 'Freistellungsauftrag {0}',
  fsa_free: 'Freistellungsauftrag frei: {0}.',
  fsa_exhausted: 'Freistellungsauftrag ausgeschöpft.',
  capital_income: 'Kapitalerträge {0}: {1}',
  vorab_title: 'Vorabpauschale {0} (Schätzung)',
  vorab_detail: 'steuerpflichtig ca. {0} · Basiszins {1} % · Abbuchung Anfang {2}',
  vorab_text: 'Obergrenze: aktueller Wert × Basiszins × 0,7, abzüglich Teilfreistellung (Aktienfonds 30 %). Tatsächlich zählt der Wert am 1.1., gedeckelt auf den Wertzuwachs des Jahres und gemindert um Ausschüttungen. Steuer ≈ 26,375 % auf den Teil oberhalb des freien Freistellungsauftrags. Basiszins und Freistellungsauftrag stellst du unter „Steuern“ ein.',
  vorab_none: 'Keine Fonds/ETFs im Depot.',
  vorab_tf: 'Teilfreist.',
  costs_title: 'Bank- und Depotkosten {0}',
  costs_text: 'Separat gebuchte Entgelte (Kontoführung, Depot, Zinsen …). Orderkosten stecken meist im Kaufbetrag – die genaue Aufstellung liefert die „Ex-post-Kosteninformation“ in der Postbox. Laufende Fondskosten (TER) werden vom Fondsvermögen abgezogen.',
  alloc_title: 'Aufteilung & Zielverteilung',
  alloc_text: 'Die comdirect-API liefert keine Regionen/Branchen. Sie werden aus Name und ISIN geschätzt (z. B. „MSCI World“ → Welt) – hier kannst du sie korrigieren und Zielanteile festlegen. Ab 5 Prozentpunkten Abweichung erscheint ein Hinweis zum Umschichten.',
  alloc_by_type: 'Nach Art',
  alloc_by_region: 'Nach Region',
  alloc_by_sector: 'Nach Branche',
  alloc_hint_buy: '{0}: Ziel {1} %, aktuell {2} % → ca. {3} zukaufen (oder Sparplan anpassen)',
  alloc_hint_sell: '{0}: Ziel {1} %, aktuell {2} % → ca. {3} zu viel (oder Sparplan anpassen)',
  alloc_hint_none: '{0}: kein Ziel festgelegt, aktuell {1} %',
  alloc_balanced: 'Alle Regionen liegen höchstens 5 Prozentpunkte neben dem Ziel. 👍',
  alloc_edit: 'Zielverteilung und Zuordnung bearbeiten',
  alloc_region: 'Region',
  alloc_sector: 'Branche',
  tax_title: 'Steuer-Übersicht {0}',
  tax_year: 'Steuerjahr',
  tax_settings: 'Einstellungen',
  tax_disclaimer: 'Diese Übersicht ersetzt keine Belege. Maßgeblich sind Rechnungen, Zuwendungsbestätigungen und die Jahressteuerbescheinigung der comdirect. Die Zuordnung erfolgt automatisch über Stichwörter und Kategorien – bitte prüfen.',
  tax_no_advice: 'ohne Gewähr, keine Steuerberatung',
  tax_accounts_hint: 'Vorsortierte Zahlungen aus {0} Konto/Konten – Grundlage für dich oder deinen Steuerberater',
  tax_checklist_title: 'Beleg-Checkliste {0}',
  tax_checklist_progress: '{0} von {1} erledigt',
  tax_checklist_text: 'Was trifft auf dich zu? Danach richtet sich, welche Belege aufgeführt sind. Punkte mit 💳 hat die App in deinen Umsätzen erkannt – dafür lohnt es sich, den Beleg herauszusuchen.',
  tax_checklist_note: 'Belege musst du meist nicht einreichen, aber aufbewahren. Beträge und Grenzen: Rechtsstand 2025/2026, ohne Gewähr – keine Steuerberatung.',
  tax_state_open: 'offen',
  tax_state_done: 'erledigt',
  tax_state_na: 'nicht relevant',
  tax_hits: '💳 {0} Zahlung(en) in {1} gefunden · {2}',
  tax_more_items: '{0} weitere Punkte anzeigen (laut Profil nicht zutreffend)',
  tax_less_items: 'Nur zutreffende anzeigen',
  vorab_vp: 'Vorabp.',
  vorab_taxable: 'steuerpfl.',
  tax_group_summary: '{0} Zahlung(en) · {1}',
  tax_capital_title: 'Kapitalerträge und Freistellungsauftrag',
  tax_fsa_label: 'Freistellungsauftrag bei comdirect (€)',
  tax_basiszins_label: 'Basiszins {0} (%)',
  tax_basiszins_text: 'Den Basiszins für die Vorabpauschale veröffentlicht das Bundesfinanzministerium jeweils im Januar (2024: 2,29 %, 2025: 2,53 %).',
  tax_csv: 'CSV (Excel)',
  tax_pack_title: 'Steuer-Paket {0}',
  tax_pack_docs: 'Postbox-Dokumente beilegen',
  tax_pack_busy: 'Erstelle Paket – Postbox-Dokumente werden einzeln geladen, das kann etwas dauern …',
  tax_pack_done: 'Fertig: {0} Postbox-Dokument(e) enthalten.',
  tax_pack_failed: '{0} Dokument(e) konnten nicht abgerufen werden.',
  pack_created: 'Steuer-Paket {0} – erstellt {1} mit Kontolupe',
  pack_readme_pdf: 'Steuer-Uebersicht_{0}.pdf: vorsortierte Zahlungen nach steuerlichen Bereichen',
  pack_readme_csv: 'Zahlungen_{0}.csv: dieselben Zahlungen als Tabelle (Excel)',
  pack_readme_postbox: 'postbox/: {0} steuerrelevante Dokumente aus der comdirect-Postbox (Abrechnungen, Gutschriften, Steuerbescheinigung, Ex-post-Kosteninformation)',
  pack_readme_jstb: 'Die Jahressteuerbescheinigung erscheint meist bis Ende März. Fehlt sie im Paket, später erneut erstellen.',
  pack_readme_checklist: 'Die Beleg-Checkliste in der PDF zeigt, welche Belege noch fehlen (Stand aus der App).',
  pdf_page: 'Seite {0} von {1}',
  postbox_search: 'Suchen (Name, z. B. Finanzreport, Dividende, ISIN …)',
  postbox_hide_ads: 'Werbung ausblenden',
  postbox_unread_only: 'nur ungelesene',
  postbox_loading: 'Lade Postbox …',
  postbox_empty: 'Keine Dokumente für diesen Filter',
  postbox_ad: 'Werbung',
  action_open: 'Öffnen',
  action_refresh: 'Aktualisieren',

  // ---- nur in der Android-App
  depot_sec_income: {
    en: 'Income', de: 'Erträge', fr: 'Revenus', es: 'Rendimientos', it: 'Proventi', nl: 'Opbrengsten', pl: 'Dochody', pt: 'Rendimentos',
    tr: 'Getiriler', ru: 'Доходы', uk: 'Доходи', zh: '收益',
  },
  depot_sec_costs: {
    en: 'Costs', de: 'Kosten', fr: 'Frais', es: 'Costes', it: 'Costi', nl: 'Kosten', pl: 'Koszty', pt: 'Custos',
    tr: 'Maliyetler', ru: 'Расходы', uk: 'Витрати', zh: '费用',
  },
  costs_none: {
    en: 'No separately booked fees found.', de: 'Keine separat gebuchten Entgelte gefunden.', fr: 'Aucun frais comptabilisé séparément.',
    es: 'No se encontraron comisiones cargadas por separado.', it: 'Nessuna commissione addebitata separatamente.', nl: 'Geen apart geboekte kosten gevonden.',
    pl: 'Nie znaleziono osobno zaksięgowanych opłat.', pt: 'Nenhuma taxa lançada separadamente.', tr: 'Ayrıca kaydedilmiş ücret bulunamadı.',
    ru: 'Отдельно списанных комиссий не найдено.', uk: 'Окремо списаних комісій не знайдено.', zh: '未找到单独记账的费用。',
  },
  alloc_target_label: {
    en: 'Target share (%)', de: 'Zielanteil (%)', fr: 'Part cible (%)', es: 'Porcentaje objetivo (%)', it: 'Quota obiettivo (%)', nl: 'Doelaandeel (%)',
    pl: 'Udział docelowy (%)', pt: 'Percentagem-alvo (%)', tr: 'Hedef pay (%)', ru: 'Целевая доля (%)', uk: 'Цільова частка (%)', zh: '目标占比 (%)',
  },
  alloc_targets_title: {
    en: 'Target allocation by region', de: 'Zielverteilung nach Region', fr: 'Répartition cible par région', es: 'Distribución objetivo por región',
    it: 'Ripartizione obiettivo per regione', nl: 'Doelverdeling per regio', pl: 'Docelowy podział według regionów', pt: 'Distribuição-alvo por região',
    tr: 'Bölgeye göre hedef dağılım', ru: 'Целевое распределение по регионам', uk: 'Цільовий розподіл за регіонами', zh: '按地区的目标分配',
  },
  alloc_targets_sum: {
    en: 'Sum of targets: {0} %', de: 'Summe der Ziele: {0} %', fr: 'Somme des objectifs : {0} %', es: 'Suma de objetivos: {0} %', it: 'Somma degli obiettivi: {0} %',
    nl: 'Som van de doelen: {0} %', pl: 'Suma celów: {0} %', pt: 'Soma dos objetivos: {0} %', tr: 'Hedeflerin toplamı: %{0}', ru: 'Сумма целей: {0} %',
    uk: 'Сума цілей: {0} %', zh: '目标合计：{0} %',
  },
  alloc_auto: {
    en: 'automatic: {0}', de: 'automatisch: {0}', fr: 'automatique : {0}', es: 'automático: {0}', it: 'automatico: {0}', nl: 'automatisch: {0}',
    pl: 'automatycznie: {0}', pt: 'automático: {0}', tr: 'otomatik: {0}', ru: 'автоматически: {0}', uk: 'автоматично: {0}', zh: '自动：{0}',
  },
  tax_incomplete: {
    en: 'Transactions are only available from {1} onwards, so the totals for {0} are incomplete.',
    de: 'Umsätze liegen erst ab {1} vor – die Summen für {0} sind unvollständig.',
    fr: 'Les opérations ne sont disponibles qu’à partir du {1} : les totaux pour {0} sont incomplets.',
    es: 'Solo hay movimientos a partir del {1}, por lo que los totales de {0} están incompletos.',
    it: 'I movimenti sono disponibili solo dal {1}: i totali per il {0} sono incompleti.',
    nl: 'Transacties zijn pas vanaf {1} beschikbaar – de totalen voor {0} zijn onvolledig.',
    pl: 'Transakcje są dostępne dopiero od {1} – sumy za {0} są niepełne.',
    pt: 'Só há movimentos a partir de {1}, por isso os totais de {0} estão incompletos.',
    tr: 'İşlemler yalnızca {1} tarihinden itibaren mevcut; {0} toplamları eksik.',
    ru: 'Операции доступны только с {1}, поэтому суммы за {0} неполные.',
    uk: 'Операції доступні лише з {1}, тому суми за {0} неповні.',
    zh: '交易记录仅从 {1} 起可用，因此 {0} 年的合计不完整。',
  },
  tax_groups_empty: {
    en: 'No matching payments found in this year.', de: 'In diesem Jahr wurden keine passenden Zahlungen gefunden.',
    fr: 'Aucun paiement correspondant trouvé pour cette année.', es: 'No se encontraron pagos correspondientes en este año.',
    it: 'Nessun pagamento corrispondente trovato in quest’anno.', nl: 'Geen passende betalingen gevonden in dit jaar.',
    pl: 'W tym roku nie znaleziono pasujących płatności.', pt: 'Não foram encontrados pagamentos correspondentes neste ano.',
    tr: 'Bu yıl için eşleşen ödeme bulunamadı.', ru: 'В этом году подходящих платежей не найдено.', uk: 'Цього року відповідних платежів не знайдено.',
    zh: '本年度未找到相关付款。',
  },
  tax_pack_text: {
    en: 'A ZIP for you or your tax advisor: PDF overview of all pre-sorted payments, the same data as CSV and – when connected – the tax-relevant documents from the Postbox.',
    de: 'Ein ZIP für dich oder deinen Steuerberater: PDF-Übersicht mit allen vorsortierten Zahlungen, dieselben Daten als CSV und – wenn verbunden – die steuerrelevanten Postbox-Dokumente.',
    fr: 'Un ZIP pour vous ou votre conseiller fiscal : aperçu PDF de tous les paiements pré-triés, les mêmes données en CSV et, si vous êtes connecté, les documents fiscaux de la Postbox.',
    es: 'Un ZIP para ti o tu asesor fiscal: resumen en PDF de todos los pagos preclasificados, los mismos datos en CSV y, si estás conectado, los documentos fiscales de la Postbox.',
    it: 'Uno ZIP per te o il tuo consulente fiscale: riepilogo PDF di tutti i pagamenti preordinati, gli stessi dati in CSV e, se connesso, i documenti fiscali della Postbox.',
    nl: 'Een ZIP voor jou of je belastingadviseur: PDF-overzicht van alle voorgesorteerde betalingen, dezelfde gegevens als CSV en – indien verbonden – de fiscaal relevante Postbox-documenten.',
    pl: 'ZIP dla Ciebie lub doradcy podatkowego: przegląd PDF wszystkich wstępnie posortowanych płatności, te same dane jako CSV oraz – po połączeniu – dokumenty podatkowe z Postbox.',
    pt: 'Um ZIP para si ou para o seu consultor fiscal: resumo em PDF de todos os pagamentos pré-ordenados, os mesmos dados em CSV e – se estiver ligado – os documentos fiscais da Postbox.',
    tr: 'Sizin veya vergi danışmanınız için bir ZIP: önceden sıralanmış tüm ödemelerin PDF özeti, aynı veriler CSV olarak ve – bağlıysanız – Postbox’taki vergiyle ilgili belgeler.',
    ru: 'ZIP для вас или вашего налогового консультанта: PDF-обзор всех предварительно отсортированных платежей, те же данные в CSV и – при подключении – налоговые документы из Postbox.',
    uk: 'ZIP для вас або вашого податкового консультанта: PDF-огляд усіх попередньо відсортованих платежів, ті самі дані у CSV та – за наявності з’єднання – податкові документи з Postbox.',
    zh: '为你或你的税务顾问准备的 ZIP：包含所有预先分类付款的 PDF 概览、相同数据的 CSV，以及（已连接时）Postbox 中与税务相关的文件。',
  },
  tax_pack_offline: {
    en: 'Not connected to comdirect: the package will not contain Postbox documents.',
    de: 'Nicht mit comdirect verbunden: Das Paket enthält keine Postbox-Dokumente.',
    fr: 'Non connecté à comdirect : le paquet ne contiendra pas de documents de la Postbox.',
    es: 'Sin conexión con comdirect: el paquete no incluirá documentos de la Postbox.',
    it: 'Non connesso a comdirect: il pacchetto non conterrà documenti della Postbox.',
    nl: 'Niet verbonden met comdirect: het pakket bevat geen Postbox-documenten.',
    pl: 'Brak połączenia z comdirect: pakiet nie będzie zawierał dokumentów z Postbox.',
    pt: 'Sem ligação à comdirect: o pacote não incluirá documentos da Postbox.',
    tr: 'comdirect’e bağlı değil: paket Postbox belgelerini içermeyecek.',
    ru: 'Нет подключения к comdirect: пакет не будет содержать документы из Postbox.',
    uk: 'Немає з’єднання з comdirect: пакет не міститиме документів із Postbox.',
    zh: '未连接 comdirect：该压缩包将不包含 Postbox 文件。',
  },
  tax_pack_create: {
    en: 'Create tax package (ZIP)', de: 'Steuer-Paket erstellen (ZIP)', fr: 'Créer le paquet fiscal (ZIP)', es: 'Crear paquete fiscal (ZIP)',
    it: 'Crea pacchetto fiscale (ZIP)', nl: 'Belastingpakket maken (ZIP)', pl: 'Utwórz pakiet podatkowy (ZIP)', pt: 'Criar pacote fiscal (ZIP)',
    tr: 'Vergi paketi oluştur (ZIP)', ru: 'Создать налоговый пакет (ZIP)', uk: 'Створити податковий пакет (ZIP)', zh: '创建税务资料包 (ZIP)',
  },
  action_share: {
    en: 'Share', de: 'Teilen', fr: 'Partager', es: 'Compartir', it: 'Condividi', nl: 'Delen', pl: 'Udostępnij', pt: 'Partilhar',
    tr: 'Paylaş', ru: 'Поделиться', uk: 'Поділитися', zh: '分享',
  },
  postbox_offline: {
    en: 'The Postbox is loaded directly from comdirect. Connect first (push approval) to see your documents.',
    de: 'Die Postbox wird direkt bei comdirect abgerufen. Verbinde dich zuerst (Push-Freigabe), um deine Dokumente zu sehen.',
    fr: 'La Postbox est chargée directement depuis comdirect. Connectez-vous d’abord (validation push) pour voir vos documents.',
    es: 'La Postbox se carga directamente desde comdirect. Conéctate primero (aprobación push) para ver tus documentos.',
    it: 'La Postbox viene caricata direttamente da comdirect. Collegati prima (approvazione push) per vedere i tuoi documenti.',
    nl: 'De Postbox wordt rechtstreeks bij comdirect opgehaald. Maak eerst verbinding (pushgoedkeuring) om je documenten te zien.',
    pl: 'Postbox jest pobierany bezpośrednio z comdirect. Najpierw połącz się (zatwierdzenie push), aby zobaczyć dokumenty.',
    pt: 'A Postbox é carregada diretamente da comdirect. Ligue-se primeiro (aprovação push) para ver os seus documentos.',
    tr: 'Postbox doğrudan comdirect’ten yüklenir. Belgelerinizi görmek için önce bağlanın (push onayı).',
    ru: 'Postbox загружается напрямую из comdirect. Сначала подключитесь (push-подтверждение), чтобы увидеть документы.',
    uk: 'Postbox завантажується безпосередньо з comdirect. Спершу під’єднайтеся (push-підтвердження), щоб побачити документи.',
    zh: 'Postbox 直接从 comdirect 获取。请先连接（推送确认）以查看你的文件。',
  },
  postbox_unread: {
    en: 'unread', de: 'ungelesen', fr: 'non lu', es: 'no leído', it: 'non letto', nl: 'ongelezen', pl: 'nieprzeczytany', pt: 'não lido',
    tr: 'okunmadı', ru: 'не прочитано', uk: 'не прочитано', zh: '未读',
  },
  postbox_count: {
    en: '{0} documents', de: '{0} Dokumente', fr: '{0} documents', es: '{0} documentos', it: '{0} documenti', nl: '{0} documenten',
    pl: 'Dokumenty: {0}', pt: '{0} documentos', tr: '{0} belge', ru: 'Документов: {0}', uk: 'Документів: {0}', zh: '{0} 份文件',
  },
  open_no_app: {
    en: 'No app found to open this document.', de: 'Keine App zum Öffnen dieses Dokuments gefunden.', fr: 'Aucune application trouvée pour ouvrir ce document.',
    es: 'No se encontró ninguna app para abrir este documento.', it: 'Nessuna app trovata per aprire questo documento.', nl: 'Geen app gevonden om dit document te openen.',
    pl: 'Nie znaleziono aplikacji do otwarcia tego dokumentu.', pt: 'Nenhuma app encontrada para abrir este documento.', tr: 'Bu belgeyi açacak uygulama bulunamadı.',
    ru: 'Не найдено приложение для открытия этого документа.', uk: 'Не знайдено застосунку для відкриття цього документа.', zh: '未找到可打开此文件的应用。',
  },
  more_tax_text: {
    en: 'Tax overview, document checklist and tax package', de: 'Steuer-Übersicht, Beleg-Checkliste und Steuer-Paket',
    fr: 'Aperçu fiscal, liste des justificatifs et paquet fiscal', es: 'Resumen fiscal, lista de justificantes y paquete fiscal',
    it: 'Riepilogo fiscale, checklist dei documenti e pacchetto fiscale', nl: 'Belastingoverzicht, checklist bewijsstukken en belastingpakket',
    pl: 'Przegląd podatkowy, lista dokumentów i pakiet podatkowy', pt: 'Resumo fiscal, lista de comprovativos e pacote fiscal',
    tr: 'Vergi özeti, belge kontrol listesi ve vergi paketi', ru: 'Налоговый обзор, список документов и налоговый пакет',
    uk: 'Податковий огляд, список документів і податковий пакет', zh: '税务概览、凭证清单和税务资料包',
  },
  more_postbox_text: {
    en: 'View and share documents from comdirect', de: 'Dokumente von comdirect ansehen und teilen', fr: 'Consulter et partager les documents de comdirect',
    es: 'Ver y compartir documentos de comdirect', it: 'Visualizza e condividi i documenti di comdirect', nl: 'Documenten van comdirect bekijken en delen',
    pl: 'Przeglądaj i udostępniaj dokumenty z comdirect', pt: 'Ver e partilhar documentos da comdirect', tr: 'comdirect belgelerini görüntüle ve paylaş',
    ru: 'Просмотр и отправка документов comdirect', uk: 'Перегляд і надсилання документів comdirect', zh: '查看和分享来自 comdirect 的文件',
  },
  op_documents: {
    en: 'Loading Postbox', de: 'Postbox abrufen', fr: 'Chargement de la Postbox', es: 'Cargando la Postbox', it: 'Caricamento Postbox', nl: 'Postbox ophalen',
    pl: 'Pobieranie Postbox', pt: 'A carregar a Postbox', tr: 'Postbox yükleniyor', ru: 'Загрузка Postbox', uk: 'Завантаження Postbox', zh: '获取 Postbox',
  },
  op_document: {
    en: 'Loading document', de: 'Dokument abrufen', fr: 'Chargement du document', es: 'Cargando documento', it: 'Caricamento documento', nl: 'Document ophalen',
    pl: 'Pobieranie dokumentu', pt: 'A carregar documento', tr: 'Belge yükleniyor', ru: 'Загрузка документа', uk: 'Завантаження документа', zh: '获取文件',
  },

  // ---------------------------------------------------------------- Etappe 4: Umsätze (Suche, Filter, Details, Export)
  tx_period: 'Zeitraum',
  tx_account: 'Konto',
  tx_all_accounts: 'Alle Konten',
  tx_category: 'Kategorie',
  tx_all_categories: 'Alle Kategorien',
  tx_direction: 'Richtung',
  tx_all_directions: 'Alle Richtungen',
  tx_only_in: 'Nur Eingänge',
  tx_only_out: 'Nur Ausgänge',
  tx_clear_filters: 'Filter aufheben',
  period_30d: 'Letzte 30 Tage',
  period_90d: 'Letzte 90 Tage',
  period_12m: 'Letzte 12 Monate',
  period_this_month: 'Aktueller Monat',
  period_last_month: 'Vormonat',
  period_this_year: 'Laufendes Jahr',
  period_last_year: 'Vorjahr',
  tx_booking_date: 'Buchungstag',
  tx_purpose: 'Verwendungszweck',
  tx_counterparty_iban: 'IBAN Gegenpartei',
  tx_type: 'Umsatzart',
  tx_mandate: 'Mandatsreferenz',
  tx_creditor_id: 'Gläubiger-ID',
  tx_estimated: 'automatisch geschätzt',
  tx_keyword: 'Suchbegriff',
  action_close: 'Schließen',
  more_export: 'Export',
  period_all: {
    en: 'Entire period', de: 'Gesamter Zeitraum', fr: 'Toute la période', es: 'Todo el periodo', it: 'Intero periodo', nl: 'Hele periode',
    pl: 'Cały okres', pt: 'Todo o período', tr: 'Tüm dönem', ru: 'Весь период', uk: 'Увесь період', zh: '全部时间',
  },
  tx_search: {
    en: 'Search (name, purpose, amount, category)', de: 'Suchen (Name, Zweck, Betrag, Kategorie)',
    fr: 'Rechercher (nom, motif, montant, catégorie)', es: 'Buscar (nombre, concepto, importe, categoría)',
    it: 'Cerca (nome, causale, importo, categoria)', nl: 'Zoeken (naam, omschrijving, bedrag, categorie)',
    pl: 'Szukaj (nazwa, tytuł, kwota, kategoria)', pt: 'Pesquisar (nome, descritivo, montante, categoria)',
    tr: 'Ara (ad, açıklama, tutar, kategori)', ru: 'Поиск (имя, назначение, сумма, категория)',
    uk: 'Пошук (ім’я, призначення, сума, категорія)', zh: '搜索（名称、用途、金额、分类）',
  },
  tx_search_clear: {
    en: 'Clear search', de: 'Suche löschen', fr: 'Effacer la recherche', es: 'Borrar búsqueda', it: 'Cancella ricerca', nl: 'Zoekopdracht wissen',
    pl: 'Wyczyść wyszukiwanie', pt: 'Limpar pesquisa', tr: 'Aramayı temizle', ru: 'Очистить поиск', uk: 'Очистити пошук', zh: '清除搜索',
  },
  tx_summary: {
    en: '{0} transactions · income {1} · expenses {2}', de: '{0} Umsätze · Eingänge {1} · Ausgänge {2}',
    fr: '{0} opérations · entrées {1} · sorties {2}', es: '{0} movimientos · ingresos {1} · gastos {2}',
    it: '{0} movimenti · entrate {1} · uscite {2}', nl: '{0} transacties · inkomsten {1} · uitgaven {2}',
    pl: 'Transakcje: {0} · wpływy {1} · wydatki {2}', pt: '{0} movimentos · entradas {1} · saídas {2}',
    tr: '{0} hareket · gelen {1} · giden {2}', ru: 'Операций: {0} · поступления {1} · расходы {2}',
    uk: 'Операцій: {0} · надходження {1} · витрати {2}', zh: '{0} 笔交易 · 收入 {1} · 支出 {2}',
  },
  tx_export: {
    en: 'Export', de: 'Exportieren', fr: 'Exporter', es: 'Exportar', it: 'Esporta', nl: 'Exporteren', pl: 'Eksportuj', pt: 'Exportar',
    tr: 'Dışa aktar', ru: 'Экспорт', uk: 'Експорт', zh: '导出',
  },
  tx_export_title: {
    en: 'Export transactions', de: 'Umsätze exportieren', fr: 'Exporter les opérations', es: 'Exportar movimientos', it: 'Esporta movimenti',
    nl: 'Transacties exporteren', pl: 'Eksportuj transakcje', pt: 'Exportar movimentos', tr: 'Hareketleri dışa aktar', ru: 'Экспорт операций',
    uk: 'Експорт операцій', zh: '导出交易',
  },
  tx_export_text: {
    en: 'Share the {0} transactions shown as a file: as CSV for Excel or as PDF for printing. The file is only stored briefly on this phone.',
    de: 'Die {0} angezeigten Umsätze als Datei teilen: als CSV für Excel oder als PDF zum Ausdrucken. Die Datei liegt nur kurz auf diesem Handy.',
    fr: 'Partager les {0} opérations affichées sous forme de fichier : en CSV pour Excel ou en PDF pour l’impression. Le fichier n’est conservé que brièvement sur ce téléphone.',
    es: 'Comparte los {0} movimientos mostrados como archivo: en CSV para Excel o en PDF para imprimir. El archivo solo se guarda brevemente en este móvil.',
    it: 'Condividi i {0} movimenti mostrati come file: CSV per Excel o PDF da stampare. Il file resta solo per poco su questo telefono.',
    nl: 'Deel de {0} getoonde transacties als bestand: als CSV voor Excel of als PDF om af te drukken. Het bestand staat maar kort op deze telefoon.',
    pl: 'Udostępnij wyświetlone transakcje ({0}) jako plik: CSV do Excela lub PDF do druku. Plik jest przechowywany na tym telefonie tylko przez chwilę.',
    pt: 'Partilhe os {0} movimentos apresentados como ficheiro: em CSV para o Excel ou em PDF para imprimir. O ficheiro só fica guardado brevemente neste telemóvel.',
    tr: 'Gösterilen {0} hareketi dosya olarak paylaşın: Excel için CSV veya yazdırmak için PDF. Dosya bu telefonda yalnızca kısa süre tutulur.',
    ru: 'Поделиться показанными операциями ({0}) в виде файла: CSV для Excel или PDF для печати. Файл хранится на этом телефоне лишь недолго.',
    uk: 'Поділитися показаними операціями ({0}) у вигляді файлу: CSV для Excel або PDF для друку. Файл зберігається на цьому телефоні лише недовго.',
    zh: '将显示的 {0} 笔交易以文件形式分享：CSV 用于 Excel，PDF 用于打印。文件只会在本手机上短暂保存。',
  },
  export_pdf: Object.fromEntries(LANGS.map((l) => [l, 'PDF'])),
  export_created: {
    en: 'created on {0}', de: 'erstellt am {0}', fr: 'créé le {0}', es: 'creado el {0}', it: 'creato il {0}', nl: 'gemaakt op {0}',
    pl: 'utworzono {0}', pt: 'criado em {0}', tr: 'oluşturulma: {0}', ru: 'создано {0}', uk: 'створено {0}', zh: '创建于 {0}',
  },
  export_pdf_note: {
    en: 'Created with Kontolupe from your bank data. No guarantee of accuracy.',
    de: 'Erstellt mit Kontolupe aus den Daten deiner Bank. Ohne Gewähr.',
    fr: 'Créé avec Kontolupe à partir des données de votre banque. Sans garantie.',
    es: 'Creado con Kontolupe a partir de los datos de tu banco. Sin garantía.',
    it: 'Creato con Kontolupe dai dati della tua banca. Senza garanzia.',
    nl: 'Gemaakt met Kontolupe op basis van de gegevens van je bank. Zonder garantie.',
    pl: 'Utworzono w Kontolupe na podstawie danych z Twojego banku. Bez gwarancji.',
    pt: 'Criado com o Kontolupe a partir dos dados do seu banco. Sem garantia.',
    tr: 'Kontolupe ile bankanızın verilerinden oluşturuldu. Garanti verilmez.',
    ru: 'Создано в Kontolupe на основе данных вашего банка. Без гарантии.',
    uk: 'Створено в Kontolupe на основі даних вашого банку. Без гарантії.',
    zh: '由 Kontolupe 根据你的银行数据生成。不保证准确。',
  },
  tx_unassigned: {
    en: 'not assigned yet', de: 'noch nicht zugeordnet', fr: 'pas encore classée', es: 'aún sin asignar', it: 'non ancora assegnata', nl: 'nog niet ingedeeld',
    pl: 'jeszcze nieprzypisana', pt: 'ainda não atribuída', tr: 'henüz atanmadı', ru: 'ещё не назначена', uk: 'ще не призначено', zh: '尚未归类',
  },
  tx_show_similar: {
    en: 'Show similar transactions', de: 'Ähnliche Umsätze anzeigen', fr: 'Afficher les opérations similaires', es: 'Mostrar movimientos similares',
    it: 'Mostra movimenti simili', nl: 'Vergelijkbare transacties tonen', pl: 'Pokaż podobne transakcje', pt: 'Mostrar movimentos semelhantes',
    tr: 'Benzer hareketleri göster', ru: 'Показать похожие операции', uk: 'Показати схожі операції', zh: '显示类似交易',
  },
  tx_change_category: {
    en: 'Change category', de: 'Kategorie ändern', fr: 'Changer de catégorie', es: 'Cambiar categoría', it: 'Cambia categoria', nl: 'Categorie wijzigen',
    pl: 'Zmień kategorię', pt: 'Alterar categoria', tr: 'Kategoriyi değiştir', ru: 'Изменить категорию', uk: 'Змінити категорію', zh: '更改分类',
  },
  tx_assign_text: {
    en: 'Kontolupe assigns transactions using keywords. This creates an own rule: all current and future transactions containing the keyword end up in the chosen category. You can edit it under Planning → Categories → Own rules.',
    de: 'Kontolupe ordnet Umsätze über Suchbegriffe zu. Dafür entsteht eine eigene Regel: Alle jetzigen und künftigen Umsätze mit dem Suchbegriff landen in der gewählten Kategorie. Du findest sie unter Planung → Kategorien → Eigene Regeln.',
    fr: 'Kontolupe classe les opérations à l’aide de mots-clés. Une règle personnelle est créée : toutes les opérations actuelles et futures contenant le mot-clé iront dans la catégorie choisie. Vous la retrouvez sous Planification → Catégories → Règles personnelles.',
    es: 'Kontolupe asigna los movimientos mediante palabras clave. Se crea una regla propia: todos los movimientos actuales y futuros con la palabra clave irán a la categoría elegida. La encontrarás en Planificación → Categorías → Reglas propias.',
    it: 'Kontolupe assegna i movimenti tramite parole chiave. Viene creata una regola personale: tutti i movimenti attuali e futuri con la parola chiave finiranno nella categoria scelta. La trovi in Pianificazione → Categorie → Regole personali.',
    nl: 'Kontolupe deelt transacties in op basis van zoekwoorden. Daarvoor ontstaat een eigen regel: alle huidige en toekomstige transacties met het zoekwoord komen in de gekozen categorie. Je vindt hem onder Planning → Categorieën → Eigen regels.',
    pl: 'Kontolupe przypisuje transakcje na podstawie słów kluczowych. Powstaje własna reguła: wszystkie obecne i przyszłe transakcje zawierające to słowo trafią do wybranej kategorii. Znajdziesz ją w Planowanie → Kategorie → Własne reguły.',
    pt: 'O Kontolupe atribui os movimentos através de palavras-chave. É criada uma regra própria: todos os movimentos atuais e futuros com a palavra-chave passam para a categoria escolhida. Encontra-a em Planeamento → Categorias → Regras próprias.',
    tr: 'Kontolupe hareketleri anahtar kelimelerle atar. Bunun için kendi kuralınız oluşturulur: anahtar kelimeyi içeren mevcut ve gelecekteki tüm hareketler seçilen kategoriye girer. Kuralı Planlama → Kategoriler → Kendi kurallarım altında bulabilirsiniz.',
    ru: 'Kontolupe распределяет операции по ключевым словам. Для этого создаётся своё правило: все текущие и будущие операции с этим словом попадут в выбранную категорию. Его можно найти в разделе Планирование → Категории → Свои правила.',
    uk: 'Kontolupe розподіляє операції за ключовими словами. Для цього створюється власне правило: усі поточні й майбутні операції з цим словом потраплять до вибраної категорії. Його можна знайти в розділі Планування → Категорії → Власні правила.',
    zh: 'Kontolupe 通过关键词为交易归类。为此会创建一条自定义规则：所有包含该关键词的当前和未来交易都会归入所选分类。你可以在“规划 → 分类 → 自定义规则”中找到它。',
  },
  tx_assign_matches: {
    en: 'The keyword matches {0} of the loaded transactions.', de: 'Der Suchbegriff passt auf {0} der geladenen Umsätze.',
    fr: 'Le mot-clé correspond à {0} des opérations chargées.', es: 'La palabra clave coincide con {0} de los movimientos cargados.',
    it: 'La parola chiave corrisponde a {0} dei movimenti caricati.', nl: 'Het zoekwoord past op {0} van de geladen transacties.',
    pl: 'Słowo kluczowe pasuje do tylu wczytanych transakcji: {0}.', pt: 'A palavra-chave corresponde a {0} dos movimentos carregados.',
    tr: 'Anahtar kelime yüklenen hareketlerden {0} tanesiyle eşleşiyor.', ru: 'Ключевое слово подходит к загруженным операциям: {0}.',
    uk: 'Ключове слово підходить до завантажених операцій: {0}.', zh: '该关键词匹配已加载交易中的 {0} 笔。',
  },
  tx_assign_no_self: {
    en: 'Note: the keyword does not match this transaction.', de: 'Achtung: Der Suchbegriff passt nicht auf diesen Umsatz.',
    fr: 'Attention : le mot-clé ne correspond pas à cette opération.', es: 'Atención: la palabra clave no coincide con este movimiento.',
    it: 'Attenzione: la parola chiave non corrisponde a questo movimento.', nl: 'Let op: het zoekwoord past niet op deze transactie.',
    pl: 'Uwaga: słowo kluczowe nie pasuje do tej transakcji.', pt: 'Atenção: a palavra-chave não corresponde a este movimento.',
    tr: 'Dikkat: anahtar kelime bu hareketle eşleşmiyor.', ru: 'Внимание: ключевое слово не подходит к этой операции.',
    uk: 'Увага: ключове слово не підходить до цієї операції.', zh: '注意：该关键词与此交易不匹配。',
  },
  more_export_text: {
    en: 'Share all loaded transactions or your portfolio holdings as a file, e.g. for Excel or for printing. You can export filtered transactions directly under “Transactions”.',
    de: 'Alle geladenen Umsätze oder den Depotbestand als Datei teilen, z. B. für Excel oder zum Ausdrucken. Gefilterte Umsätze exportierst du direkt unter „Umsätze“.',
    fr: 'Partager toutes les opérations chargées ou les positions du portefeuille sous forme de fichier, p. ex. pour Excel ou pour l’impression. Les opérations filtrées s’exportent directement depuis « Opérations ».',
    es: 'Comparte todos los movimientos cargados o la cartera de valores como archivo, p. ej. para Excel o para imprimir. Los movimientos filtrados se exportan directamente en «Movimientos».',
    it: 'Condividi tutti i movimenti caricati o le posizioni del deposito come file, ad es. per Excel o da stampare. I movimenti filtrati si esportano direttamente da «Movimenti».',
    nl: 'Deel alle geladen transacties of je effectenportefeuille als bestand, bijv. voor Excel of om af te drukken. Gefilterde transacties exporteer je direct onder ‘Transacties’.',
    pl: 'Udostępnij wszystkie wczytane transakcje lub skład portfela jako plik, np. do Excela lub do druku. Przefiltrowane transakcje wyeksportujesz bezpośrednio w „Transakcje”.',
    pt: 'Partilhe todos os movimentos carregados ou a carteira de títulos como ficheiro, p. ex. para o Excel ou para imprimir. Os movimentos filtrados exportam-se diretamente em «Movimentos».',
    tr: 'Yüklenen tüm hareketleri veya portföyünüzü dosya olarak paylaşın, ör. Excel için ya da yazdırmak için. Filtrelenmiş hareketleri doğrudan “Hareketler” altında dışa aktarabilirsiniz.',
    ru: 'Поделиться всеми загруженными операциями или составом портфеля в виде файла, например для Excel или печати. Отфильтрованные операции можно экспортировать прямо в разделе «Операции».',
    uk: 'Поділитися всіма завантаженими операціями або складом портфеля у вигляді файлу, наприклад для Excel чи друку. Відфільтровані операції можна експортувати безпосередньо в розділі «Операції».',
    zh: '将所有已加载的交易或证券持仓以文件形式分享，例如用于 Excel 或打印。筛选后的交易可直接在“交易”中导出。',
  },
  export_tx_csv: {
    en: 'Transactions (CSV)', de: 'Umsätze (CSV)', fr: 'Opérations (CSV)', es: 'Movimientos (CSV)', it: 'Movimenti (CSV)', nl: 'Transacties (CSV)',
    pl: 'Transakcje (CSV)', pt: 'Movimentos (CSV)', tr: 'Hareketler (CSV)', ru: 'Операции (CSV)', uk: 'Операції (CSV)', zh: '交易 (CSV)',
  },
  export_tx_pdf: {
    en: 'Transactions (PDF)', de: 'Umsätze (PDF)', fr: 'Opérations (PDF)', es: 'Movimientos (PDF)', it: 'Movimenti (PDF)', nl: 'Transacties (PDF)',
    pl: 'Transakcje (PDF)', pt: 'Movimentos (PDF)', tr: 'Hareketler (PDF)', ru: 'Операции (PDF)', uk: 'Операції (PDF)', zh: '交易 (PDF)',
  },
  // ---------------------------------------------------------------- Etappe 4: Übersicht
  overview_hints: {
    en: 'Notices', de: 'Hinweise', fr: 'Alertes', es: 'Avisos', it: 'Avvisi', nl: 'Meldingen', pl: 'Powiadomienia', pt: 'Avisos',
    tr: 'Uyarılar', ru: 'Уведомления', uk: 'Сповіщення', zh: '提示',
  },
  overview_hints_all: {
    en: 'All notices ({0})', de: 'Alle Hinweise ({0})', fr: 'Toutes les alertes ({0})', es: 'Todos los avisos ({0})', it: 'Tutti gli avvisi ({0})',
    nl: 'Alle meldingen ({0})', pl: 'Wszystkie powiadomienia ({0})', pt: 'Todos os avisos ({0})', tr: 'Tüm uyarılar ({0})',
    ru: 'Все уведомления ({0})', uk: 'Усі сповіщення ({0})', zh: '全部提示（{0}）',
  },
  export_positions_csv: {
    en: 'Portfolio holdings (CSV)', de: 'Depotbestand (CSV)', fr: 'Positions du portefeuille (CSV)', es: 'Cartera de valores (CSV)',
    it: 'Posizioni del deposito (CSV)', nl: 'Effectenportefeuille (CSV)', pl: 'Skład portfela (CSV)', pt: 'Carteira de títulos (CSV)',
    tr: 'Portföy (CSV)', ru: 'Состав портфеля (CSV)', uk: 'Склад портфеля (CSV)', zh: '证券持仓 (CSV)',
  },
};

// Übersetzungen für Kerntexte, die es in der Web-App nicht als eigenen Text gibt
const CORE_EXTRA = {
  'Zertifikat/ETC': {
    en: 'Certificate/ETC', de: 'Zertifikat/ETC', fr: 'Certificat/ETC', es: 'Certificado/ETC', it: 'Certificato/ETC', nl: 'Certificaat/ETC',
    pl: 'Certyfikat/ETC', pt: 'Certificado/ETC', tr: 'Sertifika/ETC', ru: 'Сертификат/ETC', uk: 'Сертифікат/ETC', zh: '凭证/ETC',
  },
  ETF: Object.fromEntries(LANGS.map((l) => [l, 'ETF'])),
  'Nebenkosten-/Hausgeldabrechnung': {
    en: 'Service charge statement (Nebenkosten/Hausgeld)', de: 'Nebenkosten-/Hausgeldabrechnung', fr: 'Décompte des charges (Nebenkosten/Hausgeld)',
    es: 'Liquidación de gastos comunes (Nebenkosten/Hausgeld)', it: 'Rendiconto spese accessorie (Nebenkosten/Hausgeld)',
    nl: 'Afrekening servicekosten (Nebenkosten/Hausgeld)', pl: 'Rozliczenie kosztów dodatkowych (Nebenkosten/Hausgeld)',
    pt: 'Acerto de despesas de condomínio (Nebenkosten/Hausgeld)', tr: 'Yan gider / aidat hesabı (Nebenkosten/Hausgeld)',
    ru: 'Расчёт коммунальных платежей (Nebenkosten/Hausgeld)', uk: 'Розрахунок комунальних платежів (Nebenkosten/Hausgeld)',
    zh: '附加费用/物业费结算 (Nebenkosten/Hausgeld)',
  },
};

// ---------------------------------------------------------------- Ausgabe
const missing = [];
function tr(de, lang, extra) {
  if (extra) return extra[lang] ?? missing.push(`${lang}: ${de}`);
  if (lang === 'de') return de;
  const v = loc[lang][keyId(de)];
  if (v == null) { missing.push(`${lang}: ${de}`); return de; }
  return v;
}
const xmlEsc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/\\/g, '\\\\')
  .replace(/'/g, "\\'").replace(/"/g, '\\"').replace(/\n/g, '\\n').replace(/^([@?])/, '\\$1');
function entry(name, text) {
  // Wortdoppelungen sind in manchen Sprachen gewollt (z. B. türkisch „tek tek“ = einzeln)
  const ignore = /(^|\s)(\p{L}+) \2(\s|$)/u.test(text) ? ' tools:ignore="Typos"' : '';
  const hasArgs = /\{\d\}/.test(text);
  if (hasArgs) {
    const fmt = text.replace(/%/g, '%%').replace(/\{(\d)\}/g, (_, n) => `%${Number(n) + 1}$s`);
    return `    <string name="${name}"${ignore}>${xmlEsc(fmt)}</string>`;
  }
  return `    <string name="${name}"${text.includes('%') ? ' formatted="false"' : ''}${ignore}>${xmlEsc(text)}</string>`;
}
const coreList = [...CORE].sort((a, b) => keyId(a).localeCompare(keyId(b)));
const coreName = (de) => 'w_' + keyId(de);
if (new Set(coreList.map(coreName)).size !== coreList.length) throw new Error('keyId-Kollision');

for (const lang of LANGS) {
  const lines = ['<?xml version="1.0" encoding="utf-8"?>', '<!-- Erzeugt mit tools/web-strings.mjs aus den Sprachdateien der Finance Console – nicht von Hand ändern. -->', '<resources xmlns:tools="http://schemas.android.com/tools">'];
  for (const [name, v] of Object.entries(NAMED)) {
    const extra = typeof v === 'string' ? null : v;
    lines.push(entry(name, String(tr(typeof v === 'string' ? v : v.de, lang, extra))));
  }
  lines.push('    <!-- Texte des Kerns (Steuerbereiche, Beleg-Checkliste, Regionen, Wertpapierarten) -->');
  for (const de of coreList) lines.push(entry(coreName(de), String(tr(de, lang, CORE_EXTRA[de]))));
  lines.push('</resources>', '');
  const dir = join(root, 'app', 'src', 'main', 'res', FOLDER[lang] ?? 'values-' + lang);
  mkdirSync(dir, { recursive: true });
  writeFileSync(join(dir, 'strings_web.xml'), lines.join('\n'));
}

const kq = (s) => JSON.stringify(s).replace(/\$/g, '\\$');
const kt = [
  'package io.github.t0m5d1n3r.kontolupe.ui',
  '',
  'import io.github.t0m5d1n3r.kontolupe.R',
  '',
  '// Erzeugt mit tools/web-strings.mjs – nicht von Hand ändern.',
  '',
  '/** Deutsche Texte des Kerns (wie in der Finance Console) → übersetzter Text in strings_web.xml. */',
  'internal val WEB_TEXTS: Map<String, Int> = hashMapOf(',
  ...coreList.map((de) => `    ${kq(de)} to R.string.${coreName(de)},`),
  ')',
  '',
];
writeFileSync(join(root, 'app', 'src', 'main', 'kotlin', 'io', 'github', 't0m5d1n3r', 'kontolupe', 'ui', 'WebTexts.kt'), kt.join('\n'));

if (missing.length) { console.error('Fehlende Übersetzungen:\n' + missing.join('\n')); process.exit(1); }
console.log(`${Object.keys(NAMED).length} benannte Texte, ${coreList.length} Kerntexte, ${LANGS.length} Sprachen`);
