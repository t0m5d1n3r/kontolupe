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
    en: 'Created with Kontolupe from your bank’s data. No guarantee of accuracy.',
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
  // ---------------------------------------------------------------- Etappe 4: Darstellung, Hilfe, Über
  more_appearance: 'Design',
  theme_system: {
    en: 'Same as system', de: 'Wie das System', fr: 'Comme le système', es: 'Como el sistema', it: 'Come il sistema', nl: 'Zoals het systeem',
    pl: 'Jak w systemie', pt: 'Como o sistema', tr: 'Sistemle aynı', ru: 'Как в системе', uk: 'Як у системі', zh: '跟随系统',
  },
  theme_light: {
    en: 'Light', de: 'Hell', fr: 'Clair', es: 'Claro', it: 'Chiaro', nl: 'Licht', pl: 'Jasny', pt: 'Claro', tr: 'Açık', ru: 'Светлая', uk: 'Світла', zh: '浅色',
  },
  theme_dark: {
    en: 'Dark', de: 'Dunkel', fr: 'Sombre', es: 'Oscuro', it: 'Scuro', nl: 'Donker', pl: 'Ciemny', pt: 'Escuro', tr: 'Koyu', ru: 'Тёмная', uk: 'Темна', zh: '深色',
  },
  dynamic_colors: {
    en: 'Use system colours', de: 'Systemfarben verwenden', fr: 'Utiliser les couleurs du système', es: 'Usar los colores del sistema',
    it: 'Usa i colori di sistema', nl: 'Systeemkleuren gebruiken', pl: 'Używaj kolorów systemu', pt: 'Usar as cores do sistema',
    tr: 'Sistem renklerini kullan', ru: 'Системные цвета', uk: 'Системні кольори', zh: '使用系统颜色',
  },
  dynamic_colors_text: {
    en: 'Colours matching your phone’s wallpaper (Material You). Off: Kontolupe blue.',
    de: 'Farben passend zum Hintergrundbild des Handys (Material You). Aus: Kontolupe-Blau.',
    fr: 'Couleurs assorties au fond d’écran du téléphone (Material You). Désactivé : bleu Kontolupe.',
    es: 'Colores a juego con el fondo de pantalla del móvil (Material You). Desactivado: azul Kontolupe.',
    it: 'Colori abbinati allo sfondo del telefono (Material You). Disattivato: blu Kontolupe.',
    nl: 'Kleuren passend bij de achtergrond van je telefoon (Material You). Uit: Kontolupe-blauw.',
    pl: 'Kolory dopasowane do tapety telefonu (Material You). Wyłączone: niebieski Kontolupe.',
    pt: 'Cores a condizer com o fundo do telemóvel (Material You). Desligado: azul Kontolupe.',
    tr: 'Telefonun duvar kâğıdına uygun renkler (Material You). Kapalı: Kontolupe mavisi.',
    ru: 'Цвета под обои телефона (Material You). Выключено: синий цвет Kontolupe.',
    uk: 'Кольори під шпалери телефона (Material You). Вимкнено: синій колір Kontolupe.',
    zh: '颜色与手机壁纸相配（Material You）。关闭时使用 Kontolupe 蓝色。',
  },
  more_help: {
    en: 'Help & FAQ', de: 'Hilfe & häufige Fragen', fr: 'Aide et FAQ', es: 'Ayuda y preguntas frecuentes', it: 'Aiuto e domande frequenti',
    nl: 'Hulp en veelgestelde vragen', pl: 'Pomoc i najczęstsze pytania', pt: 'Ajuda e perguntas frequentes', tr: 'Yardım ve SSS',
    ru: 'Помощь и частые вопросы', uk: 'Довідка та часті запитання', zh: '帮助与常见问题',
  },
  more_help_text: {
    en: 'Answers to common questions, also readable offline.', de: 'Antworten auf häufige Fragen, auch ohne Internet lesbar.',
    fr: 'Réponses aux questions fréquentes, lisibles même hors ligne.', es: 'Respuestas a preguntas frecuentes, también sin conexión.',
    it: 'Risposte alle domande più comuni, leggibili anche offline.', nl: 'Antwoorden op veelgestelde vragen, ook zonder internet te lezen.',
    pl: 'Odpowiedzi na częste pytania, dostępne także offline.', pt: 'Respostas a perguntas frequentes, também sem internet.',
    tr: 'Sık sorulan soruların yanıtları, internetsiz de okunabilir.', ru: 'Ответы на частые вопросы, доступны и без интернета.',
    uk: 'Відповіді на часті запитання, доступні й без інтернету.', zh: '常见问题解答，无需联网即可阅读。',
  },
  about_more: {
    en: 'Privacy, disclaimer & licences', de: 'Datenschutz, Haftung & Lizenzen', fr: 'Confidentialité, mentions et licences',
    es: 'Privacidad, exención de responsabilidad y licencias', it: 'Privacy, esclusione di responsabilità e licenze',
    nl: 'Privacy, disclaimer en licenties', pl: 'Prywatność, zastrzeżenia i licencje', pt: 'Privacidade, isenção de responsabilidade e licenças',
    tr: 'Gizlilik, sorumluluk reddi ve lisanslar', ru: 'Конфиденциальность, отказ от ответственности и лицензии',
    uk: 'Конфіденційність, відмова від відповідальності та ліцензії', zh: '隐私、免责声明与许可证',
  },
  about_disclaimer_title: {
    en: 'Disclaimer', de: 'Haftungsausschluss', fr: 'Avertissement', es: 'Exención de responsabilidad', it: 'Esclusione di responsabilità',
    nl: 'Disclaimer', pl: 'Zastrzeżenie', pt: 'Isenção de responsabilidade', tr: 'Sorumluluk reddi', ru: 'Отказ от ответственности',
    uk: 'Відмова від відповідальності', zh: '免责声明',
  },
  about_disclaimer: {
    en: 'Kontolupe is an unofficial, private open-source project. It has no connection to comdirect bank AG or Commerzbank AG and is neither supported nor reviewed by them. All information without guarantee; the data in your online banking is authoritative. No tax or investment advice.',
    de: 'Kontolupe ist ein inoffizielles, privates Open-Source-Projekt. Es steht in keiner Verbindung zur comdirect bank AG oder zur Commerzbank AG und wird von ihnen weder unterstützt noch geprüft. Alle Angaben ohne Gewähr; maßgeblich sind die Daten in deinem Online-Banking. Keine Steuer- oder Anlageberatung.',
    fr: 'Kontolupe est un projet open source privé et non officiel. Il n’a aucun lien avec comdirect bank AG ni Commerzbank AG, qui ne le soutiennent ni ne le vérifient. Toutes les informations sont fournies sans garantie ; seules les données de votre banque en ligne font foi. Aucun conseil fiscal ni en investissement.',
    es: 'Kontolupe es un proyecto privado de código abierto y no oficial. No tiene relación con comdirect bank AG ni con Commerzbank AG, que no lo respaldan ni lo revisan. Toda la información sin garantía; los datos válidos son los de tu banca online. No es asesoramiento fiscal ni de inversión.',
    it: 'Kontolupe è un progetto open source privato e non ufficiale. Non ha alcun legame con comdirect bank AG o Commerzbank AG, che non lo supportano né lo verificano. Tutte le informazioni sono senza garanzia; fanno fede i dati del tuo online banking. Nessuna consulenza fiscale o d’investimento.',
    nl: 'Kontolupe is een onofficieel, privé opensourceproject. Het heeft geen band met comdirect bank AG of Commerzbank AG en wordt door hen niet ondersteund of gecontroleerd. Alle gegevens zonder garantie; bepalend zijn de gegevens in je online bankieren. Geen belasting- of beleggingsadvies.',
    pl: 'Kontolupe to nieoficjalny, prywatny projekt open source. Nie jest powiązany z comdirect bank AG ani Commerzbank AG, które go nie wspierają ani nie sprawdzają. Wszystkie informacje bez gwarancji; wiążące są dane w Twojej bankowości internetowej. To nie jest doradztwo podatkowe ani inwestycyjne.',
    pt: 'O Kontolupe é um projeto privado de código aberto e não oficial. Não tem qualquer ligação ao comdirect bank AG nem ao Commerzbank AG, que não o apoiam nem o verificam. Todas as informações sem garantia; os dados válidos são os do seu online banking. Não constitui aconselhamento fiscal nem de investimento.',
    tr: 'Kontolupe resmî olmayan, özel bir açık kaynak projesidir. comdirect bank AG veya Commerzbank AG ile hiçbir bağlantısı yoktur; bu kuruluşlar tarafından desteklenmez veya denetlenmez. Tüm bilgiler garanti verilmeden sunulur; geçerli olan internet bankacılığınızdaki verilerdir. Vergi veya yatırım danışmanlığı değildir.',
    ru: 'Kontolupe — неофициальный частный проект с открытым исходным кодом. Он не связан с comdirect bank AG или Commerzbank AG, не поддерживается и не проверяется ими. Все сведения без гарантии; определяющими являются данные в вашем онлайн-банкинге. Не является налоговой или инвестиционной консультацией.',
    uk: 'Kontolupe — неофіційний приватний проєкт із відкритим кодом. Він не пов’язаний із comdirect bank AG або Commerzbank AG, не підтримується й не перевіряється ними. Усі відомості без гарантії; визначальними є дані у вашому онлайн-банкінгу. Не є податковою чи інвестиційною консультацією.',
    zh: 'Kontolupe 是一个非官方的私人开源项目，与 comdirect bank AG 和 Commerzbank AG 没有任何关联，也未经其支持或审核。所有信息不作保证，以你的网上银行数据为准。不构成税务或投资建议。',
  },
  about_privacy_title: {
    en: 'Privacy', de: 'Datenschutz', fr: 'Confidentialité', es: 'Privacidad', it: 'Privacy', nl: 'Privacy', pl: 'Prywatność', pt: 'Privacidade',
    tr: 'Gizlilik', ru: 'Конфиденциальность', uk: 'Конфіденційність', zh: '隐私',
  },
  about_privacy: {
    en: 'Your data stays on this phone and is stored encrypted. Kontolupe only connects to the comdirect interface: there are no Kontolupe servers, no ads and no analytics or tracking services.',
    de: 'Deine Daten bleiben auf diesem Handy und werden verschlüsselt gespeichert. Kontolupe verbindet sich nur mit der Schnittstelle der comdirect: Es gibt keine Kontolupe-Server, keine Werbung und keine Analyse- oder Tracking-Dienste.',
    fr: 'Vos données restent sur ce téléphone et sont stockées de manière chiffrée. Kontolupe se connecte uniquement à l’interface de comdirect : pas de serveur Kontolupe, pas de publicité, aucun service d’analyse ou de suivi.',
    es: 'Tus datos permanecen en este móvil y se guardan cifrados. Kontolupe solo se conecta a la interfaz de comdirect: no hay servidores de Kontolupe, ni publicidad, ni servicios de análisis o seguimiento.',
    it: 'I tuoi dati restano su questo telefono e sono salvati in forma cifrata. Kontolupe si collega solo all’interfaccia di comdirect: nessun server Kontolupe, nessuna pubblicità, nessun servizio di analisi o tracciamento.',
    nl: 'Je gegevens blijven op deze telefoon en worden versleuteld opgeslagen. Kontolupe maakt alleen verbinding met de interface van comdirect: geen Kontolupe-servers, geen reclame en geen analyse- of trackingdiensten.',
    pl: 'Twoje dane pozostają na tym telefonie i są przechowywane w postaci zaszyfrowanej. Kontolupe łączy się wyłącznie z interfejsem comdirect: nie ma serwerów Kontolupe, reklam ani usług analitycznych czy śledzących.',
    pt: 'Os seus dados ficam neste telemóvel e são guardados de forma encriptada. O Kontolupe liga-se apenas à interface da comdirect: não há servidores Kontolupe, publicidade nem serviços de análise ou rastreio.',
    tr: 'Verileriniz bu telefonda kalır ve şifreli olarak saklanır. Kontolupe yalnızca comdirect arayüzüne bağlanır: Kontolupe sunucusu, reklam, analiz veya izleme hizmeti yoktur.',
    ru: 'Ваши данные остаются на этом телефоне и хранятся в зашифрованном виде. Kontolupe подключается только к интерфейсу comdirect: нет серверов Kontolupe, рекламы, аналитики и отслеживания.',
    uk: 'Ваші дані залишаються на цьому телефоні й зберігаються в зашифрованому вигляді. Kontolupe підключається лише до інтерфейсу comdirect: немає серверів Kontolupe, реклами, аналітики й відстеження.',
    zh: '你的数据保存在本手机上，并以加密方式存储。Kontolupe 只连接 comdirect 的接口：没有 Kontolupe 服务器，没有广告，也没有分析或跟踪服务。',
  },
  about_licenses_title: {
    en: 'Licences', de: 'Lizenzen', fr: 'Licences', es: 'Licencias', it: 'Licenze', nl: 'Licenties', pl: 'Licencje', pt: 'Licenças',
    tr: 'Lisanslar', ru: 'Лицензии', uk: 'Ліцензії', zh: '许可证',
  },
  about_licenses_text: {
    en: 'Kontolupe is free software under the MIT licence. Source code: {0}. It uses the following libraries:',
    de: 'Kontolupe ist freie Software unter der MIT-Lizenz. Quellcode: {0}. Verwendete Bibliotheken:',
    fr: 'Kontolupe est un logiciel libre sous licence MIT. Code source : {0}. Bibliothèques utilisées :',
    es: 'Kontolupe es software libre con licencia MIT. Código fuente: {0}. Bibliotecas utilizadas:',
    it: 'Kontolupe è software libero con licenza MIT. Codice sorgente: {0}. Librerie utilizzate:',
    nl: 'Kontolupe is vrije software onder de MIT-licentie. Broncode: {0}. Gebruikte bibliotheken:',
    pl: 'Kontolupe to wolne oprogramowanie na licencji MIT. Kod źródłowy: {0}. Używane biblioteki:',
    pt: 'O Kontolupe é software livre sob a licença MIT. Código-fonte: {0}. Bibliotecas utilizadas:',
    tr: 'Kontolupe, MIT lisansıyla sunulan özgür bir yazılımdır. Kaynak kodu: {0}. Kullanılan kütüphaneler:',
    ru: 'Kontolupe — свободное ПО под лицензией MIT. Исходный код: {0}. Используемые библиотеки:',
    uk: 'Kontolupe — вільне ПЗ за ліцензією MIT. Вихідний код: {0}. Використані бібліотеки:',
    zh: 'Kontolupe 是采用 MIT 许可证的自由软件。源代码：{0}。使用的库：',
  },
  about_show_license: {
    en: 'Show licence text', de: 'Lizenztext anzeigen', fr: 'Afficher le texte de la licence', es: 'Mostrar el texto de la licencia',
    it: 'Mostra il testo della licenza', nl: 'Licentietekst tonen', pl: 'Pokaż tekst licencji', pt: 'Mostrar o texto da licença',
    tr: 'Lisans metnini göster', ru: 'Показать текст лицензии', uk: 'Показати текст ліцензії', zh: '显示许可证文本',
  },
  state_expanded: {
    en: 'expanded', de: 'aufgeklappt', fr: 'développé', es: 'desplegado', it: 'espanso', nl: 'uitgeklapt', pl: 'rozwinięte', pt: 'expandido',
    tr: 'genişletildi', ru: 'развёрнуто', uk: 'розгорнуто', zh: '已展开',
  },
  state_collapsed: {
    en: 'collapsed', de: 'zugeklappt', fr: 'réduit', es: 'plegado', it: 'compresso', nl: 'ingeklapt', pl: 'zwinięte', pt: 'recolhido',
    tr: 'daraltıldı', ru: 'свёрнуто', uk: 'згорнуто', zh: '已收起',
  },
  faq_q1: {
    en: 'What can Kontolupe do, and what not?', de: 'Was kann Kontolupe – und was nicht?', fr: 'Que peut faire Kontolupe, et que ne fait-il pas ?',
    es: '¿Qué puede hacer Kontolupe y qué no?', it: 'Cosa fa Kontolupe e cosa no?', nl: 'Wat kan Kontolupe wel en niet?',
    pl: 'Co potrafi Kontolupe, a czego nie?', pt: 'O que o Kontolupe faz e o que não faz?', tr: 'Kontolupe neler yapabilir, neler yapamaz?',
    ru: 'Что умеет Kontolupe, а что нет?', uk: 'Що вміє Kontolupe, а що ні?', zh: 'Kontolupe 能做什么，不能做什么？',
  },
  faq_a1: {
    en: 'Kontolupe clearly shows your comdirect accounts, transactions, portfolio and PostBox and helps with budgets, subscriptions and tax documents. The app is read-only: it cannot make transfers or buy or sell securities.',
    de: 'Kontolupe zeigt deine comdirect-Konten, Umsätze, das Depot und die Postbox übersichtlich an und hilft bei Budgets, Abos und Steuer-Unterlagen. Die App liest nur und kann keine Überweisungen ausführen und keine Wertpapiere kaufen oder verkaufen.',
    fr: 'Kontolupe affiche clairement vos comptes comdirect, vos opérations, votre portefeuille et votre PostBox, et vous aide pour les budgets, les abonnements et les documents fiscaux. L’application est en lecture seule : elle ne peut ni effectuer de virements ni acheter ou vendre des titres.',
    es: 'Kontolupe muestra de forma clara tus cuentas comdirect, movimientos, cartera y buzón PostBox, y te ayuda con presupuestos, suscripciones y documentos fiscales. La app solo lee datos: no puede hacer transferencias ni comprar o vender valores.',
    it: 'Kontolupe mostra in modo chiaro i tuoi conti comdirect, i movimenti, il deposito titoli e la PostBox, e ti aiuta con budget, abbonamenti e documenti fiscali. L’app legge soltanto: non può fare bonifici né comprare o vendere titoli.',
    nl: 'Kontolupe toont je comdirect-rekeningen, transacties, effectenportefeuille en PostBox overzichtelijk en helpt bij budgetten, abonnementen en belastingdocumenten. De app leest alleen: hij kan geen overboekingen doen en geen effecten kopen of verkopen.',
    pl: 'Kontolupe przejrzyście pokazuje Twoje konta comdirect, transakcje, portfel i skrzynkę PostBox oraz pomaga w budżetach, subskrypcjach i dokumentach podatkowych. Aplikacja tylko odczytuje dane: nie wykona przelewu ani nie kupi lub sprzeda papierów wartościowych.',
    pt: 'O Kontolupe mostra de forma clara as suas contas comdirect, movimentos, carteira e PostBox, e ajuda com orçamentos, subscrições e documentos fiscais. A app apenas lê dados: não faz transferências nem compra ou vende títulos.',
    tr: 'Kontolupe comdirect hesaplarınızı, hareketlerinizi, portföyünüzü ve PostBox’ınızı anlaşılır biçimde gösterir; bütçe, abonelik ve vergi belgelerinde yardımcı olur. Uygulama yalnızca okur: havale yapamaz, menkul kıymet alıp satamaz.',
    ru: 'Kontolupe наглядно показывает ваши счета comdirect, операции, портфель и PostBox и помогает с бюджетами, подписками и налоговыми документами. Приложение только читает данные: оно не может делать переводы и покупать или продавать ценные бумаги.',
    uk: 'Kontolupe наочно показує ваші рахунки comdirect, операції, портфель і PostBox та допомагає з бюджетами, підписками й податковими документами. Застосунок лише читає дані: він не може робити перекази та купувати чи продавати цінні папери.',
    zh: 'Kontolupe 清晰地显示你的 comdirect 账户、交易、证券账户和 PostBox，并帮助管理预算、订阅和税务资料。应用只读取数据：不能转账，也不能买卖证券。',
  },
  faq_q2: {
    en: 'What do I need for the setup?', de: 'Was brauche ich für die Einrichtung?', fr: 'De quoi ai-je besoin pour la configuration ?',
    es: '¿Qué necesito para la configuración?', it: 'Cosa mi serve per la configurazione?', nl: 'Wat heb ik nodig om het in te stellen?',
    pl: 'Czego potrzebuję do konfiguracji?', pt: 'De que preciso para a configuração?', tr: 'Kurulum için neye ihtiyacım var?',
    ru: 'Что нужно для настройки?', uk: 'Що потрібно для налаштування?', zh: '设置需要什么？',
  },
  faq_a2: {
    en: 'Your access number and PIN, the comdirect photoTAN app and, once, a client ID and client secret. You find these in online banking under “Verwaltung” → “Entwicklerzugang”. The setup assistant guides you step by step.',
    de: 'Deine Zugangsnummer und PIN, die photoTAN-App der comdirect und einmalig Client-ID und Client-Secret. Diese findest du im Online-Banking unter „Verwaltung“ → „Entwicklerzugang“. Der Einrichtungsassistent führt dich Schritt für Schritt.',
    fr: 'Votre numéro d’accès et votre PIN, l’application photoTAN de comdirect et, une seule fois, un client ID et un client secret. Vous les trouvez dans la banque en ligne sous « Verwaltung » → « Entwicklerzugang ». L’assistant vous guide pas à pas.',
    es: 'Tu número de acceso y PIN, la app photoTAN de comdirect y, una sola vez, un client ID y un client secret. Los encontrarás en la banca online en «Verwaltung» → «Entwicklerzugang». El asistente te guía paso a paso.',
    it: 'Il tuo numero di accesso e il PIN, l’app photoTAN di comdirect e, una sola volta, client ID e client secret. Li trovi nell’online banking in «Verwaltung» → «Entwicklerzugang». La procedura guidata ti accompagna passo dopo passo.',
    nl: 'Je toegangsnummer en pincode, de photoTAN-app van comdirect en eenmalig een client-ID en client-secret. Die vind je in online bankieren onder ‘Verwaltung’ → ‘Entwicklerzugang’. De installatieassistent helpt je stap voor stap.',
    pl: 'Numer dostępu i PIN, aplikacja photoTAN comdirect oraz jednorazowo client ID i client secret. Znajdziesz je w bankowości internetowej w „Verwaltung” → „Entwicklerzugang”. Asystent konfiguracji poprowadzi Cię krok po kroku.',
    pt: 'O seu número de acesso e PIN, a app photoTAN da comdirect e, uma única vez, um client ID e um client secret. Encontra-os no online banking em «Verwaltung» → «Entwicklerzugang». O assistente guia-o passo a passo.',
    tr: 'Erişim numaranız ve PIN’iniz, comdirect photoTAN uygulaması ve bir kereliğine client ID ile client secret. Bunları internet bankacılığında “Verwaltung” → “Entwicklerzugang” altında bulursunuz. Kurulum yardımcısı size adım adım yol gösterir.',
    ru: 'Номер доступа и PIN, приложение photoTAN от comdirect и один раз — client ID и client secret. Их можно найти в онлайн-банкинге в разделе «Verwaltung» → «Entwicklerzugang». Мастер настройки проведёт вас шаг за шагом.',
    uk: 'Номер доступу та PIN, застосунок photoTAN від comdirect і одноразово — client ID та client secret. Їх можна знайти в онлайн-банкінгу в розділі «Verwaltung» → «Entwicklerzugang». Майстер налаштування проведе вас крок за кроком.',
    zh: '你的访问号码和 PIN、comdirect 的 photoTAN 应用，以及一次性的 Client ID 和 Client Secret。它们位于网上银行的“Verwaltung”→“Entwicklerzugang”中。设置向导会一步步引导你。',
  },
  faq_q3: {
    en: 'Why do I have to approve the login every time?', de: 'Warum muss ich die Anmeldung jedes Mal freigeben?',
    fr: 'Pourquoi dois-je valider la connexion à chaque fois ?', es: '¿Por qué tengo que autorizar el acceso cada vez?',
    it: 'Perché devo autorizzare l’accesso ogni volta?', nl: 'Waarom moet ik de aanmelding elke keer goedkeuren?',
    pl: 'Dlaczego za każdym razem muszę zatwierdzać logowanie?', pt: 'Porque tenho de autorizar o início de sessão sempre?',
    tr: 'Girişi neden her seferinde onaylamam gerekiyor?', ru: 'Почему вход нужно подтверждать каждый раз?',
    uk: 'Чому вхід потрібно підтверджувати щоразу?', zh: '为什么每次都要批准登录？',
  },
  faq_a3: {
    en: 'comdirect requires an approval in the photoTAN app for every new session. The session ends when Kontolupe is locked or closed. Without a connection, the app shows the data loaded last.',
    de: 'Die comdirect verlangt für jede neue Sitzung eine Freigabe in der photoTAN-App. Die Sitzung endet, wenn Kontolupe gesperrt oder geschlossen wird. Ohne Verbindung zeigt die App den zuletzt geladenen Stand.',
    fr: 'comdirect exige une validation dans l’application photoTAN pour chaque nouvelle session. La session se termine lorsque Kontolupe est verrouillé ou fermé. Sans connexion, l’application affiche les dernières données chargées.',
    es: 'comdirect exige una autorización en la app photoTAN para cada nueva sesión. La sesión termina cuando Kontolupe se bloquea o se cierra. Sin conexión, la app muestra los últimos datos cargados.',
    it: 'comdirect richiede un’autorizzazione nell’app photoTAN per ogni nuova sessione. La sessione termina quando Kontolupe viene bloccata o chiusa. Senza connessione, l’app mostra gli ultimi dati caricati.',
    nl: 'comdirect vraagt voor elke nieuwe sessie een goedkeuring in de photoTAN-app. De sessie eindigt als Kontolupe wordt vergrendeld of gesloten. Zonder verbinding toont de app de laatst geladen gegevens.',
    pl: 'comdirect wymaga zatwierdzenia w aplikacji photoTAN przy każdej nowej sesji. Sesja kończy się po zablokowaniu lub zamknięciu Kontolupe. Bez połączenia aplikacja pokazuje ostatnio wczytane dane.',
    pt: 'A comdirect exige uma autorização na app photoTAN para cada nova sessão. A sessão termina quando o Kontolupe é bloqueado ou fechado. Sem ligação, a app mostra os últimos dados carregados.',
    tr: 'comdirect her yeni oturum için photoTAN uygulamasında onay ister. Oturum, Kontolupe kilitlendiğinde veya kapatıldığında sona erer. Bağlantı yokken uygulama en son yüklenen verileri gösterir.',
    ru: 'comdirect требует подтверждения в приложении photoTAN для каждого нового сеанса. Сеанс завершается, когда Kontolupe блокируется или закрывается. Без подключения приложение показывает последние загруженные данные.',
    uk: 'comdirect вимагає підтвердження в застосунку photoTAN для кожного нового сеансу. Сеанс завершується, коли Kontolupe блокується або закривається. Без з’єднання застосунок показує останні завантажені дані.',
    zh: 'comdirect 要求每次新会话都在 photoTAN 应用中批准。Kontolupe 锁定或关闭时会话结束。未连接时，应用显示最后加载的数据。',
  },
  faq_q4: {
    en: 'What is the TAN lock protection?', de: 'Was ist der TAN-Sperrschutz?', fr: 'Qu’est-ce que la protection contre le blocage TAN ?',
    es: '¿Qué es la protección contra el bloqueo por TAN?', it: 'Cos’è la protezione dal blocco TAN?', nl: 'Wat is de TAN-blokkeringsbeveiliging?',
    pl: 'Czym jest ochrona przed blokadą TAN?', pt: 'O que é a proteção contra bloqueio por TAN?', tr: 'TAN kilit koruması nedir?',
    ru: 'Что такое защита от блокировки TAN?', uk: 'Що таке захист від блокування TAN?', zh: '什么是 TAN 锁定保护？',
  },
  faq_a4: {
    en: 'The bank blocks online access after several unconfirmed approval requests or wrong TANs. Kontolupe counts along and stops requesting approvals in time. You can see the counters under “More”. After a successful login on the comdirect website, you can reset them.',
    de: 'Die Bank sperrt den Online-Zugang nach mehreren unbestätigten Freigabe-Anfragen oder falschen TANs. Kontolupe zählt mit und fragt rechtzeitig keine weitere Freigabe mehr an. Den Stand siehst du unter „Mehr“. Nach einer erfolgreichen Anmeldung auf der comdirect-Website kannst du den Zähler zurücksetzen.',
    fr: 'La banque bloque l’accès en ligne après plusieurs demandes de validation non confirmées ou de mauvais TAN. Kontolupe les compte et cesse à temps de demander des validations. Les compteurs sont visibles sous « Plus ». Après une connexion réussie sur le site de comdirect, vous pouvez les remettre à zéro.',
    es: 'El banco bloquea el acceso online tras varias solicitudes de autorización sin confirmar o TAN incorrectas. Kontolupe las cuenta y deja de pedir autorizaciones a tiempo. Los contadores están en «Más». Tras un acceso correcto en la web de comdirect, puedes ponerlos a cero.',
    it: 'La banca blocca l’accesso online dopo diverse richieste di autorizzazione non confermate o TAN errate. Kontolupe le conta e smette in tempo di chiedere autorizzazioni. I contatori sono in «Altro». Dopo un accesso riuscito sul sito comdirect puoi azzerarli.',
    nl: 'De bank blokkeert de online toegang na meerdere onbevestigde goedkeuringsverzoeken of foute TAN’s. Kontolupe telt mee en stopt op tijd met nieuwe verzoeken. De tellers zie je onder ‘Meer’. Na een geslaagde aanmelding op de website van comdirect kun je ze terugzetten.',
    pl: 'Bank blokuje dostęp online po kilku niepotwierdzonych prośbach o zatwierdzenie lub błędnych TAN. Kontolupe je liczy i w porę przestaje prosić o zatwierdzenie. Liczniki znajdziesz w „Więcej”. Po udanym logowaniu na stronie comdirect możesz je wyzerować.',
    pt: 'O banco bloqueia o acesso online após vários pedidos de autorização não confirmados ou TAN errados. O Kontolupe conta-os e deixa de pedir autorizações a tempo. Os contadores estão em «Mais». Após um início de sessão bem-sucedido no site da comdirect, pode repô-los.',
    tr: 'Banka, onaylanmamış birkaç onay isteğinden veya yanlış TAN’lardan sonra çevrimiçi erişimi kilitler. Kontolupe bunları sayar ve zamanında yeni onay istemeyi bırakır. Sayaçları “Daha fazla” altında görürsünüz. comdirect web sitesinde başarılı bir girişten sonra sıfırlayabilirsiniz.',
    ru: 'Банк блокирует онлайн-доступ после нескольких неподтверждённых запросов или неверных TAN. Kontolupe ведёт учёт и вовремя прекращает запрашивать подтверждения. Счётчики видны в разделе «Ещё». После успешного входа на сайте comdirect их можно сбросить.',
    uk: 'Банк блокує онлайн-доступ після кількох непідтверджених запитів або неправильних TAN. Kontolupe веде облік і вчасно припиняє запитувати підтвердження. Лічильники видно в розділі «Більше». Після успішного входу на сайті comdirect їх можна скинути.',
    zh: '多次未确认的批准请求或错误的 TAN 会导致银行锁定网上访问。Kontolupe 会进行计数，并及时停止发起新的批准请求。计数可在“更多”中查看。在 comdirect 网站成功登录后，可以将其重置。',
  },
  faq_q5: {
    en: 'Where is my data stored?', de: 'Wo werden meine Daten gespeichert?', fr: 'Où mes données sont-elles stockées ?', es: '¿Dónde se guardan mis datos?',
    it: 'Dove vengono salvati i miei dati?', nl: 'Waar worden mijn gegevens opgeslagen?', pl: 'Gdzie są przechowywane moje dane?',
    pt: 'Onde são guardados os meus dados?', tr: 'Verilerim nerede saklanıyor?', ru: 'Где хранятся мои данные?', uk: 'Де зберігаються мої дані?', zh: '我的数据存储在哪里？',
  },
  faq_a5: {
    en: 'Only on this phone, encrypted with a key from the Android keystore. Kontolupe only talks to comdirect. There are no Kontolupe servers, no ads and no tracking.',
    de: 'Nur auf diesem Handy, verschlüsselt mit einem Schlüssel aus dem Android-Schlüsselspeicher. Kontolupe spricht ausschließlich mit der comdirect. Es gibt keine Kontolupe-Server, keine Werbung und kein Tracking.',
    fr: 'Uniquement sur ce téléphone, chiffrées avec une clé du coffre de clés Android. Kontolupe ne communique qu’avec comdirect. Pas de serveur Kontolupe, pas de publicité, pas de suivi.',
    es: 'Solo en este móvil, cifrados con una clave del almacén de claves de Android. Kontolupe solo se comunica con comdirect. No hay servidores de Kontolupe, ni publicidad, ni seguimiento.',
    it: 'Solo su questo telefono, cifrati con una chiave del keystore di Android. Kontolupe comunica solo con comdirect. Nessun server Kontolupe, nessuna pubblicità, nessun tracciamento.',
    nl: 'Alleen op deze telefoon, versleuteld met een sleutel uit de Android-sleutelopslag. Kontolupe communiceert alleen met comdirect. Geen Kontolupe-servers, geen reclame en geen tracking.',
    pl: 'Tylko na tym telefonie, zaszyfrowane kluczem z magazynu kluczy Androida. Kontolupe komunikuje się wyłącznie z comdirect. Nie ma serwerów Kontolupe, reklam ani śledzenia.',
    pt: 'Apenas neste telemóvel, encriptados com uma chave do armazenamento de chaves do Android. O Kontolupe só comunica com a comdirect. Não há servidores Kontolupe, publicidade nem rastreio.',
    tr: 'Yalnızca bu telefonda, Android anahtar deposundaki bir anahtarla şifrelenmiş olarak. Kontolupe yalnızca comdirect ile iletişim kurar. Kontolupe sunucusu, reklam veya izleme yoktur.',
    ru: 'Только на этом телефоне, в зашифрованном виде с ключом из хранилища ключей Android. Kontolupe обменивается данными только с comdirect. Нет серверов Kontolupe, рекламы и отслеживания.',
    uk: 'Лише на цьому телефоні, у зашифрованому вигляді з ключем зі сховища ключів Android. Kontolupe обмінюється даними тільки з comdirect. Немає серверів Kontolupe, реклами й відстеження.',
    zh: '仅保存在本手机上，并使用 Android 密钥库中的密钥加密。Kontolupe 只与 comdirect 通信。没有 Kontolupe 服务器、没有广告、没有跟踪。',
  },
  faq_q6: {
    en: 'How are transactions assigned to categories?', de: 'Wie werden Umsätze Kategorien zugeordnet?', fr: 'Comment les opérations sont-elles classées ?',
    es: '¿Cómo se asignan los movimientos a categorías?', it: 'Come vengono assegnati i movimenti alle categorie?', nl: 'Hoe worden transacties ingedeeld?',
    pl: 'Jak transakcje są przypisywane do kategorii?', pt: 'Como são atribuídos os movimentos às categorias?', tr: 'Hareketler kategorilere nasıl atanır?',
    ru: 'Как операции распределяются по категориям?', uk: 'Як операції розподіляються за категоріями?', zh: '交易如何归入分类？',
  },
  faq_a6: {
    en: 'Using keywords, e.g. “rewe” for groceries. Under “Transactions”, tap a booking and then “Change category”: Kontolupe creates an own rule that also applies to future transactions. All rules are under Planning → Categories.',
    de: 'Über Suchbegriffe, z. B. „rewe“ für Lebensmittel. Tippe unter „Umsätze“ auf eine Buchung und dann auf „Kategorie ändern“: Kontolupe legt eine eigene Regel an, die auch für künftige Umsätze gilt. Alle Regeln findest du unter Planung → Kategorien.',
    fr: 'À l’aide de mots-clés, p. ex. « rewe » pour l’alimentation. Sous « Opérations », touchez une écriture puis « Changer de catégorie » : Kontolupe crée une règle personnelle qui s’applique aussi aux opérations futures. Toutes les règles se trouvent sous Planification → Catégories.',
    es: 'Mediante palabras clave, p. ej. «rewe» para alimentación. En «Movimientos», toca un apunte y luego «Cambiar categoría»: Kontolupe crea una regla propia que también se aplica a movimientos futuros. Todas las reglas están en Planificación → Categorías.',
    it: 'Tramite parole chiave, ad es. «rewe» per la spesa. In «Movimenti» tocca una registrazione e poi «Cambia categoria»: Kontolupe crea una regola personale valida anche per i movimenti futuri. Tutte le regole sono in Pianificazione → Categorie.',
    nl: 'Met zoekwoorden, bijv. ‘rewe’ voor boodschappen. Tik onder ‘Transacties’ op een boeking en dan op ‘Categorie wijzigen’: Kontolupe maakt een eigen regel die ook voor toekomstige transacties geldt. Alle regels staan onder Planning → Categorieën.',
    pl: 'Na podstawie słów kluczowych, np. „rewe” dla żywności. W „Transakcje” dotknij księgowania, a potem „Zmień kategorię”: Kontolupe utworzy własną regułę, która obejmie też przyszłe transakcje. Wszystkie reguły są w Planowanie → Kategorie.',
    pt: 'Através de palavras-chave, p. ex. «rewe» para supermercado. Em «Movimentos», toque num lançamento e depois em «Alterar categoria»: o Kontolupe cria uma regra própria que também se aplica a movimentos futuros. Todas as regras estão em Planeamento → Categorias.',
    tr: 'Anahtar kelimelerle, ör. market için “rewe”. “Hareketler” altında bir kayda ve ardından “Kategoriyi değiştir”e dokunun: Kontolupe gelecekteki hareketler için de geçerli kendi kuralınızı oluşturur. Tüm kurallar Planlama → Kategoriler altındadır.',
    ru: 'По ключевым словам, например «rewe» для продуктов. В разделе «Операции» нажмите на проводку, затем «Изменить категорию»: Kontolupe создаст своё правило, которое действует и для будущих операций. Все правила — в разделе Планирование → Категории.',
    uk: 'За ключовими словами, наприклад «rewe» для продуктів. У розділі «Операції» торкніться проводки, потім «Змінити категорію»: Kontolupe створить власне правило, яке діятиме й для майбутніх операцій. Усі правила — у розділі Планування → Категорії.',
    zh: '通过关键词，例如用“rewe”表示食品杂货。在“交易”中点按一笔记录，再点“更改分类”：Kontolupe 会创建一条自定义规则，未来的交易也适用。所有规则位于“规划 → 分类”。',
  },
  faq_q7: {
    en: 'What should I do if I lose my phone?', de: 'Was tun, wenn das Handy verloren geht?', fr: 'Que faire si je perds mon téléphone ?',
    es: '¿Qué hago si pierdo el móvil?', it: 'Cosa faccio se perdo il telefono?', nl: 'Wat moet ik doen als ik mijn telefoon kwijt ben?',
    pl: 'Co zrobić, gdy zgubię telefon?', pt: 'O que faço se perder o telemóvel?', tr: 'Telefonumu kaybedersem ne yapmalıyım?',
    ru: 'Что делать, если телефон потерян?', uk: 'Що робити, якщо телефон загубився?', zh: '手机丢失怎么办？',
  },
  faq_a7: {
    en: 'Without your screen lock, nobody can access the stored data. To be safe, you can reset or delete the client credentials in online banking under “Entwicklerzugang” and change your PIN if necessary.',
    de: 'Ohne deine Displaysperre kommt niemand an die gespeicherten Daten. Sicherheitshalber kannst du im Online-Banking unter „Entwicklerzugang“ die Client-Zugangsdaten zurücksetzen oder löschen und bei Bedarf die PIN ändern.',
    fr: 'Sans votre verrouillage d’écran, personne ne peut accéder aux données enregistrées. Par sécurité, vous pouvez réinitialiser ou supprimer les identifiants client dans la banque en ligne sous « Entwicklerzugang » et, si nécessaire, changer votre PIN.',
    es: 'Sin tu bloqueo de pantalla nadie puede acceder a los datos guardados. Por seguridad, puedes restablecer o eliminar las credenciales de cliente en la banca online en «Entwicklerzugang» y, si es necesario, cambiar el PIN.',
    it: 'Senza il blocco schermo nessuno può accedere ai dati salvati. Per sicurezza puoi reimpostare o eliminare le credenziali client nell’online banking in «Entwicklerzugang» e, se necessario, cambiare il PIN.',
    nl: 'Zonder je schermvergrendeling kan niemand bij de opgeslagen gegevens. Voor de zekerheid kun je in online bankieren onder ‘Entwicklerzugang’ de clientgegevens resetten of verwijderen en zo nodig je pincode wijzigen.',
    pl: 'Bez blokady ekranu nikt nie uzyska dostępu do zapisanych danych. Dla bezpieczeństwa możesz w bankowości internetowej w „Entwicklerzugang” zresetować lub usunąć dane klienta i w razie potrzeby zmienić PIN.',
    pt: 'Sem o seu bloqueio de ecrã, ninguém acede aos dados guardados. Por segurança, pode repor ou eliminar as credenciais de cliente no online banking em «Entwicklerzugang» e, se necessário, alterar o PIN.',
    tr: 'Ekran kilidiniz olmadan kimse kayıtlı verilere erişemez. Güvenlik için internet bankacılığında “Entwicklerzugang” altında client bilgilerini sıfırlayabilir veya silebilir, gerekirse PIN’inizi değiştirebilirsiniz.',
    ru: 'Без вашей блокировки экрана никто не получит доступ к сохранённым данным. Для надёжности можно сбросить или удалить клиентские данные в онлайн-банкинге в разделе «Entwicklerzugang» и при необходимости сменить PIN.',
    uk: 'Без вашого блокування екрана ніхто не отримає доступу до збережених даних. Для надійності можна скинути або видалити клієнтські дані в онлайн-банкінгу в розділі «Entwicklerzugang» і за потреби змінити PIN.',
    zh: '没有你的屏幕锁，任何人都无法访问已存储的数据。为安全起见，你可以在网上银行的“Entwicklerzugang”中重置或删除客户端凭据，必要时更改 PIN。',
  },
  faq_q8: {
    en: 'Does Kontolupe cost anything? Where do I report problems?', de: 'Kostet Kontolupe etwas? Wo melde ich Fehler?',
    fr: 'Kontolupe est-il payant ? Où signaler un problème ?', es: '¿Kontolupe cuesta algo? ¿Dónde informo de errores?',
    it: 'Kontolupe costa qualcosa? Dove segnalo i problemi?', nl: 'Kost Kontolupe iets? Waar meld ik fouten?',
    pl: 'Czy Kontolupe coś kosztuje? Gdzie zgłaszać błędy?', pt: 'O Kontolupe custa alguma coisa? Onde comunico erros?',
    tr: 'Kontolupe ücretli mi? Hataları nereye bildiririm?', ru: 'Kontolupe платный? Куда сообщать об ошибках?',
    uk: 'Kontolupe платний? Куди повідомляти про помилки?', zh: 'Kontolupe 收费吗？在哪里反馈问题？',
  },
  faq_a8: {
    en: 'Kontolupe is free, without ads and open source. You can report questions and bugs on the project page: {0}',
    de: 'Kontolupe ist kostenlos, ohne Werbung und quelloffen. Fragen und Fehler kannst du auf der Projektseite melden: {0}',
    fr: 'Kontolupe est gratuit, sans publicité et open source. Vous pouvez signaler questions et bugs sur la page du projet : {0}',
    es: 'Kontolupe es gratuito, sin publicidad y de código abierto. Puedes comunicar preguntas y errores en la página del proyecto: {0}',
    it: 'Kontolupe è gratuito, senza pubblicità e open source. Puoi segnalare domande ed errori sulla pagina del progetto: {0}',
    nl: 'Kontolupe is gratis, zonder reclame en open source. Vragen en fouten meld je op de projectpagina: {0}',
    pl: 'Kontolupe jest darmowe, bez reklam i open source. Pytania i błędy możesz zgłaszać na stronie projektu: {0}',
    pt: 'O Kontolupe é gratuito, sem publicidade e de código aberto. Pode comunicar dúvidas e erros na página do projeto: {0}',
    tr: 'Kontolupe ücretsizdir, reklamsızdır ve açık kaynaklıdır. Soruları ve hataları proje sayfasında bildirebilirsiniz: {0}',
    ru: 'Kontolupe бесплатный, без рекламы и с открытым кодом. Вопросы и ошибки можно сообщать на странице проекта: {0}',
    uk: 'Kontolupe безкоштовний, без реклами та з відкритим кодом. Запитання й помилки можна повідомляти на сторінці проєкту: {0}',
    zh: 'Kontolupe 免费、无广告且开源。问题和错误可在项目页面反馈：{0}',
  },

  // ---------------------------------------------------------------- Etappe 4: Bilder im Einrichtungsassistenten
  illu_push_desc: {
    en: 'Illustration: phone showing an approval notification that is confirmed with a tick',
    de: 'Bild: Handy mit einer Freigabe-Nachricht, die mit einem Haken bestätigt wird',
    fr: 'Illustration : téléphone affichant une notification de validation confirmée par une coche',
    es: 'Ilustración: móvil con una notificación de autorización confirmada con una marca de verificación',
    it: 'Illustrazione: telefono con una notifica di autorizzazione confermata da una spunta',
    nl: 'Afbeelding: telefoon met een goedkeuringsmelding die met een vinkje wordt bevestigd',
    pl: 'Ilustracja: telefon z powiadomieniem o zatwierdzeniu potwierdzonym znaczkiem',
    pt: 'Ilustração: telemóvel com uma notificação de autorização confirmada com um visto',
    tr: 'Görsel: onay işaretiyle onaylanan bir onay bildirimi gösteren telefon',
    ru: 'Иллюстрация: телефон с уведомлением о подтверждении и галочкой',
    uk: 'Ілюстрація: телефон зі сповіщенням про підтвердження та галочкою',
    zh: '插图：手机上显示一条已用对勾确认的批准通知',
  },
  illu_access_desc: {
    en: 'Illustration: online banking in the browser; in the menu on the left, a section opens a submenu with the highlighted entry',
    de: 'Bild: Online-Banking im Browser; im Menü links öffnet ein Bereich ein Untermenü mit dem hervorgehobenen Eintrag',
    fr: 'Illustration : banque en ligne dans le navigateur ; dans le menu de gauche, une rubrique ouvre un sous-menu avec l’entrée mise en évidence',
    es: 'Ilustración: banca online en el navegador; en el menú de la izquierda, una sección abre un submenú con la entrada resaltada',
    it: 'Illustrazione: online banking nel browser; nel menu a sinistra una sezione apre un sottomenu con la voce evidenziata',
    nl: 'Afbeelding: online bankieren in de browser; in het menu links opent een onderdeel een submenu met het gemarkeerde item',
    pl: 'Ilustracja: bankowość internetowa w przeglądarce; w menu po lewej sekcja otwiera podmenu z wyróżnioną pozycją',
    pt: 'Ilustração: online banking no browser; no menu à esquerda, uma secção abre um submenu com a entrada destacada',
    tr: 'Görsel: tarayıcıda internet bankacılığı; soldaki menüde bir bölüm, vurgulanan girişin bulunduğu bir alt menü açar',
    ru: 'Иллюстрация: онлайн-банкинг в браузере; в меню слева раздел открывает подменю с выделенным пунктом',
    uk: 'Ілюстрація: онлайн-банкінг у браузері; у меню ліворуч розділ відкриває підменю з виділеним пунктом',
    zh: '插图：浏览器中的网上银行；左侧菜单中的一个栏目打开子菜单，其中一项被突出显示',
  },
  illu_credentials_desc: {
    en: 'Illustration: ID card and key, standing for client ID and client secret',
    de: 'Bild: Ausweiskarte und Schlüssel, stellvertretend für Client-ID und Client-Secret',
    fr: 'Illustration : carte d’identité et clé, représentant le client ID et le client secret',
    es: 'Ilustración: tarjeta de identificación y llave, que representan el client ID y el client secret',
    it: 'Illustrazione: tessera e chiave, che rappresentano client ID e client secret',
    nl: 'Afbeelding: identiteitskaart en sleutel, als symbool voor client-ID en client-secret',
    pl: 'Ilustracja: karta identyfikacyjna i klucz, symbolizujące client ID i client secret',
    pt: 'Ilustração: cartão de identificação e chave, que representam o client ID e o client secret',
    tr: 'Görsel: client ID ve client secret’ı temsil eden kimlik kartı ve anahtar',
    ru: 'Иллюстрация: удостоверение и ключ — символы client ID и client secret',
    uk: 'Ілюстрація: посвідчення та ключ — символи client ID і client secret',
    zh: '插图：身份卡和钥匙，代表 Client ID 和 Client Secret',
  },
  illu_login_desc: {
    en: 'Illustration: phone with fields for access number and hidden PIN',
    de: 'Bild: Handy mit Feldern für Zugangsnummer und verdeckte PIN',
    fr: 'Illustration : téléphone avec des champs pour le numéro d’accès et le PIN masqué',
    es: 'Ilustración: móvil con campos para el número de acceso y el PIN oculto',
    it: 'Illustrazione: telefono con i campi per numero di accesso e PIN nascosto',
    nl: 'Afbeelding: telefoon met velden voor toegangsnummer en verborgen pincode',
    pl: 'Ilustracja: telefon z polami na numer dostępu i ukryty PIN',
    pt: 'Ilustração: telemóvel com campos para o número de acesso e o PIN oculto',
    tr: 'Görsel: erişim numarası ve gizli PIN alanları olan telefon',
    ru: 'Иллюстрация: телефон с полями для номера доступа и скрытого PIN',
    uk: 'Ілюстрація: телефон із полями для номера доступу та прихованого PIN',
    zh: '插图：手机上有访问号码和隐藏 PIN 的输入框',
  },
  illu_secure_desc: {
    en: 'Illustration: shield with a lock; the access data is stored encrypted on the phone',
    de: 'Bild: Schild mit Schloss; die Zugangsdaten werden verschlüsselt auf dem Handy gespeichert',
    fr: 'Illustration : bouclier avec un cadenas ; les données d’accès sont stockées chiffrées sur le téléphone',
    es: 'Ilustración: escudo con candado; los datos de acceso se guardan cifrados en el móvil',
    it: 'Illustrazione: scudo con lucchetto; i dati di accesso vengono salvati cifrati sul telefono',
    nl: 'Afbeelding: schild met slot; de toegangsgegevens worden versleuteld op de telefoon opgeslagen',
    pl: 'Ilustracja: tarcza z kłódką; dane dostępowe są zapisywane w telefonie w postaci zaszyfrowanej',
    pt: 'Ilustração: escudo com cadeado; os dados de acesso são guardados encriptados no telemóvel',
    tr: 'Görsel: kilitli kalkan; erişim bilgileri telefonda şifreli olarak saklanır',
    ru: 'Иллюстрация: щит с замком; данные доступа хранятся на телефоне в зашифрованном виде',
    uk: 'Ілюстрація: щит із замком; дані доступу зберігаються на телефоні в зашифрованому вигляді',
    zh: '插图：带锁的盾牌；访问数据以加密方式保存在手机上',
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
