"use strict";

// ------------------------------------------------------------------ helpers

const $ = (sel, el = document) => el.querySelector(sel);

/** h("div", {class: "x", onclick: fn}, "text", child) → element. Text is never parsed as HTML. */
function h(tag, props = {}, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === undefined || v === null || v === false) continue;
    if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
    else if (k === "class") el.className = v;
    else if (k === "value") el.value = v;
    else if (k === "checked") el.checked = v;
    else el.setAttribute(k, v === true ? "" : v);
  }
  for (const c of children.flat(Infinity)) {
    if (c === null || c === undefined || c === false) continue;
    el.append(c instanceof Node ? c : document.createTextNode(String(c)));
  }
  return el;
}

async function api(method, path, body) {
  const res = await fetch(path, {
    method,
    headers: body ? { "Content-Type": "application/json" } : {},
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw { status: res.status, error: data.error || res.statusText, details: data.details };
  return data;
}

let toastTimer;
function toast(msg, isError = false) {
  const t = $("#toast");
  t.textContent = msg;
  t.className = "toast" + (isError ? " err" : "");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.add("hidden"), isError ? 7000 : 3500);
}
const fail = (e) => toast(e.error || String(e), true);

const lines = (text) => text.split("\n").map((s) => s.trim()).filter(Boolean);
const list = (text) => text.split(/[,、;]/).map((s) => s.trim()).filter(Boolean);
const debounce = (fn, ms) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };
const deckSort = (a, b) => a.replace(/\d+/, "").localeCompare(b.replace(/\d+/, "")) || parseInt(a.slice(1)) - parseInt(b.slice(1));

const KANJI_RE = /[㐀-䶿一-鿿豈-﫿々〆ヶ]/;
const GLOSS_TYPES = ["expl", "fig", "lit", "tm"];

// Furigana notation: {食|た}べる  ⇄  [{"t":"食","a":"た"},{"t":"べる"}]
function toNotation(parts) {
  return (parts || []).map((p) => (p.a ? `{${p.t}|${p.a}}` : p.t)).join("");
}
function fromNotation(str) {
  const parts = [];
  const re = /\{([^|{}]+)\|([^{}]*)\}/g;
  let last = 0, m;
  while ((m = re.exec(str))) {
    if (m.index > last) parts.push({ t: str.slice(last, m.index) });
    parts.push(m[2] ? { t: m[1], a: m[2] } : { t: m[1] });
    last = re.lastIndex;
  }
  if (last < str.length) parts.push({ t: str.slice(last) });
  return parts;
}
/** Best guess: strip the kana the spelling and reading share at both ends, annotate the middle. */
function autoFurigana(text, reading) {
  if (!KANJI_RE.test(text) || !reading) return [{ t: text }];
  let s = 0;
  while (s < text.length && s < reading.length && text[s] === reading[s] && !KANJI_RE.test(text[s])) s++;
  let e = 0;
  while (e < text.length - s && e < reading.length - s &&
         text[text.length - 1 - e] === reading[reading.length - 1 - e] && !KANJI_RE.test(text[text.length - 1 - e])) e++;
  const mid = text.slice(s, text.length - e), rmid = reading.slice(s, reading.length - e);
  const parts = [];
  if (s) parts.push({ t: text.slice(0, s) });
  parts.push(rmid ? { t: mid, a: rmid } : { t: mid });
  if (e) parts.push({ t: text.slice(text.length - e) });
  return parts;
}
function rubyPreview(parts) {
  return h("div", { class: "ruby" },
    (parts || []).map((p) => (p.a ? h("ruby", {}, p.t, h("rt", {}, p.a)) : p.t)));
}

// ------------------------------------------------------------------ app state

const KIND_LABEL = { letters: "letter", words: "word", sentences: "sentence" };
const BROWSE = ["letters", "words", "sentences"];
const HINTS = {
  letters: "A kanji or kana, a reading (にち, ひ) or an English meaning.",
  words: "Kanji, kana, an English meaning, or a word id.",
  sentences: "Japanese or English text, or a sentence id.",
};
const st = { tab: "letters", current: null, decks: null, entities: [] };

// ------------------------------------------------------------------ tabs, status

