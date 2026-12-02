"""Builds preview_assets/icon-concepts.html: Nihonjo app-icon concepts in release/beta/alpha/monochrome.

Run from the repo root:  python -I preview_assets/make_icon_concepts.py
Every concept is one SVG <symbol> in a 1024x1024 full-bleed canvas (the visible area of an
Android adaptive icon). Colours come from CSS custom properties, so the same drawing renders
in every build channel. Kanji/kana strokes are the KanjiVG paths in the app's dictionary.
"""
import glob
import math
import sqlite3

# Whichever database version is bundled (the file name carries the version).
DB = sorted(glob.glob("core/src/commonMain/composeResources/files/nihonjo-data-base-v*.sql"))[-1]
_db = sqlite3.connect(f"file:{DB}?mode=ro", uri=True)
G = {ch: [r[0] for r in _db.execute(
        "select stroke_path from character_stroke where character=? order by stroke_number", (ch,))]
     for ch in "日本字あ語書"}


# ---------- helpers ----------

def glyph(ch, cx, cy, size, sw, style, only=None, extra=""):
    """KanjiVG strokes (109x109 space) centred at (cx, cy), `size` px wide."""
    s = size / 109
    paths = []
    for i, d in enumerate(G[ch]):
        if only is not None and i not in only:
            continue
        paths.append(f'<path d="{d}"/>')
    return (f'<g transform="translate({cx} {cy}) scale({s:.4f}) translate(-54.5 -54.5)" '
            f'fill="none" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" style="{style}" {extra}>'
            + "".join(paths) + "</g>")


def stroke_path(d_index_list, ch):
    return [G[ch][i] for i in d_index_list]


def tapered(points, widths):
    """Filled outline around a centre line, with a width per point and round ends."""
    left, right = [], []
    n = len(points)
    for i, (x, y) in enumerate(points):
        x0, y0 = points[max(i - 1, 0)]
        x1, y1 = points[min(i + 1, n - 1)]
        dx, dy = x1 - x0, y1 - y0
        ln = math.hypot(dx, dy) or 1
        nx, ny = -dy / ln, dx / ln
        w = widths[i] / 2
        left.append((x + nx * w, y + ny * w))
        right.append((x - nx * w, y - ny * w))

    def cap(center, w, a_from, steps=12):
        cx, cy = center
        return [(cx + math.cos(a_from - math.pi * k / steps) * w, cy + math.sin(a_from - math.pi * k / steps) * w)
                for k in range(1, steps)]

    (ex, ey), (px, py) = points[-1], points[-2]
    end_dir = math.atan2(ey - py, ex - px)
    (sx, sy), (qx, qy) = points[0], points[1]
    start_dir = math.atan2(qy - sy, qx - sx)
    # left edge sits at direction+90deg (y points down), right edge at direction-90deg
    pts = (left + cap(points[-1], widths[-1] / 2, end_dir + math.pi / 2)
           + right[::-1] + cap(points[0], widths[0] / 2, start_dir - math.pi / 2))
    return "M" + " L".join(f"{x:.1f},{y:.1f}" for x, y in pts) + " Z"


def quad(p0, p1, p2, n=64):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0],
             (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1])
            for t in (i / (n - 1) for i in range(n))]


def star(cx, cy, r, style):
    k = r * 0.16
    return (f'<path style="{style}" d="M{cx},{cy - r} Q{cx + k:.1f},{cy - k:.1f} {cx + r},{cy} '
            f'Q{cx + k:.1f},{cy + k:.1f} {cx},{cy + r} Q{cx - k:.1f},{cy + k:.1f} {cx - r},{cy} '
            f'Q{cx - k:.1f},{cy - k:.1f} {cx},{cy - r} Z"/>')


BG = '<rect width="1024" height="1024" style="fill:var(--bg)"/>'
INK = "stroke:var(--ink)"
ACC = "stroke:var(--acc)"
POP = "stroke:var(--pop)"

# ---------- concepts ----------

concepts = []

