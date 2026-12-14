// Erzeugt die Illustrationen des Einrichtungsassistenten als VectorDrawables (eigene Motive, keine Bank-Gestaltung).
// Aufruf: node tools/illustrations.mjs app/src/main/res/drawable
import { writeFileSync } from 'node:fs';
import { join } from 'node:path';

const out = process.argv[2];
const rr = (x, y, w, h, r) =>
  `M${x + r},${y}h${w - 2 * r}a${r},${r} 0,0 1,${r},${r}v${h - 2 * r}a${r},${r} 0,0 1,${-r},${r}h${-(w - 2 * r)}a${r},${r} 0,0 1,${-r},${-r}v${-(h - 2 * r)}a${r},${r} 0,0 1,${r},${-r}z`;
const circle = (cx, cy, r) => `M${cx - r},${cy}a${r},${r} 0,1 1,${2 * r},0a${r},${r} 0,1 1,${-2 * r},0z`;
const fill = (c, d) => `    <path android:fillColor="@color/${c}" android:pathData="${d}" />`;
const stroke = (c, d, w = 3) =>
  `    <path android:strokeColor="@color/${c}" android:strokeWidth="${w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="${d}" />`;
const vec = (body) => `<?xml version="1.0" encoding="utf-8"?>
<!-- Eigene Illustration für den Einrichtungsassistenten (Farben: values/ und values-night/colors.xml). -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="192dp" android:height="120dp"
    android:viewportWidth="240" android:viewportHeight="150">
${body.join('\n')}
</vector>
`;
const phone = (x, y) => [fill('illu_line', rr(x, y, 72, 136, 12)), fill('illu_surface', rr(x + 5, y + 10, 62, 116, 6))];

const files = {
  // Freigabe per Push: Handy mit Nachricht und Haken
  illu_push: [
    fill('illu_back', circle(120, 75, 70)),
    ...phone(84, 7),
    fill('illu_card', rr(93, 26, 54, 30, 5)),
    fill('illu_accent', circle(103, 36, 5)),
    fill('illu_line_soft', rr(112, 32, 30, 4, 2)),
    fill('illu_line_soft', rr(112, 40, 22, 4, 2)),
    fill('illu_line_soft', rr(99, 47, 42, 4, 2)),
    fill('illu_ok', circle(120, 95, 16)),
    stroke('illu_on_ok', 'M112,95l6,6l11,-12', 4),
    stroke('illu_accent', 'M168,40a14,14 0,0 1,0,22', 3),
    stroke('illu_accent', 'M176,32a26,26 0,0 1,0,38', 3),
    stroke('illu_accent', 'M72,40a14,14 0,0 0,0,22', 3),
    stroke('illu_accent', 'M64,32a26,26 0,0 0,0,38', 3),
  ],
  // Online-Banking im Browser: Menü links, Eintrag in einem Untermenü hervorgehoben (generisch, ohne Bank-Gestaltung)
  illu_dev_access: [
    fill('illu_line', rr(20, 12, 200, 126, 10)),
    fill('illu_surface', rr(25, 30, 190, 103, 4)),
    fill('illu_line_soft', circle(33, 21, 3)),
    fill('illu_line_soft', circle(43, 21, 3)),
    fill('illu_line_soft', circle(53, 21, 3)),
    fill('illu_card', rr(64, 17, 120, 8, 4)),
    fill('illu_back', rr(30, 36, 60, 92, 4)),
    fill('illu_line_soft', rr(36, 44, 40, 5, 2.5)),
    fill('illu_line_soft', rr(36, 56, 34, 5, 2.5)),
    fill('illu_accent', rr(33, 66, 54, 13, 4)),
    fill('illu_on_accent', rr(38, 70, 36, 5, 2.5)),
    fill('illu_line_soft', rr(36, 86, 38, 5, 2.5)),
    fill('illu_line_soft', rr(36, 98, 30, 5, 2.5)),
    stroke('illu_accent', 'M92,72h16', 3),
    stroke('illu_accent', 'M102,66l6,6l-6,6', 3),
    fill('illu_card', rr(114, 56, 92, 50, 5)),
    fill('illu_line_soft', rr(122, 64, 50, 5, 2.5)),
    fill('illu_ok', rr(119, 76, 82, 13, 4)),
    fill('illu_on_ok', rr(125, 80, 46, 5, 2.5)),
    fill('illu_line_soft', rr(122, 95, 40, 5, 2.5)),
    fill('illu_line', 'M178,84l0,26l7,-6l5,11l5,-2l-5,-11l9,-1z'),
  ],
  // Client-ID und Client-Secret: Ausweiskarte und Schlüssel
  illu_credentials: [
    fill('illu_back', circle(120, 75, 70)),
    fill('illu_line', rr(52, 38, 108, 70, 8)),
    fill('illu_card', rr(56, 42, 100, 62, 5)),
    fill('illu_accent', circle(78, 66, 10)),
    fill('illu_accent', rr(66, 80, 24, 12, 6)),
    fill('illu_line_soft', rr(98, 56, 48, 5, 2.5)),
    fill('illu_line_soft', rr(98, 68, 40, 5, 2.5)),
    fill('illu_line_soft', rr(98, 80, 30, 5, 2.5)),
    fill('illu_ok', circle(168, 98, 16)),
    fill('illu_surface', circle(168, 98, 6)),
    fill('illu_ok', rr(150, 94, 4, 8, 1)),
    fill('illu_ok', 'M120,94h34v8h-34z'),
    fill('illu_ok', 'M124,102h6v8h-6z'),
    fill('illu_ok', 'M134,102h6v6h-6z'),
  ],
  // Anmeldung: Handy mit Zugangsnummer und verdeckter PIN
  illu_login: [
    fill('illu_back', circle(120, 75, 70)),
    ...phone(84, 7),
    fill('illu_accent', circle(120, 34, 9)),
    fill('illu_card', rr(93, 52, 54, 16, 4)),
    fill('illu_line_soft', rr(98, 58, 34, 4, 2)),
    fill('illu_card', rr(93, 74, 54, 16, 4)),
    fill('illu_line', circle(103, 82, 3)),
    fill('illu_line', circle(113, 82, 3)),
    fill('illu_line', circle(123, 82, 3)),
    fill('illu_line', circle(133, 82, 3)),
    fill('illu_accent', rr(93, 100, 54, 14, 7)),
  ],
  // Sicher speichern: Schild mit Schloss
  illu_secure: [
    fill('illu_back', circle(120, 75, 70)),
    fill('illu_accent', 'M120,14l46,16v34c0,30 -20,50 -46,60c-26,-10 -46,-30 -46,-60v-34z'),
    fill('illu_surface', rr(102, 66, 36, 30, 5)),
    stroke('illu_surface', 'M108,66v-8a12,12 0,0 1,24,0v8', 5),
    fill('illu_accent', circle(120, 78, 4)),
    fill('illu_accent', rr(118, 80, 4, 9, 2)),
    fill('illu_ok', circle(160, 106, 14)),
    stroke('illu_on_ok', 'M153,106l5,5l9,-10', 4),
  ],
};

for (const [name, body] of Object.entries(files)) writeFileSync(join(out, name + '.xml'), vec(body));
console.log(Object.keys(files).length + ' Illustrationen');