function setTab(tab) {
  st.tab = tab;
  document.querySelectorAll("#tabs button").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
  $("#browse").classList.toggle("hidden", !BROWSE.includes(tab));
  $("#decks-page").classList.toggle("hidden", tab !== "decks");
  $("#checks-page").classList.toggle("hidden", tab !== "checks");
  $("#changes-page").classList.toggle("hidden", tab !== "changes");
  if (BROWSE.includes(tab)) {
    $("#search").placeholder = `Search ${tab}…`;
    $("#search-hint").textContent = HINTS[tab];
    $("#new-btn").textContent = tab === "letters" ? "+ Letter" : "+ New";
    if (!st.current || st.current.kind !== tab) {
      $("#editor").replaceChildren(h("div", { class: "empty" }, "Search on the left, or press ", h("b", {}, "+ New"), "."));
      st.current = null;
    }
    runSearch();
  }
  if (tab === "decks") loadDecks();
  if (tab === "changes") loadChanges();
}

async function refreshStatus() {
  try {
    const s = await api("GET", "/api/status");
    const total = s.edits.letters + s.edits.words + s.edits.sentences;
    $("#changes-count").textContent = total || "";
    const el = $("#status");
    el.textContent = `Database v${s.version}` + (s.edits_changed_since_build ? " · unbuilt changes" : " · built");
    el.classList.toggle("dirty", s.edits_changed_since_build);
  } catch (e) { fail(e); }
}

// ------------------------------------------------------------------ search list

const runSearch = debounce(async () => {
  const kind = st.tab;
  if (!BROWSE.includes(kind)) return;
  try {
    const items = await api("GET", `/api/search?kind=${kind}&q=${encodeURIComponent($("#search").value)}`);
    if (kind !== st.tab) return;
    $("#results").replaceChildren(...items.map((it) => resultItem(kind, it)));
    if (!items.length) $("#results").append(h("li", { class: "sub" }, "Nothing found."));
  } catch (e) { fail(e); }
}, 200);

function resultItem(kind, it, extra) {
  const main = kind === "letters" ? it.key : kind === "words" ? (it.kanji || it.kana) : it.sentence;
  const sub = kind === "words" && it.kanji ? `${it.kana} · ${it.gloss}` : it.gloss;
  const li = h("li", { onclick: () => openItem(kind, it.key), "data-key": it.key },
    h("span", { class: "main" }, main),
    h("span", { class: "sub" }, sub || ""),
    it.edited ? h("span", { class: `badge ${it.edited}` }, it.edited) : null,
    extra || null);
  if (st.current && st.current.kind === kind && st.current.key === it.key) li.classList.add("sel");
  return li;
}

// ------------------------------------------------------------------ open / save items

async function openItem(kind, key) {
  if (st.tab !== kind) setTab(kind);
  try {
    const item = await api("GET", `/api/${kind}/${encodeURIComponent(key)}`);
    st.current = item;
    history.replaceState(null, "", `#${kind}/${encodeURIComponent(key)}`);
    renderEditor(item);
    document.querySelectorAll("#results li").forEach((li) => li.classList.toggle("sel", li.dataset.key === key));
  } catch (e) { fail(e); }
}

async function saveItem(kind, key, record, errorBox) {
  try {
    const item = await api("PUT", `/api/${kind}/${encodeURIComponent(key)}`, { record });
    st.current = item;
    renderEditor(item);
    toast(`Saved ${KIND_LABEL[kind]} ${key}`);
    refreshStatus(); runSearch();
  } catch (e) {
    if (e.details) {
      errorBox.replaceChildren(h("b", {}, e.error), h("ul", {}, e.details.map((d) => h("li", {}, d))));
      errorBox.classList.remove("hidden");
      errorBox.scrollIntoView({ behavior: "smooth", block: "center" });
    } else fail(e);
  }
}

async function itemAction(kind, key, action) {
  try {
    const item = action === "delete"
      ? await api("DELETE", `/api/${kind}/${encodeURIComponent(key)}`)
      : await api("POST", `/api/${kind}/${encodeURIComponent(key)}/revert`);
    st.current = item;
    renderEditor(item);
    toast(action === "delete" ? "Deleted" : "Reverted to the original");
    refreshStatus(); runSearch();
  } catch (e) { fail(e); }
}

async function newItem() {
  const kind = st.tab;
  if (kind === "letters") {
    const ch = (prompt("Which character? (one kanji or kana)") || "").trim();
    if ([...ch].length !== 1) return ch && toast("Enter exactly one character", true);
    return openItem("letters", ch);
  }
  try {
    const { key } = await api("POST", `/api/${kind}/new`);
    const item = { kind, key, record: null, base: null, state: null, links: {} };
    st.current = item;
    renderEditor(item);
  } catch (e) { fail(e); }
}