# 0. Current icon, for comparison (Android drawable, cropped to the visible 72dp)
cur_star = "M741.8,255.2 Q752.04,308.96 805.8,319.2 Q752.04,329.44 741.8,383.2 Q731.56,329.44 677.8,319.2 Q731.56,308.96 741.8,255.2 Z"
concepts.append(dict(
    id="current", name="Current", jp="現在",
    pitch="The rose ring with 日, and the Arkhime star in the gap. Shown here so every concept can be compared with it.",
    good=["Already in the app", "Clear family link to Arkhime"],
    watch=["日 drawn as a box reads as a generic symbol at small sizes", "Ring-and-star is Arkhime's shape, so the two apps look alike"],
    viewbox="170.67 170.67 682.67 682.67",
    body=f'''<rect x="0" y="0" width="1024" height="1024" style="fill:var(--bg)"/>
<g transform="translate(512 512) scale(0.8) translate(-512 -512)">
<path d="M793.9,409.4 A300,300 0,1 1,662,252.2" fill="none" style="stroke:var(--acc)" stroke-width="72" stroke-linecap="round"/>
<g fill="none" style="{INK}" stroke-width="44" stroke-linecap="square"><path d="M427,362 L427,662"/><path d="M427,362 L597,362 L597,662"/><path d="M427,512 L597,512"/><path d="M427,662 L597,662"/></g>
<path style="fill:var(--star)" d="{cur_star}"/></g>'''))

# 1. Ensō: brush circle, real 日
pts, ws = [], []
a0, a1 = math.radians(-32), math.radians(-32 + 312)
N = 90
for i in range(N):
    t = i / (N - 1)
    a = a0 + (a1 - a0) * t
    pts.append((512 + 318 * math.cos(a), 512 + 318 * math.sin(a)))
    ws.append(92 * (0.75 + 0.35 * math.sin(math.pi * min(t * 1.4, 1))) * (1 - 0.82 * t ** 3))
enso = tapered(pts, ws)
sa = math.radians(-58)
concepts.append(dict(
    id="enso", name="Ensō", jp="円相",
    pitch="A zen brush circle (ensō) painted in one stroke, around a properly written 日. The brush taper says \"handwriting\" before you read anything.",
    good=["Grows naturally out of the current ring", "Brush taper is unique to Nihonjo, not Arkhime's clean ring", "日 = the first character of 日本 (Nihon)"],
    watch=["Brush detail fades below 32px; the circle still carries it"],
    body=f'''{BG}<path d="{enso}" style="fill:var(--acc)"/>
{glyph("日", 512, 520, 430, 8.5, INK)}
{star(512 + 318 * math.cos(sa) + 40, 512 + 318 * math.sin(sa) - 10, 46, "fill:var(--star)")}'''))

# 2. Last stroke: 日 with the final stroke in the accent and a pen dot
concepts.append(dict(
    id="laststroke", name="Last stroke", jp="最後の一画",
    pitch="A big, bold 日 where the final stroke is written in the accent colour, as if it has just been drawn. It shows exactly what the app does: stroke-order practice.",
    good=["Reads as a kanji even at 24px", "Very simple, very bold", "The accent stroke changes per channel, so builds are easy to tell apart"],
    watch=["Close to a plain 日 glyph; relies on the colour split to feel designed"],
    body=f'''{BG}
{glyph("日", 512, 512, 680, 11, INK, only=[0, 1, 2])}
{glyph("日", 512, 512, 680, 11, POP, only=[3])}'''))

# 3. Tracing square: practice grid with ghost 字
concepts.append(dict(
    id="trace", name="Tracing square", jp="練習",
    pitch="The app's own writing board: a practice square with the dashed guide cross, a faint 字 to trace, and the strokes written so far. It's the screen you spend the most time on.",
    good=["Instantly says \"writing practice\"", "Grid gives a strong, recognisable silhouette", "字 means \"character\", the thing you learn"],
    watch=["The most detailed concept; the ghost and grid lines disappear at 24px", "Needs the bold strokes to carry it when small"],
    body=f'''{BG}
<rect x="150" y="150" width="724" height="724" rx="96" fill="none" style="stroke:var(--ink)" stroke-opacity="0.22" stroke-width="10"/>
<path d="M512 170V854M170 512H854" fill="none" style="stroke:var(--ink)" stroke-opacity="0.2" stroke-width="8" stroke-dasharray="26 22"/>
{glyph("字", 512, 518, 600, 7.5, INK, extra='stroke-opacity="0.16"')}
{glyph("字", 512, 518, 600, 10, INK, only=[0, 1, 2, 3])}
{glyph("字", 512, 518, 600, 10, POP, only=[4])}'''))

