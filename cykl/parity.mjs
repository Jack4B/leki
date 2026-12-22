/**
 * Zapisuje wyniki modułu TypeScript dla wymyślonych, losowanych (ze stałym ziarnem) dzienników. Test `CyParityTest` w `core` porównuje z nimi
 * wersję w Kotlinie, której używa aplikacja. Uruchomienie: `node parity.mjs` (nadpisuje plik w core/src/test/resources/fixtures).
 */
import { writeFileSync } from "node:fs";
import { analyze } from "./src/analysis.ts";
import { addDays } from "./src/dates.ts";
import { parseBackup, saveDay, toggleEntry } from "./src/model.ts";
import { buildBrief, intimacyOf, lanesOf, monthlyOf } from "./src/report.ts";

let seed = 20300101;
const rnd = () => { seed = (seed * 1103515245 + 12345) % 2147483648; return seed / 2147483648; };
const int = (a, b) => a + Math.floor(rnd() * (b - a + 1));
const pick = (a) => a[int(0, a.length - 1)];
const chance = (p) => rnd() < p;

const BANDS = [undefined, "18-25", "26-41", "42-45", "46-50", "51+"];
const CONDITIONS = ["", "anemia", "wykluczono: brak anemii", "niska ferrytyna", "choroba A"];

const make = (n) => {
  const entries = [];
  const base = int(24, 34), spread = pick([0, 1, 2, 4, 9]), count = pick([0, 1, 2, 3, 5, 7, 9, 14]);
  let s = addDays("2030-01-01", int(0, 60)), prevStart = null;
  for (let i = 0; i < count; i++) {
    entries.push({ type: "period_start", date: s });
    const bleed = int(3, chance(0.1) ? 10 : 6);
    if (chance(0.8)) entries.push({ type: "period_end", date: addDays(s, bleed - 1) });
    if (chance(0.1)) entries.push({ type: "period_start", date: addDays(s, int(1, 12)) });
    for (let d = 0; d < bleed; d++) {
      if (chance(0.5)) entries.push({ type: "flow", date: addDays(s, d), value: int(1, 5) });
      if (chance(0.15)) entries.push({ type: "clot", date: addDays(s, d) });
      if (chance(0.3)) entries.push({ type: "pain", date: addDays(s, d), value: int(1, 10), limits: chance(0.3) });
    }
    prevStart = s;
    s = addDays(s, Math.max(12, base + int(-spread, spread) + (chance(0.06) ? pick([30, 45, 100, 380]) : 0)));
    for (let k = int(0, 8); k > 0; k--) entries.push({ type: pick(["sex", "sex", "protected", "him", "masturb", "spotting"]), date: addDays(prevStart, int(0, base)) });
    if (chance(0.3)) { const d = int(9, 18); entries.push({ type: "lh", date: addDays(prevStart, d), result: pick(["pos", "pos", "neg"]) }); if (chance(0.5)) entries.push({ type: "lh", date: addDays(prevStart, d + int(1, 4)), result: "pos" }); }
  }
  const today = count ? addDays(prevStart, chance(0.15) ? int(35, 420) : int(0, 34)) : "2030-05-05";
  if (chance(0.15)) entries.push({ type: "preg_test", date: addDays(today, -int(0, 120)), result: pick(["pos", "neg"]) });
  if (!entries.length) entries.push({ type: "note", date: today, text: "notatka" });
  const settings = {};
  const band = pick(BANDS); if (band) settings.ageBand = band;
  if (chance(0.3)) settings.mode = pick(["normal", "hormonal", "pause"]);
  if (chance(0.3)) settings.lutealDays = int(12, 16);
  if (chance(0.2)) settings.averageCycleLength = int(25, 36);
  const c = pick(CONDITIONS); if (c) settings.health = { conditions: c, tsh: "wynik X" };
  return { db: JSON.stringify({ entries, cycles: {}, settings }), today, n };
};

const L = { high: "H", mid: "M", low: "-" };
const round = (v, d) => Math.round(v * 10 ** d) / 10 ** d;
const cases = Array.from({ length: 80 }, (_, n) => {
  const c = make(n), db = parseBackup(c.db), a = analyze(db, c.today), p = a.pred, from = addDays(c.today, -70);
  const days = Array.from({ length: 180 }, (_, i) => a.info(addDays(from, i)));
  const date = addDays(c.today, -int(0, 40)), type = pick(["sex", "protected", "him", "spotting", "lh", "period_start"]);
  const form = { toggles: ["period_start", "sex", "protected", "him", "lh", "clot"].filter(() => chance(0.5)), flow: int(0, 5), pain: int(0, 3), limits: chance(0.5), pill: pick(["", "Lek A"]), test: pick(["", "neg", "pos"]), note: pick(["", " tekst "]), soloType: pick(["him", "masturb"]) };
  const sorted = (list) => list.map((e) => [e.date, e.type, e.value ?? "", e.text ?? "", e.result ?? "", e.limits ? 1 : 0].join("|")).sort();
  return {
    ...c, from,
    cycleDay: a.cycleDay, phase: a.phase, bleedLen: a.hist.bleedLen, cycles: a.hist.cycles.map((x) => `${x.start} ${x.days} ${x.bleed}`),
    pred: [p.lengthMedian, p.lengthLow, p.lengthHigh, round(p.lengthSd, 6), p.confidence, p.expectedOvulation, p.lhUsed, p.overdueDays, p.noForecast, p.mode,
      p.nextRun ? `${p.nextRun.from} ${p.nextRun.to} ${p.nextRun.peak}` : null, p.calendar ? `${p.calendar.from} ${p.calendar.to} ${p.calendar.n} ${p.calendar.standardDays}` : null],
    next: p.nextPeriods.map((x) => `${x.date} ${x.from} ${x.to}`),
    level: days.map((d) => L[d.level]).join(""), bleed: days.map((d) => (d.bleed ? "B" : d.predBleed ? "p" : "-")).join(""),
    marks: days.map((d) => (d.ovulation ? "o" : d.lh ? "l" : d.calendar ? "c" : "-")).join(""),
    fert: days.map((d) => round(d.fertility, 4)).join(" ").replace(/\b0\b(?!\.)/g, ""), win: round(days.reduce((s, d) => s + d.window, 0), 5),
    trend: [a.trend.direction, round(a.trend.slope, 6), a.trend.recent3 && round(a.trend.recent3, 6), a.trend.prev3 && round(a.trend.prev3, 6)], straw: a.straw.stage,
    figo: [a.figo.freqOk, a.figo.regOk, a.figo.durOk, a.figo.hmb, a.figo.anemia, a.figo.urgent, a.figo.urgentWhy, a.figo.nCycles],
    brief: buildBrief(a, db, n % 2 === 1), intimacy: Object.values(intimacyOf(a)), months: monthlyOf(a).map((m) => `${m.month} ${m.sex} ${m.solo} ${m.bleed}`),
    lanes: lanesOf(a).map((l) => `${l.start} ${l.length} ${l.open} ${l.bleed} ${l.win ?? "-"} ${l.events.map((e) => `${e.day}${e.prot ? "z" : ""}`).join("/")} ${l.solo}`),
    edit: { date, type, toggled: sorted(toggleEntry(db.entries, date, type)), form, saved: sorted(saveDay(db.entries, date, form)) },
  };
});
const out = new URL("../core/src/test/resources/fixtures/cykl-parity.json", import.meta.url);
writeFileSync(process.argv[2] ?? out, "[\n" + cases.map((c) => JSON.stringify(c)).join(",\n") + "\n]\n");