const TEMPLATES = {
  letters: () => ({ kind: "kanji", strokes: [], meanings: [], on: [], kun: [], frequency: null, variant_family: null,
                    decks: [], radicals: [], examples: [] }),
  words: () => ({ kanji: [], kana: [newKana()], senses: [newSense()], furigana: [], decks: [] }),
  sentences: () => ({ sentence: "", translation: "", score: 0, furigana: [] }),
};
const newKanji = () => ({ reading: "", priority: null, tags: [], info: [] });
const newKana = () => ({ reading: "", priority: null, no_kanji: false, restrict_to: [], tags: [], info: [] });
const newSense = () => ({ glosses: [], pos: [], kanji_only: [], kana_only: [], xref: [], antonym: [], field: [],
                          misc: [], dialect: [], info: [], examples: [] });

// ------------------------------------------------------------------ editor frame

function renderEditor(item) {
  const { kind, key, state } = item;
  const isNew = !item.record && !item.base;
  const draft = structuredClone(item.record || TEMPLATES[kind]());
  const errorBox = h("div", { class: "errors hidden" });

  const title = kind === "letters" ? key
    : kind === "words" ? (draft.kanji[0]?.reading || draft.kana[0]?.reading || "New word")
    : "Sentence";
  const head = h("div", { class: "ed-head" },
    h("div", { class: "ed-title" }, title),
    h("div", {},
      h("div", { class: "ed-sub" }, `${KIND_LABEL[kind]} ${key}`, isNew ? " · not saved yet" : ""),
      state ? h("span", { class: `badge ${state}` }, state) : null),
    h("div", { class: "ed-actions" },
      state && state !== "new" ? h("button", { onclick: () => itemAction(kind, key, "revert") }, "Revert to original") : null,
      item.record ? h("button", { class: "danger", onclick: () => confirm(`Delete ${KIND_LABEL[kind]} ${key}?`) && itemAction(kind, key, "delete") }, "Delete") : null,
      state !== "deleted" ? h("button", { class: "primary", onclick: () => saveItem(kind, key, collect(), errorBox) }, "Save") : null));

  const editor = $("#editor");
  if (state === "deleted") {
    editor.replaceChildren(head, h("p", {}, "This item is deleted in your edits. Revert to bring the original back."),
      h("pre", { class: "json" }, JSON.stringify(item.base, null, 2)));
    return;
  }

  let collect;
  const body = h("div");
  if (kind === "letters") collect = letterEditor(body, draft, key);
  else if (kind === "words") collect = wordEditor(body, draft, item);
  else collect = sentenceEditor(body, draft, item);

  const extras = [];
  if (item.base && state === "modified") {
    extras.push(h("details", { class: "section" }, h("summary", {}, "Show the original"),
      h("pre", { class: "json" }, JSON.stringify(item.base, null, 2))));
  }
  editor.replaceChildren(head, errorBox, body, ...extras);
}

// ------------------------------------------------------------------ letter editor

function field(label, input, note) {
  return h("label", { class: "field" }, h("span", {}, label), input, note ? h("small", {}, note) : null);
}

function strokePreview(paths) {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 109 109");
  svg.classList.add("stroke-preview");
  const draw = (ps) => {
    svg.replaceChildren();
    for (const [x1, y1, x2, y2] of [[54.5, 0, 54.5, 109], [0, 54.5, 109, 54.5]]) {
      const l = document.createElementNS(svg.namespaceURI, "line");
      Object.entries({ x1, y1, x2, y2 }).forEach(([k, v]) => l.setAttribute(k, v));
      svg.append(l);
    }
    ps.forEach((d, i) => {
      const p = document.createElementNS(svg.namespaceURI, "path");
      p.setAttribute("d", d);
      svg.append(p);
      const m = d.match(/^[Mm]\s*([-\d.]+)[,\s]+([-\d.]+)/);
      if (m) {
        const t = document.createElementNS(svg.namespaceURI, "text");
        t.setAttribute("x", +m[1] + 1.5); t.setAttribute("y", +m[2] - 1.5);
        t.textContent = i + 1;
        svg.append(t);
      }
    });
  };
  draw(paths);
  return { svg, draw };
}

function deckChips(known, selected) {
  const sel = new Set(selected);
  const groups = { n: "JLPT", g: "School grade", w: "Other lists", o: "Other lists" };
  const byGroup = {};
  [...known].sort(deckSort).forEach((d) => (byGroup[groups[d[0]] || "Other"] ||= []).push(d));
  const wrap = h("div");
  for (const [g, decks] of Object.entries(byGroup)) {
    wrap.append(h("div", { class: "chip-group" }, h("b", {}, g),
      h("div", { class: "chips" }, decks.map((d) => {
        const c = h("span", { class: "chip" + (sel.has(d) ? " on" : "") }, d);
        c.onclick = () => { sel.has(d) ? sel.delete(d) : sel.add(d); c.classList.toggle("on"); };
        return c;
      }))));
  }
  return { el: wrap, value: () => [...known].sort(deckSort).filter((d) => sel.has(d)) };
}