# 4. Hanko seal
concepts.append(dict(
    id="hanko", name="Hanko seal", jp="判子",
    pitch="A Japanese name seal (hanko) stamped at a slight angle, with 日本 carved out of it. Seals are how you sign your name in Japan, so it's a mark of mastery.",
    good=["Strongly Japanese without needing a landscape scene", "A solid colour block: the most visible concept on any wallpaper", "Two characters, 日本, read \"Nihon\", the start of Nihonjo"],
    watch=["Two kanji are small inside the seal at 24px; the seal shape still reads"],
    body=f'''{BG}
<g transform="rotate(-5 512 512)">
<rect x="212" y="212" width="600" height="600" rx="90" style="fill:var(--acc)"/>
<rect x="250" y="250" width="524" height="524" rx="62" fill="none" style="stroke:var(--bgs)" stroke-width="14"/>
{glyph("日", 512, 382, 280, 13, "stroke:var(--bgs)")}
{glyph("本", 512, 640, 280, 13, "stroke:var(--bgs)")}
</g>'''))

# 5. Dawn: sun over a brush horizon, the picture the kanji 旦 comes from
h1 = quad((190, 724), (512, 694), (834, 712), 80)
w1 = [14 + 84 * math.sin(math.pi * t) ** 0.55 * (1 - 0.4 * t) for t in (i / 79 for i in range(80))]
concepts.append(dict(
    id="dawn", name="Dawn", jp="旦",
    pitch="The sun above a brush-stroke horizon: exactly how the kanji 旦 (\"dawn\") is built, 日 (sun) over 一 (the horizon). 日 is also the first character of 日本. A new day of study.",
    good=["The simplest silhouette here; clear at every size", "Tells the origin story of kanji: pictures that became characters", "Calm, premium, no text to blur"],
    watch=["Less literal about writing practice than the stroke concepts", "Sun-over-line is a common sunrise motif; the brush taper is what makes it ours"],
    body=f'''{BG}
<circle cx="512" cy="420" r="196" style="fill:var(--acc)"/>
<path d="{tapered(h1, w1)}" style="fill:var(--ink)"/>'''))

# 6. Flashcards
concepts.append(dict(
    id="cards", name="Flashcards", jp="単語帳",
    pitch="Two study cards fanned out, the front one showing あ, with the star marking a card you've just learned. It's the spaced-repetition loop in one picture.",
    good=["Explains SRS and decks at a glance", "あ (the first kana) welcomes beginners", "Friendly and warm, less serious than a seal"],
    watch=["Card corners and tilt need care to stay crisp at small sizes"],
    body=f'''{BG}
<rect x="300" y="200" width="420" height="560" rx="56" transform="rotate(12 512 512)" style="fill:var(--acc)"/>
<rect x="282" y="232" width="420" height="560" rx="56" transform="rotate(-7 512 512)" style="fill:var(--ink)"/>
<g transform="rotate(-7 512 512)">{glyph("あ", 492, 512, 360, 10.5, "stroke:var(--bgs)")}</g>
{star(782, 232, 58, "fill:var(--pop)")}'''))

# 7. Big kana
concepts.append(dict(
    id="kana", name="Bold あ", jp="あ",
    pitch="One big, confident あ in cream on a bright gradient. The first letter everyone learns, and the most direct \"Japanese learning app\" signal there is.",
    good=["The brightest, most eye-catching option on a home screen", "Reads perfectly at every size", "Gradient background changes per channel"],
    watch=["Many kana apps use a single character; less ownable than the others"],
    body=f'''<rect width="1024" height="1024" style="fill:var(--acc)"/>
{glyph("あ", 512, 524, 700, 11, INK)}
{star(800, 222, 54, "fill:var(--ink)")}'''))

