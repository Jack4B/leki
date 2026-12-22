/* Generuje app/src/main/kotlin/pl/asystent/leki/ui/PhIcons.kt z ikon Phosphor (MIT) jako wektory Compose
   oraz ikony widżetów (res/drawable/ic_w_*.xml), bo widżet może pokazać tylko zasób albo bitmapę.
   Pliki są w repozytorium, więc zwykłe budowanie tego nie wymaga. Uruchom po zmianie listy ikon:

     npm i --no-save @phosphor-icons/core && node scripts/gen-icons.js
*/
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..');
const assets = path.join(root, 'node_modules/@phosphor-icons/core/assets');
/* nazwa w kodzie -> [waga, nazwa pliku Phosphor] */
const icons = {
  Pill: ['regular', 'pill'], Heart: ['regular', 'heart'], Heartbeat: ['regular', 'heartbeat'], Flask: ['regular', 'flask'], FileText: ['regular', 'file-text'],
  GearSix: ['regular', 'gear-six'], Notebook: ['regular', 'notebook'], CalendarCheck: ['regular', 'calendar-check'], CaretRight: ['regular', 'caret-right'],
  CaretLeft: ['regular', 'caret-left'], Copy: ['regular', 'copy'], DownloadSimple: ['regular', 'download-simple'], UploadSimple: ['regular', 'upload-simple'],
  LockKey: ['regular', 'lock-key'], Printer: ['regular', 'printer'], Eye: ['regular', 'eye'], Plus: ['bold', 'plus'], Check: ['bold', 'check'], CheckCircle: ['fill', 'check-circle'],
  Drop: ['fill', 'drop'], Warning: ['fill', 'warning'], SunHorizon: ['regular', 'sun-horizon'], Sun: ['regular', 'sun'], CloudMoon: ['regular', 'cloud-moon'],
  MoonStars: ['regular', 'moon-stars'], Camera: ['regular', 'camera'], Image: ['regular', 'image'], FilePdf: ['regular', 'file-pdf'], Trash: ['regular', 'trash'],
  X: ['regular', 'x'], Bell: ['regular', 'bell'], Clock: ['regular', 'clock'], Info: ['regular', 'info'], FloppyDisk: ['regular', 'floppy-disk'],
  User: ['regular', 'user'], Sliders: ['regular', 'sliders-horizontal'], CalendarBlank: ['regular', 'calendar-blank'], Scan: ['regular', 'scan'],
  ArrowLeft: ['regular', 'arrow-left'], ListChecks: ['regular', 'list-checks'], Stethoscope: ['regular', 'stethoscope'], Table: ['regular', 'table'], Sparkle: ['regular', 'sparkle'], ShareNetwork: ['regular', 'share-network'], Pencil: ['regular', 'pencil-simple'],
  Star: ['regular', 'star'], StarFill: ['fill', 'star'], ArrowsOut: ['regular', 'arrows-out'], ChartBar: ['regular', 'chart-bar'], ChartLine: ['regular', 'chart-line'], Palette: ['regular', 'palette'],
};
let out = `package pl.asystent.leki.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/* Plik wygenerowany przez scripts/gen-icons.js z ikon Phosphor (licencja MIT). Nie edytuj ręcznie. */
object Ph {
    private fun icon(name: String, d: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 256f, 256f)
            .addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.Black))
            .build()

`;
for (const [k, [w, n]] of Object.entries(icons)) {
  const file = path.join(assets, w, w === 'regular' ? n + '.svg' : n + '-' + w + '.svg');
  const svg = fs.readFileSync(file, 'utf8');
  const paths = [...svg.matchAll(/<path d="([^"]+)"/g)].map(m => m[1]);
  if (paths.length !== 1) throw new Error(k + ': oczekiwano jednej ścieżki, jest ' + paths.length);
  out += `    val ${k}: ImageVector by lazy { icon("${k}", "${paths[0]}") }\n`;
}
out += '}\n';
fs.writeFileSync(path.join(root, 'app/src/main/kotlin/pl/asystent/leki/ui/PhIcons.kt'), out);
console.log('Zapisano PhIcons.kt:', Object.keys(icons).length, 'ikon');

/* ikony widżetów: kolor nadaje widżet */
const widget = { check: ['bold', 'check'], undo: ['bold', 'arrow-counter-clockwise'], plus: ['bold', 'plus'], warning: ['fill', 'warning'], lock: ['regular', 'lock-key'], pill: ['regular', 'pill'], heart: ['regular', 'heart'], user: ['regular', 'user'] };
for (const [k, [w, n]] of Object.entries(widget)) {
  const svg = fs.readFileSync(path.join(assets, w, w === 'regular' ? n + '.svg' : n + '-' + w + '.svg'), 'utf8');
  const paths = [...svg.matchAll(/<path d="([^"]+)"/g)].map(m => m[1]);
  fs.writeFileSync(path.join(root, 'app/src/main/res/drawable/ic_w_' + k + '.xml'), `<?xml version="1.0" encoding="utf-8"?>
<!-- Plik wygenerowany przez scripts/gen-icons.js z ikon Phosphor (licencja MIT). Nie edytuj ręcznie. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="256" android:viewportHeight="256">
${paths.map(d => `    <path android:fillColor="#FFFFFFFF" android:pathData="${d}" />`).join('\n')}
</vector>
`);
}
console.log('Zapisano ikony widżetów:', Object.keys(widget).length);