function letterEditor(body, d, char) {
  const kindSel = h("select", {}, h("option", { value: "kanji" }, "Kanji"), h("option", { value: "kana" }, "Kana"));
  kindSel.value = d.kind;
  const meanings = h("textarea", { rows: 4 }, (d.meanings || []).join("\n"));
  const on = h("input", { value: (d.on || []).join(", "), lang: "ja" });
  const kun = h("input", { value: (d.kun || []).join(", "), lang: "ja" });
  const freq = h("input", { type: "number", value: d.frequency ?? "" });
  const variant = h("input", { value: d.variant_family || "", lang: "ja" });
  const decks = deckChips(st.decks.known_letter_decks, d.decks || []);
  const radicals = h("textarea", { rows: 3, class: "code" }, (d.radicals || []).map((r) => `${r.radical} ${r.start} ${r.count}`).join("\n"));
  const examples = h("textarea", { rows: 4 }, (d.examples || []).map((e) => `${e.word_id} ${e.kanji || "-"} ${e.kana}`).join("\n"));
  const strokes = h("textarea", { rows: 8, class: "code" }, (d.strokes || []).join("\n"));
  const preview = strokePreview(d.strokes || []);
  strokes.oninput = () => preview.draw(lines(strokes.value));

  const kanjiOnly = h("div", {},
    h("div", { class: "grid" },
      field("Meanings (one per line, first is main)", meanings),
      h("div", { class: "field" },
        field("On readings (comma separated)", on, "Katakana, e.g. ニチ, ジツ"),
        field("Kun readings", kun, "Hiragana; use - and . like the original: ひ, -び, -か"))),
    h("div", { class: "grid", style: "margin-top:12px" },
      field("Frequency rank", freq, "1 = most common; empty if unknown"),
      field("Variant family", variant, "All variant forms, e.g. 続續賡")),
    h("div", { class: "section" }, h("h4", {}, "Decks"), decks.el),
    h("div", { class: "section" }, h("h4", {}, "Radicals"),
      field("radical start count (one per line)", radicals, "start = index of its first stroke (0-based), count = its number of strokes")));
  const toggleKind = () => kanjiOnly.classList.toggle("hidden", kindSel.value !== "kanji");
  kindSel.onchange = toggleKind;
  toggleKind();

  body.append(
    h("div", { class: "grid" }, field("Type", kindSel)),
    kanjiOnly,
    h("div", { class: "section" }, h("h4", {}, "Strokes"),
      h("div", { class: "strokes-wrap" }, preview.svg,
        h("div", { style: "flex:1;min-width:260px" },
          field("SVG path per stroke, in order (KanjiVG format, 109×109 box)", strokes,
            "Copy them from the kanji's file on kanjivg.tagaini.net / github.com/KanjiVG/kanjivg")))),
    h("div", { class: "section" }, h("h4", {}, "Example words"),
      field("word_id kanji kana (one per line, - when there's no kanji; the app shows the first 5)", examples)));

  return () => {
    const rec = { kind: kindSel.value, strokes: lines(strokes.value) };
    if (rec.kind === "kanji") {
      Object.assign(rec, {
        meanings: lines(meanings.value), on: list(on.value), kun: list(kun.value),
        frequency: freq.value === "" ? null : parseInt(freq.value, 10),
        variant_family: variant.value.trim() || null, decks: decks.value(),
        radicals: lines(radicals.value).map((l) => {
          const [radical, start, count] = l.split(/\s+/);
          return { radical, start: parseInt(start, 10), count: parseInt(count, 10) };
        }),
      });
    }
    rec.examples = lines(examples.value).map((l) => {
      const [id, kanji, kana] = l.split(/\s+/);
      return { word_id: parseInt(id, 10), kanji: kanji === "-" ? null : kanji, kana: kana || kanji };
    });
    return rec;
  };
}

// ------------------------------------------------------------------ word editor

const glossToLine = (g) => (typeof g === "string" ? g : `[${g.type}] ${g.text}`);
function lineToGloss(l) {
  const m = l.match(/^\[(\w+)\]\s*(.+)$/);
  return m && GLOSS_TYPES.includes(m[1]) ? { text: m[2], type: m[1] } : l;
}