# 8. Brush N
n_pts1 = quad((330, 760), (322, 520), (336, 268), 50)
n_w1 = [96 - 30 * t for t in (i / 49 for i in range(50))]
n_pts2 = quad((352, 282), (520, 520), (676, 742), 60)
n_w2 = [70 + 30 * math.sin(math.pi * t) for t in (i / 59 for i in range(60))]
n_pts3 = quad((690, 760), (700, 500), (694, 236), 50)
n_w3 = [92 * (1 - 0.9 * t ** 2.2) for t in (i / 49 for i in range(50))]
concepts.append(dict(
    id="n", name="Brush N", jp="N",
    pitch="An N for Nihonjo painted in three brush strokes, the middle one in the accent colour, like the final stroke of a character being written.",
    good=["Brand-name monogram; works for the website and social too", "Latin letter is readable by everyone, before they know any kana", "Bold and simple at small sizes"],
    watch=["Loses the Japanese hint unless the brush style is clear"],
    body=f'''{BG}
<path d="{tapered(n_pts1, n_w1)}" style="fill:var(--ink)"/>
<path d="{tapered(n_pts2, n_w2)}" style="fill:var(--acc)"/>
<path d="{tapered(n_pts3, n_w3)}" style="fill:var(--ink)"/>'''))


# 9. Fuji: Mount Fuji in front, the sun behind it
def fuji_side(top, base, ctrl, n=40):
    return quad(top, ctrl, base, n)

# Concave slopes, like the real mountain: steep near the top, spreading at the base.
L = fuji_side((452, 430), (40, 1024), (330, 700))
R = fuji_side((572, 430), (984, 1024), (694, 700))
mountain = ("M" + " L".join(f"{x:.1f},{y:.1f}" for x, y in L)
            + " L" + " L".join(f"{x:.1f},{y:.1f}" for x, y in reversed(R)) + " Z")

def at_y(side, y):
    """Point on a slope at height y."""
    for (x0, y0), (x1, y1) in zip(side, side[1:]):
        if y0 <= y <= y1:
            t = (y - y0) / (y1 - y0)
            return x0 + (x1 - x0) * t
    return side[-1][0]

# Snow cap with the familiar ragged edge
snow_y = 560
lx, rx = at_y(L, snow_y), at_y(R, snow_y)
tips = [(lx, snow_y), (lx + 46, 612), (lx + 92, 566), (512 - 40, 630), (512, 578),
        (512 + 44, 634), (rx - 88, 570), (rx - 42, 616), (rx, snow_y)]
snow_side_l = [(x, y) for x, y in L if y <= snow_y]
snow_side_r = [(x, y) for x, y in R if y <= snow_y]
snow = ("M" + " L".join(f"{x:.1f},{y:.1f}" for x, y in snow_side_l)
        + " L" + " L".join(f"{x:.1f},{y:.1f}" for x, y in tips)
        + " L" + " L".join(f"{x:.1f},{y:.1f}" for x, y in reversed(snow_side_r)) + " Z")

concepts.append(dict(
    id="fuji", name="Fuji", jp="富士",
    pitch="Mount Fuji in front with the sun rising behind it. The best-known picture of Japan, in three flat shapes: sun, mountain, snow.",
    good=["Recognised by everyone, even before they know any Japanese", "Big flat shapes, so it stays clear down to 24px",
          "The sun is 日, the first character of 日本, and changes colour per channel"],
    watch=["Fuji is a popular motif for Japan-related apps, so it is less unique",
           "Says \"Japan\" more than \"writing practice\""],
    body=f'''{BG}
<circle cx="512" cy="430" r="250" style="fill:var(--acc)"/>
<path d="{mountain}" style="fill:var(--mtn);stroke:var(--bgs)" stroke-width="18" stroke-linejoin="round"/>
<path d="{snow}" style="fill:var(--ink)"/>'''))

# ---------- page ----------

def icon(cid, size, extra_cls=""):
    # The symbol carries its own viewBox; the outer box is always the full canvas.
    return (f'<svg class="ic {extra_cls}" viewBox="0 0 1024 1024" width="{size}" height="{size}" aria-hidden="true">'
            f'<use href="#c-{cid}"/></svg>')


symbols = "".join(f'<symbol id="c-{c["id"]}" viewBox="{c.get("viewbox", "0 0 1024 1024")}">{c["body"]}</symbol>'
                  for c in concepts)

CHANNELS = [("release", "Release", "com.arkhins.nihonjo"),
            ("beta", "Beta", "com.arkhins.nihonjo.beta"),
            ("alpha", "Alpha", "com.arkhins.nihonjo.alpha (debug)")]

cards = []
for i, c in enumerate(concepts):
    big = "".join(f'<figure class="ch ch-{k}">{icon(c["id"], 168, "sq")}<figcaption><b>{lbl}</b></figcaption></figure>'
                  for k, lbl, _ in CHANNELS)
    circles = "".join(f'<div class="ch-{k}">{icon(c["id"], 76, "circle")}</div>' for k, _, _ in CHANNELS)
    small = "".join(
        f'<div class="strip {bgc}">' + "".join(f'<span class="ch-{k}">{icon(c["id"], s, "sq")}</span>'
                                               for k, _, _ in CHANNELS for s in (48, 24)) + "</div>"
        for bgc in ("wall-dark", "wall-light"))
    mono = f'<div class="mono">{icon(c["id"], 76, "circle")}</div>'
    tag = "Now" if c["id"] == "current" else f"Concept {i}"
    cards.append(f'''
<article class="card" id="{c["id"]}">
  <header class="card-head">
    <div><p class="tag">{tag}</p><h2>{c["name"]} <span class="jp">{c["jp"]}</span></h2></div>
  </header>
  <p class="pitch">{c["pitch"]}</p>
  <div class="channels">{big}</div>
  <div class="contexts">
    <div><p class="ctx">Android circle mask</p><div class="row">{circles}</div></div>
    <div><p class="ctx">Themed (monochrome)</p><div class="row">{mono}</div></div>
    <div class="wide"><p class="ctx">Home screen sizes, 48px and 24px</p>{small}</div>
  </div>
  <div class="proscons">
    <div><p class="ctx">Works well</p><ul>{"".join(f"<li>{g}</li>" for g in c["good"])}</ul></div>
    <div><p class="ctx">Watch out</p><ul class="warn">{"".join(f"<li>{w}</li>" for w in c["watch"])}</ul></div>
  </div>
</article>''')

home = "".join(f'<a class="app ch-{{ch}}" href="#{c["id"]}">{icon(c["id"], 60, "sq")}<span>{c["name"]}</span></a>'
               for c in concepts)
homes = "".join(f'''<div class="phone"><p class="ctx">{lbl}</p><div class="screen">{home.replace("{ch}", k)}</div></div>'''
                for k, lbl, _ in CHANNELS)

html = f'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Nihonjo icon concepts</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Noto+Sans+JP:wght@400;700&family=Plus+Jakarta+Sans:wght@400;600;700;800&display=swap">
<style>
:root {{
  color-scheme: dark;
  --page: #000; --card: #0f0f11; --card-2: #18181b; --border: #26262b;
  --fg: #fff; --muted: #b4b4bb; --rose: #ff4f6d;
}}
* {{ box-sizing: border-box; }}
body {{ margin: 0; background: var(--page); color: var(--fg); font: 16px/1.6 "Plus Jakarta Sans", system-ui, sans-serif; -webkit-font-smoothing: antialiased; }}
.jp {{ font-family: "Noto Sans JP", sans-serif; color: var(--muted); font-weight: 400; font-size: .7em; margin-left: 6px; }}
.wrap {{ max-width: 1180px; margin: 0 auto; padding: 0 24px; }}