function wordEditor(body, d, item) {
  const rerender = () => { body.replaceChildren(); wordEditor(body, d, item); };
  const bind = (obj, key, transform = (v) => v) => (e) => { obj[key] = transform(e.target.value); };
  const num = (v) => (v === "" ? null : parseInt(v, 10));

  // spellings
  const kanjiRows = d.kanji.map((k, i) => h("div", { class: "row" },
    h("input", { class: "grow", value: k.reading, lang: "ja", placeholder: "食べる", oninput: bind(k, "reading") }),
    h("input", { class: "w80", type: "number", value: k.priority ?? "", placeholder: "rank", title: "Frequency rank (lower = more common)", oninput: bind(k, "priority", num) }),
    h("input", { class: "w140", value: k.tags.join(", "), placeholder: "tags", title: "Priority tags, e.g. ichi1, news2", oninput: bind(k, "tags", list) }),
    h("button", { class: "small", onclick: () => { d.kanji.splice(i, 1); rerender(); } }, "✕")));
  const kanaRows = d.kana.map((k, i) => h("div", { class: "row" },
    h("input", { class: "grow", value: k.reading, lang: "ja", placeholder: "たべる", oninput: bind(k, "reading") }),
    h("input", { class: "w80", type: "number", value: k.priority ?? "", placeholder: "rank", oninput: bind(k, "priority", num) }),
    h("input", { class: "w140", value: k.tags.join(", "), placeholder: "tags", oninput: bind(k, "tags", list) }),
    h("input", { class: "w140", value: k.restrict_to.join(", "), placeholder: "only for…", title: "Only valid for these kanji spellings", oninput: bind(k, "restrict_to", list) }),
    h("label", { title: "Reading isn't a true reading of the kanji" },
      h("input", { type: "checkbox", checked: k.no_kanji, onchange: (e) => { k.no_kanji = e.target.checked; } }), " no kanji"),
    h("button", { class: "small", onclick: () => { d.kana.splice(i, 1); rerender(); } }, "✕")));

  // senses
  const senseCards = d.senses.map((s, i) => {
    const more = [["field", "Field"], ["misc", "Misc"], ["dialect", "Dialect"], ["info", "Notes"],
                  ["kanji_only", "Only for kanji"], ["kana_only", "Only for kana"], ["xref", "See also"], ["antonym", "Antonyms"]];
    return h("div", { class: "card" },
      h("div", { class: "card-head" }, `Meaning ${i + 1}`, h("span", { class: "spacer" }),
        i > 0 ? h("button", { class: "small", onclick: () => { d.senses.splice(i - 1, 0, d.senses.splice(i, 1)[0]); rerender(); } }, "↑") : null,
        i < d.senses.length - 1 ? h("button", { class: "small", onclick: () => { d.senses.splice(i + 1, 0, d.senses.splice(i, 1)[0]); rerender(); } }, "↓") : null,
        h("button", { class: "small", onclick: () => { d.senses.splice(i, 1); rerender(); } }, "✕")),
      h("div", { class: "grid" },
        field("Glosses (one per line)", h("textarea", { rows: 3, oninput: (e) => { s.glosses = lines(e.target.value).map(lineToGloss); } },
          s.glosses.map(glossToLine).join("\n")), "Optional type prefix: [lit] [fig] [expl] [tm]"),
        field("Part of speech codes", h("input", { value: s.pos.join(", "), list: "pos-list", oninput: bind(s, "pos", list) }),
          s.pos.map((p) => posName(p)).join(" · ") || "e.g. v1, vt, n, adj-i")),
      h("details", {}, h("summary", {}, "More (fields, notes, restrictions, example sentences)"),
        h("div", { class: "grid" },
          more.map(([key, label]) => field(label, h("input", { value: s[key].join(", "), oninput: bind(s, key, list) }))),
          field("Example sentences: sentence_id reading (one per line)",
            h("textarea", { rows: 3, class: "code", oninput: (e) => {
              s.examples = lines(e.target.value).map((l) => { const [id, r] = l.split(/\s+/); return { sentence_id: parseInt(id, 10), reading: r || "" }; });
            } }, s.examples.map((x) => `${x.sentence_id} ${x.reading}`).join("\n")),
            h("span", { class: "links" }, s.examples.map((x) => h("a", { onclick: () => openItem("sentences", String(x.sentence_id)) }, x.sentence_id)))))));
  });

  // furigana
  const pairs = () => d.kanji.flatMap((k) => d.kana
    .filter((a) => !a.no_kanji && (!a.restrict_to.length || a.restrict_to.includes(k.reading)))
    .map((a) => [k.reading, a.reading]));
  const furiRows = d.furigana.map((f, i) => {
    const prev = h("span");
    const show = () => prev.replaceChildren(rubyPreview(f.parts));
    show();
    return h("div", { class: "row" },
      h("span", { class: "w140", lang: "ja" }, `${f.text} / ${f.reading}`),
      h("input", { class: "grow", value: toNotation(f.parts), lang: "ja", title: "{漢字|かな} marks a reading", oninput: (e) => { f.parts = fromNotation(e.target.value); show(); } }),
      prev,
      h("button", { class: "small", onclick: () => { d.furigana.splice(i, 1); rerender(); } }, "✕"));
  });
  const fillFurigana = () => {
    for (const [text, reading] of pairs()) {
      if (text && reading && !d.furigana.some((f) => f.text === text && f.reading === reading))
        d.furigana.push({ text, reading, parts: autoFurigana(text, reading) });
    }
    rerender();
  };

  // deck cards
  const deckRows = d.decks.map((c, i) => h("div", { class: "row" },
    h("select", { onchange: (e) => { c.deck = e.target.value; } },
      [...st.decks.known_word_decks].sort(deckSort).map((n) => h("option", { value: n }, n))),
    h("select", { onchange: (e) => { c.kanji = e.target.value || null; } }, h("option", { value: "" }, "(no kanji)"),
      d.kanji.map((k) => h("option", { value: k.reading }, k.reading))),
    h("select", { onchange: (e) => { c.kana = e.target.value; } }, d.kana.map((k) => h("option", { value: k.reading }, k.reading))),
    h("input", { class: "grow", value: c.definition || "", placeholder: "definition shown on the card", oninput: bind(c, "definition") }),
    h("button", { class: "small", onclick: () => { d.decks.splice(i, 1); rerender(); } }, "✕")));
  // selects need their values set after the options exist
  deckRows.forEach((row, i) => {
    const [deckSel, kanjiSel, kanaSel] = row.querySelectorAll("select");
    deckSel.value = d.decks[i].deck; kanjiSel.value = d.decks[i].kanji || ""; kanaSel.value = d.decks[i].kana;
  });
  const addCard = () => {
    const firstGloss = d.senses[0]?.glosses[0];
    d.decks.push({ deck: "n5", kanji: d.kanji[0]?.reading || null, kana: d.kana[0]?.reading || "",
                   definition: firstGloss ? (typeof firstGloss === "string" ? firstGloss : firstGloss.text) : "", priority: null });
    rerender();
  };

  // raw JSON
  const json = h("textarea", { rows: 14, class: "code" }, JSON.stringify(d, null, 2));
  const applyJson = () => {
    try { Object.assign(d, JSON.parse(json.value)); rerender(); toast("JSON applied — press Save to keep it"); }
    catch (e) { toast("Invalid JSON: " + e.message, true); }
  };

  const links = item.links?.letters?.length
    ? h("div", { class: "section links" }, h("h4", {}, "Shown as an example on"),
        item.links.letters.map((l) => h("a", { onclick: () => openItem("letters", l) }, l)))
    : null;

  body.append(
    h("div", { class: "section", style: "border:0;margin:0;padding:0" },
      h("h4", {}, "Kanji spellings", h("button", { class: "small", onclick: () => { d.kanji.push(newKanji()); rerender(); } }, "+ add")),
      kanjiRows.length ? kanjiRows : h("p", { class: "ed-sub" }, "None — a kana-only word.")),
    h("div", { class: "section" },
      h("h4", {}, "Kana readings", h("button", { class: "small", onclick: () => { d.kana.push(newKana()); rerender(); } }, "+ add")),
      kanaRows),
    h("div", { class: "section" },
      h("h4", {}, "Meanings", h("button", { class: "small", onclick: () => { d.senses.push(newSense()); rerender(); } }, "+ add")),
      senseCards),
    h("div", { class: "section" },
      h("h4", {}, "Furigana", h("button", { class: "small", onclick: fillFurigana, title: "Guess furigana for spellings that have none" }, "auto-fill missing")),
      furiRows.length ? furiRows : h("p", { class: "ed-sub" }, "Write {漢字|かな} for each kanji part, e.g. {食|た}べる.")),
    h("div", { class: "section" },
      h("h4", {}, "Decks", h("button", { class: "small", onclick: addCard }, "+ add to deck")),
      deckRows.length ? deckRows : h("p", { class: "ed-sub" }, "Not in any built-in deck.")),
    links,
    h("details", { class: "section" }, h("summary", {}, "Advanced: edit as JSON"),
      json, h("div", { class: "row", style: "margin-top:6px" }, h("button", { onclick: applyJson }, "Apply JSON"))));

  return () => structuredClone(d);
}

function posName(code) {
  const e = st.entities.find((x) => x.name === code);
  return e ? e.explanation : `${code} (unknown)`;
}

// ------------------------------------------------------------------ sentence editor

function sentenceEditor(body, d, item) {
  const sentence = h("textarea", { rows: 2, lang: "ja" }, d.sentence);
  const translation = h("textarea", { rows: 2 }, d.translation);
  const score = h("input", { type: "number", step: "0.1", value: d.score ?? 0 });
  const furi = h("input", { value: toNotation(d.furigana), lang: "ja", style: "width:100%" });
  const prev = h("div");
  const show = () => prev.replaceChildren(rubyPreview(fromNotation(furi.value)));
  furi.oninput = show;
  show();
  const plain = () => { furi.value = sentence.value.trim(); show(); };

  const users = item.links?.words || [];
  body.append(
    h("div", { class: "grid" },
      field("Japanese sentence", sentence),
      field("English translation", translation)),
    h("div", { class: "grid", style: "margin-top:12px" },
      field("Score", score, "Search lists lower scores first")),
    h("div", { class: "section" },
      h("h4", {}, "Furigana", h("button", { class: "small", onclick: plain }, "reset from sentence")),
      field("Sentence with {漢字|かな} readings", furi, "e.g. {何|なん}と{言|い}ったら…"),
      prev),
    users.length ? h("div", { class: "section" }, h("h4", {}, "Used as an example by"),
      h("ul", { class: "results" }, users.map((w) => resultItem("words", w)))) : null);

  return () => {
    const parts = fromNotation(furi.value.trim());
    return {
      sentence: sentence.value.trim(), translation: translation.value.trim(),
      score: parseFloat(score.value) || 0,
      furigana: parts.length ? parts : [{ t: sentence.value.trim() }],
    };
  };
}