/* Build channels: same drawing, different colours (from app/src/main/res/drawable/drawable_icon_*). */
.ch-release {{ --bg: url(#bg-release); --bgs: #1c0e12; --acc: url(#acc-release); --pop: #ff5a6e; --ink: #fff2ef; --star: #fff2ef; --mtn: #4a2029; }}
.ch-beta    {{ --bg: url(#bg-beta);    --bgs: #1d1409; --acc: url(#acc-beta);    --pop: #ffc23d; --ink: #fff2ef; --star: #ffc23d; --mtn: #46301a; }}
.ch-alpha   {{ --bg: url(#bg-alpha);   --bgs: #0d1324; --acc: url(#acc-alpha);   --pop: #3cc8ff; --ink: #fff2ef; --star: #3cc8ff; --mtn: #1e2b4d; }}
/* Android 13 themed icon: one tint on a tonal background */
.mono {{ --bg: #3a3343; --bgs: #3a3343; --acc: #ecdcff; --pop: #ecdcff; --ink: #ecdcff; --star: #ecdcff; --mtn: #5a5168; }}

.ic {{ display: block; flex: none; }}
.ic.sq {{ border-radius: 22.5%; }}
.ic.circle {{ border-radius: 50%; }}

.hero {{ padding: 56px 0 28px; }}
.hero h1 {{ margin: 0 0 10px; font-size: clamp(34px, 5vw, 52px); line-height: 1.05; letter-spacing: -.03em; font-weight: 800; }}
.hero h1 b {{ color: var(--rose); }}
.hero p {{ margin: 0; max-width: 46rem; color: var(--muted); font-size: 17px; }}
.legend {{ display: flex; flex-wrap: wrap; gap: 10px; margin-top: 22px; }}
.legend span {{ display: inline-flex; align-items: center; gap: 8px; padding: 6px 12px; border-radius: 999px; background: var(--card-2); color: var(--muted); font-size: 13px; font-weight: 600; }}
.legend i {{ width: 10px; height: 10px; border-radius: 50%; }}

.toc {{ position: sticky; top: 0; z-index: 5; display: flex; gap: 6px; overflow-x: auto; padding: 12px 0; background: rgba(0,0,0,.82); backdrop-filter: blur(12px); border-bottom: 1px solid var(--border); }}
.toc a {{ display: flex; align-items: center; gap: 8px; flex: none; padding: 6px 12px 6px 6px; border-radius: 999px; background: var(--card); color: var(--muted); font-size: 13px; font-weight: 700; text-decoration: none; }}
.toc a:hover {{ color: var(--fg); background: var(--card-2); }}

.section-title {{ margin: 48px 0 6px; font-size: 26px; letter-spacing: -.02em; }}
.section-sub {{ margin: 0 0 20px; color: var(--muted); }}

.phones {{ display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }}
.phone .screen {{ display: grid; grid-template-columns: repeat(3, 1fr); gap: 18px 8px; padding: 22px 12px; border-radius: 28px; border: 1px solid var(--border);
  background: radial-gradient(120% 90% at 20% 0%, #3b2b52 0%, #14121c 55%, #0b0a10 100%); }}
.phone:nth-child(2) .screen {{ background: radial-gradient(120% 90% at 80% 0%, #6b8fb8 0%, #b9c9da 55%, #e9eef4 100%); }}
.phone:nth-child(2) .app span {{ color: #1b1d22; text-shadow: none; }}
.phone:nth-child(3) .screen {{ background: linear-gradient(160deg, #2d4a3e, #a3b18a 60%, #e8dcc2); }}
.app {{ display: flex; flex-direction: column; align-items: center; gap: 6px; text-decoration: none; }}
.app span {{ color: #fff; font-size: 11px; font-weight: 600; text-shadow: 0 1px 2px rgba(0,0,0,.6); text-align: center; line-height: 1.2; }}
.app .ic {{ box-shadow: 0 4px 14px rgba(0,0,0,.35); }}
.ctx {{ margin: 0 0 8px; color: var(--muted); font-size: 12px; font-weight: 700; letter-spacing: .06em; text-transform: uppercase; }}

.card {{ margin: 22px 0; padding: 28px; border-radius: 24px; background: var(--card); border: 1px solid var(--border); scroll-margin-top: 70px; }}
.card-head h2 {{ margin: 0; font-size: 28px; letter-spacing: -.02em; }}
.tag {{ margin: 0 0 2px; color: var(--rose); font-size: 13px; font-weight: 700; letter-spacing: .08em; text-transform: uppercase; }}
.pitch {{ margin: 8px 0 22px; max-width: 52rem; color: #d6d6db; }}
.channels {{ display: flex; flex-wrap: wrap; gap: 22px; }}
.channels figure {{ margin: 0; }}
.channels figcaption {{ margin-top: 8px; font-size: 14px; color: var(--muted); }}
.channels figcaption b {{ color: var(--fg); }}
.contexts {{ display: grid; grid-template-columns: auto auto 1fr; gap: 24px; align-items: start; margin-top: 24px; padding-top: 22px; border-top: 1px solid var(--border); }}
.row {{ display: flex; gap: 12px; }}
.strip {{ display: flex; flex-wrap: wrap; align-items: center; gap: 12px; padding: 12px 14px; border-radius: 14px; margin-bottom: 8px; }}
.wall-dark {{ background: #16141c; }}
.wall-light {{ background: #e9eef4; }}
.proscons {{ display: grid; grid-template-columns: 1fr 1fr; gap: 24px; margin-top: 18px; padding-top: 18px; border-top: 1px solid var(--border); }}
.proscons ul {{ margin: 0; padding-left: 18px; color: #d6d6db; font-size: 15px; }}
.proscons li {{ margin-bottom: 4px; }}
.proscons li::marker {{ color: #4ade80; }}
.proscons .warn li::marker {{ color: #ffc768; }}
footer {{ padding: 40px 0 64px; color: var(--muted); font-size: 14px; }}

@media (max-width: 900px) {{
  .phones {{ grid-template-columns: 1fr; }}
  .contexts {{ grid-template-columns: 1fr; }}
  .proscons {{ grid-template-columns: 1fr; }}
}}
@media (max-width: 560px) {{
  .card {{ padding: 20px 16px; }}
  .channels .ic {{ width: 96px; height: 96px; }}
}}
</style>
</head>
<body>
<svg width="0" height="0" style="position:absolute" aria-hidden="true">
  <defs>
    <radialGradient id="bg-release" gradientUnits="userSpaceOnUse" cx="512" cy="444" r="620"><stop offset="0" stop-color="#2C1519"/><stop offset="1" stop-color="#130A0D"/></radialGradient>
    <radialGradient id="bg-beta" gradientUnits="userSpaceOnUse" cx="512" cy="444" r="620"><stop offset="0" stop-color="#2E1F10"/><stop offset="1" stop-color="#140D07"/></radialGradient>
    <radialGradient id="bg-alpha" gradientUnits="userSpaceOnUse" cx="512" cy="444" r="620"><stop offset="0" stop-color="#141C33"/><stop offset="1" stop-color="#090D18"/></radialGradient>
    <linearGradient id="acc-release" gradientUnits="userSpaceOnUse" x1="150" y1="150" x2="874" y2="874"><stop offset="0" stop-color="#D7263D"/><stop offset="1" stop-color="#FF6B5B"/></linearGradient>
    <linearGradient id="acc-beta" gradientUnits="userSpaceOnUse" x1="150" y1="150" x2="874" y2="874"><stop offset="0" stop-color="#F25C05"/><stop offset="1" stop-color="#FFC23D"/></linearGradient>
    <linearGradient id="acc-alpha" gradientUnits="userSpaceOnUse" x1="150" y1="150" x2="874" y2="874"><stop offset="0" stop-color="#2563FF"/><stop offset="1" stop-color="#3CC8FF"/></linearGradient>
  </defs>
  {symbols}
</svg>

<div class="wrap">
  <header class="hero">
    <h1>Nihonjo <b>icon</b> concepts</h1>
    <p>{len(concepts) - 1} new directions next to the current icon. Each one is shown in all three build channels, as an Android circle, as the Android 13 themed icon and at real home-screen sizes on light and dark wallpapers. Characters use the real KanjiVG stroke paths from the app's dictionary.</p>
    <div class="legend">
      <span><i style="background:linear-gradient(135deg,#D7263D,#FF6B5B)"></i>Release: rose on wine</span>
      <span><i style="background:linear-gradient(135deg,#F25C05,#FFC23D)"></i>Beta: orange-gold on brown</span>
      <span><i style="background:linear-gradient(135deg,#2563FF,#3CC8FF)"></i>Alpha / debug: blue-cyan on navy</span>
    </div>
  </header>
</div>

<nav class="toc"><div class="wrap" style="display:flex;gap:6px">{"".join(f'<a class="ch-release" href="#{c["id"]}">{icon(c["id"], 26, "sq")}{c["name"]}</a>' for c in concepts)}</div></nav>

<main class="wrap">
  <h2 class="section-title">On a home screen</h2>
  <p class="section-sub">All concepts side by side at phone size, once per channel.</p>
  <div class="phones">{homes}</div>

  <h2 class="section-title">The concepts</h2>
  {"".join(cards)}
</main>

<footer class="wrap">Generated from the app's KanjiVG data. Tell me a concept number (and any changes) and I'll turn it into the Android adaptive icon, splash animation, and the desktop, iOS and website icons for all three channels.</footer>
</body>
</html>
'''

open("preview_assets/icon-concepts.html", "w", encoding="utf-8", newline="\n").write(html)
print("ok", len(concepts), "concepts", len(html) // 1024, "KB")