// ------------------------------------------------------------------ decks page

let currentDeck = null;

async function loadDecks() {
  try {
    st.decks = await api("GET", "/api/decks");
    const render = (kind, decks, target) => $(target).replaceChildren(...decks.sort((a, b) => deckSort(a.name, b.name)).map((dk) =>
      h("li", { class: currentDeck && currentDeck.kind === kind && currentDeck.name === dk.name ? "sel" : "",
                onclick: () => showDeck(kind, dk.name) }, dk.name, h("span", {}, dk.count))));
    render("letters", st.decks.letters, "#letter-decks");
    render("words", st.decks.words, "#word-decks");
    if (currentDeck) showDeck(currentDeck.kind, currentDeck.name);
  } catch (e) { fail(e); }
}

async function showDeck(kind, name) {
  currentDeck = { kind, name };
  document.querySelectorAll(".deck-list li").forEach((li) => li.classList.remove("sel"));
  try {
    const members = await api("GET", `/api/deck/${kind}/${encodeURIComponent(name)}`);
    $("#deck-title").textContent = `${kind === "letters" ? "Kanji" : "Word"} deck ${name} · ${members.length}`;
    $("#deck-add-row").classList.remove("hidden");
    $("#deck-add-input").placeholder = kind === "letters" ? "Kanji to add, e.g. 日" : "Word id to add (see Words tab)";
    $("#deck-members").replaceChildren(...members.map((m) => resultItem(kind, m,
      h("button", { class: "small", onclick: (e) => { e.stopPropagation(); changeDeck(kind, m.key, name, false); } }, "remove"))));
  } catch (e) { fail(e); }
}

async function changeDeck(kind, key, deck, add) {
  try {
    const item = await api("GET", `/api/${kind}/${encodeURIComponent(key)}`);
    if (!item.record) return toast(`${KIND_LABEL[kind]} ${key} doesn't exist`, true);
    const rec = item.record;
    if (kind === "letters") {
      if (rec.kind !== "kanji") return toast("Only kanji can be in kanji decks", true);
      rec.decks = add ? [...new Set([...rec.decks, deck])] : rec.decks.filter((d) => d !== deck);
    } else if (add) {
      if (rec.decks.some((c) => c.deck === deck)) return toast("Already in this deck");
      const g = rec.senses[0]?.glosses[0];
      rec.decks.push({ deck, kanji: rec.kanji[0]?.reading || null, kana: rec.kana[0].reading,
                       definition: g ? (typeof g === "string" ? g : g.text) : "", priority: null });
    } else {
      rec.decks = rec.decks.filter((c) => c.deck !== deck);
    }
    await api("PUT", `/api/${kind}/${encodeURIComponent(key)}`, { record: rec });
    toast(add ? `Added ${key} to ${deck}` : `Removed ${key} from ${deck}`);
    refreshStatus(); loadDecks();
  } catch (e) { e.details ? toast(e.details.join(" · "), true) : fail(e); }
}

// ------------------------------------------------------------------ checks page

async function runChecks() {
  const out = $("#checks-out");
  out.replaceChildren(h("p", { class: "hint" }, "Checking the whole dictionary…"));
  try {
    const results = await api("GET", "/api/checks");
    const order = { error: 0, warning: 1, info: 2 };
    results.sort((a, b) => (b.count > 0) - (a.count > 0) || order[a.severity] - order[b.severity]);
    out.replaceChildren(...results.map((c) => h("details", { class: "check" + (c.count ? "" : " zero") },
      h("summary", {}, h("span", { class: `sev ${c.severity}` }, c.severity), c.title, h("span", { class: "n" }, c.count)),
      h("div", { class: "check-body" },
        c.explain ? h("p", {}, c.explain) : null,
        c.fixable && c.count ? h("div", { class: "row" },
          h("button", { class: "primary", onclick: () => fix(c.id) }, `${c.fix_label} (all ${c.count})`)) : null,
        h("ul", { class: "results" }, c.items.map((it) => h("li", { onclick: () => openItem(it.kind, it.key) },
          h("span", { class: "main" }, it.label), h("span", { class: "sub" }, `${KIND_LABEL[it.kind]} ${it.key}`),
          c.fixable ? h("button", { class: "small", onclick: (e) => { e.stopPropagation(); fix(c.id, it.kind, it.key); } }, "fix") : null))),
        c.count > c.items.length ? h("p", { class: "hint" }, `Showing the first ${c.items.length}.`) : null))));
  } catch (e) { fail(e); }
}

async function fix(check, kind, key) {
  try {
    const r = await api("POST", "/api/fix", { check, kind, key });
    toast(`Fixed ${r.fixed} item(s); saved as edits`);
    refreshStatus(); runChecks();
  } catch (e) { fail(e); }
}

// ------------------------------------------------------------------ changes page

async function loadChanges() {
  try {
    const items = await api("GET", "/api/changes");
    $("#changes-list").replaceChildren(...(items.length ? items.map((c) => h("li", { onclick: () => openItem(c.kind, c.key) },
      h("span", { class: `badge ${c.state}` }, c.state),
      h("span", { class: "main" }, c.label),
      h("span", { class: "sub" }, `${KIND_LABEL[c.kind]} ${c.key}`),
      h("button", { class: "small", onclick: async (e) => {
        e.stopPropagation();
        if (!confirm(`Undo your change to ${c.label}?`)) return;
        await itemAction(c.kind, c.key, "revert");
        setTab("changes");
      } }, "undo"))) : [h("li", { class: "sub" }, "No changes yet.")]));
  } catch (e) { fail(e); }
}

// ------------------------------------------------------------------ build

async function build() {
  const btn = $("#build-btn");
  btn.disabled = true; btn.textContent = "Building…";
  try {
    const r = await api("POST", "/api/build");
    toast(`Built database v${r.version} (${r.size_mb} MB) → ${r.file}. Commit dictionary/edits, build-info.json and AppAssets.kt.`);
    refreshStatus();
  } catch (e) { fail(e); }
  finally { btn.disabled = false; btn.textContent = "Build for app"; }
}

// ------------------------------------------------------------------ start

document.querySelectorAll("#tabs button").forEach((b) => (b.onclick = () => setTab(b.dataset.tab)));
$("#search").addEventListener("input", runSearch);
$("#new-btn").onclick = newItem;
$("#build-btn").onclick = build;
$("#run-checks").onclick = runChecks;
$("#reload-btn").onclick = async () => {
  try { await api("POST", "/api/reload"); toast("Reloaded edits from files"); refreshStatus(); loadChanges(); }
  catch (e) { fail(e); }
};
$("#deck-add-btn").onclick = () => {
  const v = $("#deck-add-input").value.trim();
  if (v && currentDeck) changeDeck(currentDeck.kind, v, currentDeck.name, true);
};

(async () => {
  try {
    [st.decks, st.entities] = await Promise.all([api("GET", "/api/decks"), api("GET", "/api/entities")]);
    $("#pos-list").replaceChildren(...st.entities.map((e) => h("option", { value: e.name }, e.explanation)));
  } catch (e) { fail(e); }
  refreshStatus();
  // Deep links: #words/1358280, #letters/日, #checks
  const [hashTab, hashKey] = decodeURIComponent(location.hash.slice(1)).split("/");
  if (BROWSE.includes(hashTab) && hashKey) {
    setTab(hashTab);
    openItem(hashTab, hashKey);
  } else {
    setTab(["decks", "checks", "changes"].includes(hashTab) ? hashTab : "letters");
  }
})();
