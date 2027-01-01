"""
Builds the kanji book picture pack (app/src/debug/assets/kanji_book) from the owner's book scans in
../kanji-pictures/books: one picture per kanji, Kanji Look and Learn first and Kanji Pict-O-Graphix
where Look and Learn has none. Each picture is the drawing cut out of the book's panel; its story goes
in the index as text (from book_text_fixes.json, read by eye from the scans, or else by OCR), with the
book's bold words in **stars**. A kanji in neither book has no picture: the app shows its own.

Needs Pillow, numpy and winocr (Windows OCR). Usage: python build_book_pack.py [books folder] [pack folder]
"""
import asyncio
import csv
import json
import os
import re
import shutil
import sys
from pathlib import Path

import numpy as np
import winocr
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
BOOKS = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "kanji-pictures" / "books"
PACK = Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT / "app" / "src" / "debug" / "assets" / "kanji_book"

# Each panel's story as printed, read by eye from the scan: {"panel file": "English **bold**\nJapanese"}.
# The OCR text is used only for a panel missing here.
FIXES = ROOT / "scripts" / "data" / "book_text_fixes.json"
# Panels never used: filed under the wrong kanji (the printed kanji is another one), or cut so that
# little of the kanji's own panel is in them.
MISFILED = ROOT / "scripts" / "data" / "book_misfiled.json"
# Where to write every description with what may be wrong with it, for a look by eye (optional).
REVIEW = Path(os.environ["BOOK_REVIEW"]) if os.environ.get("BOOK_REVIEW") else None

LOOK_AND_LEARN = "Kanji Look and Learn"
PICT_O_GRAPHIX = "Kanji Pict-O-Graphix"
QUALITY = 82


def clean(gray: Image.Image) -> Image.Image:
    """The scan's grey paper made white and its ink black, so it sits on a white card. The paper's
    own brightness is measured around each pixel first, so a gutter's shadow goes but its ink stays."""
    # Measured on a quarter-size copy, 80 px across: wider than any black fill in a drawing.
    small = gray.resize((max(1, gray.width // 4), max(1, gray.height // 4)), Image.BILINEAR)
    paper = small.filter(ImageFilter.MaxFilter(21)).resize(gray.size, Image.BILINEAR).filter(ImageFilter.GaussianBlur(10))
    a = np.asarray(gray, dtype=np.float32) * 255.0 / np.maximum(np.asarray(paper, dtype=np.float32), 40)
    a = np.clip((a - 60) * 255.0 / (215 - 60), 0, 255)
    return Image.fromarray(a.astype(np.uint8), "L")


def runs(mask: np.ndarray) -> list[tuple[int, int]]:
    """The [start, end) runs where mask is true."""
    out, start = [], None
    for i, v in enumerate(mask):
        if v and start is None:
            start = i
        elif not v and start is not None:
            out.append((start, i))
            start = None
    if start is not None:
        out.append((start, len(mask)))
    return out


def longest_run(line: np.ndarray) -> int:
    """The longest run of ink along one row or column."""
    best = 0
    for start, end in runs(line):
        best = max(best, end - start)
    return best


def closed(line: np.ndarray, gap: int) -> np.ndarray:
    """The line with gaps of up to [gap] pixels filled: a scanned rule is often broken up."""
    out = line.copy()
    ends = runs(line)
    for (s1, e1), (s2, _) in zip(ends, ends[1:]):
        if s2 - e1 <= gap:
            out[e1:s2] = True
    return out


def erase_rules(a: np.ndarray, x0: int, x1: int, tall: float, wide: int) -> None:
    """Whites out the page's ruled lines between columns x0 and x1: straight runs of ink much
    longer than any letter (columns [tall] of the height, rows [wide] pixels)."""
    h = a.shape[0]
    ink = a[:, x0:x1] < 110
    for x in range(ink.shape[1]):
        for start, end in runs(ink[:, x]):
            if end - start >= tall * h:
                a[start:end, x0 + x] = 255
    ink = a[:, x0:x1] < 110
    for y in range(h):
        for start, end in runs(ink[y]):
            if end - start >= wide:
                a[y, x0 + start:x0 + end] = 255


def look_and_learn_parts(path: Path) -> tuple[Image.Image, Image.Image]:
    """The panel's picture alone, and its story (English then Japanese) as an image to read."""
    gray = clean(Image.open(path).convert("L"))
    a = np.array(gray)
    h, w = a.shape

    # The kanji's box: its right border is the darkest column near the left, a line the panel's
    # whole height. A drawing's stroke (a tree's trunk) may be nearly as tall but never as solid.
    solid = (a < 110).mean(axis=0)
    box = [x for x in range(int(w * 0.15), int(w * 0.32)) if solid[x] > 0.7]
    if box:
        best = max(solid[x] for x in box)
        edge = [x for x in box if solid[x] >= best - 0.05]
        box_right = max(x for x in box if x <= min(edge) + 6) + 1
    else:
        box_right = int(w * 0.23)

    # The page's shadow on the right edge: grey columns with little white in them.
    white = (a > 200).mean(axis=0)
    right = w
    while right > w * 0.7 and white[right - 1] < 0.55:
        right -= 1
    a[:, right:] = 255
    a[:, max(0, right - 3):] = 255  # the scan's cut edge
    # Ruled lines right of the box: only the long straight ones, never a drawing's stroke.
    erase_rules(a, box_right + 3, right, tall=0.8, wide=120)

    # The story: the book's grid puts it 358 px right of the kanji box's edge on every page. The
    # nearest clear gap to that line is where it starts (a picture may come close to it).
    ink = a < 110
    prior = box_right + 358
    empty = ink[8:h - 8].sum(axis=0) <= 1
    near = [(s_, e) for s_, e in runs(empty) if e - s_ >= 2 and prior - 40 <= e <= prior + 12]
    # A wide gap is the one between the picture and the story; a narrow one may be between letters.
    wide = [e for s_, e in near if e - s_ >= 8]
    text_start = max(wide) if wide else min((e for _, e in near), key=lambda e: abs(e - prior)) if near else prior
    text_start = max(0, text_start - 3)

    # In the story's column a rule fills much of a column (letters never do), even where the scan
    # broke it up or left it grey. Across, only long straight runs are rules.
    # A rule may lean by a pixel along its length, so each column is read with the next one.
    zone = a[:, text_start:right]
    dark = zone < 170
    lean = dark.copy()
    lean[:, :-1] |= dark[:, 1:]
    cols = [x for x in range(zone.shape[1]) if longest_run(closed(lean[:, x], 3)) >= 40]
    for x in cols:
        zone[:, max(0, x - 1):x + 3] = 255
    dark = zone < 170
    for y in range(zone.shape[0]):
        for start, end in runs(dark[y]):
            if end - start >= 40:
                zone[max(0, y - 1):y + 2, start:end] = 255
    # The panel's own top and bottom rules, in pieces, in its outer rows. Where ink there goes on
    # inward it is a letter the scan cut close to, and stays.
    dark = zone < 170
    inward_top = dark[6:9].any(axis=0)
    inward_bottom = dark[-9:-6].any(axis=0)
    inward_top = inward_top | np.roll(inward_top, 1) | np.roll(inward_top, -1)
    inward_bottom = inward_bottom | np.roll(inward_bottom, 1) | np.roll(inward_bottom, -1)
    zone[:6, ~inward_top] = 255
    zone[-6:, ~inward_bottom] = 255
    # The next panel's first line, where the scan takes some of it in: a block of ink on the bottom
    # edge, apart from the story above it.
    lines = runs((zone < 110).sum(axis=1) > 0)
    if len(lines) > 1 and lines[-1][1] >= zone.shape[0] - 1 and lines[-1][0] - lines[-2][1] >= 6:
        zone[lines[-1][0]:] = 255
    # What is left of a rule, broken into dashes or leaning across rows: a band of ink no more than
    # 2 px deep in any column. Every line of text, even the furigana, is at least 7 px deep somewhere.
    ink_rows = zone < 110
    for top, bottom in runs(ink_rows.sum(axis=1) > 0):
        if ink_rows[top:bottom].sum(axis=0).max() <= 2:
            zone[top:bottom] = 255
    a[:, text_start:right] = zone
    ink = a < 110
    gray = Image.fromarray(a, "L")
    text_ink = ink[:, text_start:right]
    rows = np.where(text_ink.sum(axis=1) > 0)[0]
    cols = np.where(text_ink.sum(axis=0) > 0)[0]
    if len(rows) and len(cols):
        story = gray.crop((text_start + cols.min() - 4, max(0, rows.min() - 4), min(right, text_start + cols.max() + 5), min(h, rows.max() + 5)))
    else:
        story = gray.crop((text_start, 0, right, h))

    # The picture: between the kanji's box and the story, without the panel's top and bottom rules.
    used = runs(ink[8:h - 8, box_right + 4:text_start].sum(axis=0) > 0)
    while len(used) > 1 and used[-1][1] - used[-1][0] <= 6 and used[-1][0] - used[-2][1] >= 5 \
            and ink[8:h - 8, box_right + 4 + used[-1][0]:box_right + 4 + used[-1][1]].sum() < 60:
        used.pop()
    x0 = box_right + 4 + (used[0][0] if used else 0)
    x1 = box_right + 4 + (used[-1][1] if used else text_start - box_right - 4)
    band = ink[8:h - 8, x0:x1]
    # Below the drawing the scan may take in the next panel's rule and dashes: thin bands of ink, or
    # a little ink on its own at the bottom.
    bands = runs(band.sum(axis=1) > 0)
    bands = [(t, e) for t, e in bands if band[t:e].sum(axis=0).max() > 2]
    while len(bands) > 1 and bands[-1][0] - bands[-2][1] >= 6 and band[bands[-1][0]:bands[-1][1]].sum() < 400:
        bands.pop()
    keep = np.zeros(band.shape[0], bool)
    for t, e in bands:
        keep[t:e] = True
    rows_used = np.where(keep & (band.sum(axis=1) > 0))[0]
    y0, y1 = (8 + rows_used.min(), 8 + rows_used.max() + 1) if len(rows_used) else (8, h - 8)
    picture = gray.crop((max(0, x0 - 8), max(0, y0 - 8), min(text_start, x1 + 8), min(h, y1 + 8)))
    return picture, story


def pict_o_graphix_parts(path: Path, own_picture: bool, layer_story: str) -> tuple[Image.Image | None, list[tuple[str, bool]]]:
    """The panel's picture alone (None where the book draws none for the kanji), and its story's
    words, each with whether it is bold. The panel: the meaning in a box on top, the kanji with its
    readings on the left and the picture on the right, the story in a line or two, and the kanji's
    parts on the last line. The story's lines are the OCR's lines that the book's text layer has:
    not the readings, and not the next panel's story where the scan takes some of it in."""
    a = np.array(clean(Image.open(path).convert("L")))
    h, w = a.shape
    for x in list(range(0, 8)) + list(range(w - 8, w)):  # a page's cut edge
        if (a[:, x] < 110).mean() > 0.5:
            a[:, x] = 255
    ink = a < 110
    gray = Image.fromarray(a, "L")

    big = gray.resize((w * 2, h * 2), Image.LANCZOS)
    big_a = np.asarray(big)
    known = {re.sub(r"[^a-z]", "", t.lower()) for t in layer_story.split()} - {""}
    story_lines = []
    lines = ocr(big)
    for line in lines:
        keys = [re.sub(r"[^a-z]", "", t.lower()) for t, *_ in line]
        keys = [k for k in keys if k]
        # The parts' line has their numbers ("water 66 sun 1"); a story has none.
        numbered = any(re.fullmatch(r"[0-9]{1,4}", t) for t, *_ in line)
        matched = sum(k in known for k in keys)
        if numbered or not keys or line[0][2] <= h * 0.5:
            continue
        # One word alone is a story line only low in the panel: higher up it is a reading ("Shimo").
        if (len(keys) >= 2 and matched >= 0.5 * len(keys)) or (
                len(keys) == 1 and matched == 1 and len(keys[0]) >= 3 and line[0][2] > h * 1.3):
            story_lines.append(line)
    words = with_layer_start(bold_words(big_a, story_lines), layer_story)

    picture = None
    if own_picture:
        # Between the meaning's box and the story, right of the kanji and its readings.
        # The meaning's box: its words are the first line the OCR reads; the box's frame is the ink
        # right under them, down to the first clear row.
        heads = [l for l in lines if min(t[2] for t in l) < h * 0.4]  # big is twice the size
        top = int(h * 0.12)
        if heads:
            top = max(t[2] + t[4] for t in heads[0]) // 2
            while top < h * 0.3 and ink[top, int(w * 0.1):int(w * 0.9)].any():
                top += 1
        bottom = (min(l[0][2] for l in story_lines) // 2 - 4) if story_lines else int(h * 0.75)
        region = ink[top:bottom].copy()
        # Text is not the picture: the readings under the kanji, or a story line the OCR didn't match,
        # run across under both and would join them. Every word read (two letters or more, or a
        # number) is left out; the picture's own drawing is not read as words.
        for line in lines:
            for t, x, y, tw, th in line:
                if re.search(r"[A-Za-z]{2,}|^[0-9]+$", t):
                    y0, y1 = max(0, y // 2 - top - 2), max(0, (y + th) // 2 - top + 3)
                    region[y0:y1, max(0, x // 2 - 2):(x + tw) // 2 + 3] = False
        # A page's edge or a rule down the side is inked nearly all the way: not part of anything.
        region[:, region.mean(axis=0) > 0.8] = False
        # And the box's shadow, or a rule across: a row inked most of the way.
        region[region.mean(axis=1) > 0.5, :] = False
        # The kanji: its readings are printed centred under it, so it stands over their middle, about
        # as wide as it is tall. Everything up to its right side is the kanji, not the picture, even
        # where the picture comes close to it.
        readings = [t for line in lines if line not in story_lines and (not heads or line is not heads[0])
                    for t in line if top < t[2] // 2 < bottom and re.search(r"[A-Za-z]{2,}", t[0])
                    and (t[1] + t[3] / 2) / 2 < w * 0.6]
        if readings:
            centre = int(np.median([(t[1] + t[3] / 2) / 2 for t in readings]))
            under = min(t[2] for t in readings) // 2 - top
            strip = np.where(ink[top:top + max(under, 1), max(0, centre - 6):centre + 7].any(axis=1))[0]
            tall = (strip.max() - strip.min() + 1) if strip.size else under
            region[:, :min(w, centre + int(tall * 0.7) + 4)] = False
        groups: list[list[int]] = []
        for s_, e in runs(region.sum(axis=0) > 0):
            if groups and s_ - groups[-1][1] <= 14:
                groups[-1][1] = e
            else:
                groups.append([s_, e])
        groups = [g for g in groups if region[:, g[0]:g[1]].sum() > 40]
        # Readings not read: a meaning's box starting at the left has the kanji under it, as the
        # first group; one starting further right has it beside the box, above the region.
        beside = bool(heads) and heads[0][0][1] // 2 > w * 0.25
        if groups and (readings or beside):
            groups.insert(0, [0, 0])  # the kanji: left out above, or not in the region at all
        # Left after the words: a picture has plenty of ink, a word the OCR missed has little.
        if len(groups) > 1 and region[:, groups[1][0]:groups[-1][1]].sum() > 1500:
            x0, x1 = groups[1][0], groups[-1][1]
            rows_used = np.where(region[:, x0:x1].sum(axis=1) > 0)[0]
            picture = gray.crop((max(0, x0 - 8), max(0, top + rows_used.min() - 8), min(w, x1 + 8), min(h, top + rows_used.max() + 9)))
    return picture, words


# ---------------------------------------------------------------- the description as text

CJK = re.compile(r"[\u3005\u3040-\u30ff\u3400-\u9fff]")
BOLD = 1.22  # a bold word's strokes are this much thicker than the story's usual ones


def ocr(image: Image.Image) -> list[list[tuple[str, int, int, int, int]]]:
    """Windows' own English OCR: the lines of the image, each a list of (word, x, y, w, h)."""
    async def read():
        return await winocr.recognize_pil(image.convert("RGBA"), "en")
    result = asyncio.run(read())
    return [[(w.text, round(w.bounding_rect.x), round(w.bounding_rect.y), round(w.bounding_rect.width),
              round(w.bounding_rect.height)) for w in line.words] for line in result.lines]


def stroke_width(a: np.ndarray) -> float:
    """How thick the strokes are: the mean length of the ink's runs across and down."""
    lengths = []
    for line in list(a < 128) + list((a < 128).T):
        lengths += [e - s for s, e in runs(line) if e - s <= 14]
    return float(np.mean(lengths)) if lengths else 0.0


def english(word: str) -> bool:
    letters = sum(c.isascii() and c.isalpha() for c in word)
    return letters >= 2 and letters >= 0.6 * len(word.strip("\"'.,!?()-:;"))


def marked_english(image: Image.Image) -> list[tuple[str, bool]]:
    """The story's English words in order, each with whether the book printed it in bold. The
    Japanese under it reads as nonsense to the English OCR: reading stops at its first such line."""
    lines = []
    for line in ocr(image):
        real = [t for t, *_ in line if t.strip("\"'.,!?()-:;“”").isalpha() and len(t.strip("\"'.,!?()-:;“”")) >= 2]
        if not real or len(real) < 0.5 * len(line):
            if lines:
                break
            continue
        lines.append(line)
    return bold_words(np.asarray(image.convert("L")), lines)


def bold_words(a: np.ndarray, lines: list) -> list[tuple[str, bool]]:
    """The words of the lines, each with whether it is bold: its strokes much thicker than the
    usual word's. A word may be bold only at its start ("rain" of "raindrops")."""
    words = [(t, stroke_width(a[y:y + h, x:x + w]), (x, y, w, h)) for line in lines for t, x, y, w, h in line]
    if not words:
        return []
    usual = float(np.median([wd for _, wd, _ in words]))
    out = []
    for t, wd, (x, y, w, h) in words:
        t = re.sub(r"^([\"“]?)l$", r"\1I", t)
        if wd >= usual * BOLD:
            out.append((t, True))
            continue
        letters = len(t)
        split = None
        if letters >= 6:
            for k in range(3, letters - 2):
                cut = x + round(w * k / letters)
                if stroke_width(a[y:y + h, x:cut]) >= usual * BOLD and stroke_width(a[y:y + h, cut:x + w]) < usual * 1.08:
                    split = k
        if split:
            out.append((t[:split], True))
            out.append(("\u200b" + t[split:], False))  # joined to the bold part, no space
        else:
            out.append((t, False))
    return out


def with_layer_start(words: list[tuple[str, bool]], layer: str) -> list[tuple[str, bool]]:
    """The OCR may miss a sentence's first word or two (a bold word at the very start): where the
    book's text layer goes on before the OCR's first word, its words are put in front."""
    if not words:
        return words
    key = lambda t: re.sub(r"[^a-z]", "", t.lower())
    sentence = re.split(r"(?<=[.!?])\s", layer.strip())
    tokens = " ".join(part for part in sentence if part).split()
    first = key(words[0][0])
    for i, t in enumerate(tokens[:4]):
        if first and key(t) == first:
            return [(t2, False) for t2 in tokens[:i]] + words
    return words


def layer_tokens(text: str) -> list[str]:
    """The book's text layer in words, a kanji with its brackets being one word."""
    text = re.sub(r"([\(（][^)）]*[\)）])", r" \1 ", text)
    text = re.sub(r"(?<![\(（])(" + CJK.pattern + r"+)", r" \1 ", text)
    return text.split()


def layer_english(row: dict) -> str:
    """The book's text layer for the English: a bracket that the layer put at the start of the
    Japanese ("(木).人が…") belongs to the English."""
    lead = re.match(r"\s*([(（][^)）]+[)）])[.。]?", row.get("japanese_rough", ""))
    return row["english"] + (" " + lead.group(1) if lead else "")


def layer_japanese(row: dict) -> str:
    """The Japanese line, without a bracket of the English's that the layer put at its start."""
    return re.sub(r"^\s*[(（][^)）]+[)）][.。]?\s*", "", row.get("japanese_rough", "")).strip()


def with_kanji(words: list[tuple[str, bool]], layer: str) -> list[tuple[str, bool]]:
    """The OCR can't read a kanji in the English ("your rice field (田)" comes out "(E)"); the book's
    text layer has it, though its letters are often wrong. The two are lined up word by word and each
    kanji is taken from the layer."""
    # A kanji in brackets, or one on its own that isn't a letter misread ("丁he" for "The") nor
    # hiragana left from a broken bracket.
    kanji = re.findall(r"[(（][^)）\s]{0,2}" + CJK.pattern + r"[^)）\s]{0,4}[)）]|" + CJK.pattern + r"+(?![A-Za-z])", layer)
    kanji = [k for k in kanji if k[0] in "(（" or not re.fullmatch(r"[\u3040-\u309f]+", k)]
    kanji = [("(" + k[1:-1] + ")") if k[0] in "(（" else k for k in kanji]
    if not kanji:
        return words
    out: list[tuple[str, bool]] = []
    pending = list(kanji)
    for t, bold in words:
        bare = t.strip("\"'.,!?()-:;0123456789“”")
        junk = not english(t) and bool(bare) and not re.fullmatch(r"[A-Za-z]", bare)
        looks_like_kanji = junk or re.fullmatch(r"[\(（][^)）]{0,4}[\)）][.,!?]?|[A-Z][.,]", t) and not t.isalpha()
        if pending and looks_like_kanji:
            tail = re.search(r"[.,!?]*$", t).group(0)
            k = pending.pop(0)
            out.append((k if k.endswith(tail) else k + tail, bold))
        else:
            out.append((t, bold))
    for k in pending:  # the OCR left out a bracket on a line of its own: it goes at the end
        if k.startswith("("):
            out.append((k, False))
    return out


def markup(words: list[tuple[str, bool]]) -> str:
    """"**bold** text": the bold words between double stars, a part-word joined without a space."""
    text = ""
    i = 0
    while i < len(words):
        t, bold = words[i]
        j = i
        while j + 1 < len(words) and words[j + 1][1] == bold:
            j += 1
        piece = ""
        for t2, _ in words[i:j + 1]:
            piece += t2[1:] if t2.startswith("\u200b") else (" " if piece else "") + t2
        if bold:
            # Punctuation after a bold word stays outside the stars.
            lead, core, tail = re.match(r"([\"“(]*)(.*?)([.,!?:;\"”)]*)$", piece).groups()
            piece = f"{lead}**{core}**{tail}"
        joined = t.startswith("\u200b")
        text += (piece[0:] if joined else (" " if text else "") + piece) if not joined else piece.replace("\u200b", "")
        i = j + 1
    text = re.sub(r"\s+([.,!?;:])", r"\1", text)
    text = re.sub(r'"(\S)', r"“\1", text)
    return text.replace('"', "”").replace("\u200b", "")


def rows_of(csv_path: Path) -> list[dict]:
    with csv_path.open(encoding="utf-8-sig") as f:
        return [r for r in csv.DictReader(f) if r["status"] == "ok" and r["file"] and (BOOKS / r["file"]).is_file()]


def review_flags(english_text: str, layer: str, japanese: str | None) -> list[str]:
    """What may be wrong with a description read by OCR, for a look by eye."""
    flags = []
    if not english_text:
        return ["no English"]
    if "**" not in english_text:
        flags.append("no bold")
    words = re.findall(r"[^\s]+", english_text.replace("**", ""))
    junk = [t for t in words if not english(t) and not CJK.search(t) and t.strip("\"'.,!?()-:;“”0123456789")
            and not re.fullmatch(r"[\"“]?[AIa][.,]?", t)]
    if junk:
        flags.append("odd words: " + " ".join(junk))
    layer_words = len(re.findall(r"[A-Za-z]{2,}", layer))
    ocr_words = len(re.findall(r"[A-Za-z]{2,}", english_text))
    if layer_words and not 0.75 <= ocr_words / layer_words <= 1.3:
        flags.append(f"{ocr_words} words, the book's layer {layer_words}")
    if japanese is not None and not japanese:
        flags.append("no Japanese")
    return flags


def main() -> None:
    fixes = json.loads(FIXES.read_text(encoding="utf-8")) if FIXES.exists() else {}
    misfiled = set(json.loads(MISFILED.read_text(encoding="utf-8"))) if MISFILED.exists() else set()
    look = {r["kanji"]: r for r in reversed(rows_of(BOOKS / "look-and-learn.csv")) if r["file"] not in misfiled}
    graph = {r["kanji"]: r for r in reversed(rows_of(BOOKS / "pictographix.csv")) if r["file"] not in misfiled}

    if PACK.exists():
        shutil.rmtree(PACK)
    for folder in ("ll", "pg"):
        (PACK / folder).mkdir(parents=True)
    index: dict[str, list[dict]] = {}
    review = []
    size = 0
    for kanji in sorted(set(look) | set(graph)):
        if kanji in look:
            row, source, folder = look[kanji], LOOK_AND_LEARN, "ll"
            picture, story = look_and_learn_parts(BOOKS / row["file"])
            words = marked_english(story.resize((story.width * 2, story.height * 2), Image.LANCZOS))
            layer = layer_english(row)
            english_text = markup(with_kanji(words, layer))
            if english_text and not re.search(r"[.!?”\"]$", english_text):
                english_text += "."
            japanese = layer_japanese(row)
            flags = review_flags(english_text, layer, japanese)
            description = english_text + ("\n" + japanese if japanese else "")
        else:
            row, source, folder = graph[kanji], PICT_O_GRAPHIX, "pg"
            layer = row["story"]
            picture, words = pict_o_graphix_parts(BOOKS / row["file"], row["picture_kind"] == "own picture", layer)
            if picture is None:
                continue  # the book has no picture of its own for the kanji: the app's picture shows
            description = markup(words)
            flags = review_flags(description, layer, None)
        if fixes.get(row["file"]):
            description, flags = fixes[row["file"]], []
        name = f"{folder}/{ord(kanji):x}.webp"
        picture.save(PACK / name, "WEBP", quality=QUALITY, method=6)
        size += (PACK / name).stat().st_size
        entry = {"source": source, "file": name}
        if description:
            entry["hint"] = description
        index[kanji] = [entry]
        review.append({"kanji": kanji, "source": source, "book_file": row["file"], "picture": name,
                       "description": description, "layer": layer, "flags": flags})
        if len(review) % 100 == 0:
            print(f"{len(review)} done", flush=True)

    index = dict(sorted(index.items()))
    (PACK / "index.json").write_text(json.dumps({"kanji": index}, ensure_ascii=False, indent=0), encoding="utf-8")
    if REVIEW:
        REVIEW.write_text(json.dumps(review, ensure_ascii=False, indent=1), encoding="utf-8")
    by = {s_: sum(1 for v in index.values() if v[0]["source"] == s_) for s_ in (LOOK_AND_LEARN, PICT_O_GRAPHIX)}
    flagged = sum(1 for r in review if r["flags"])
    print(f"{len(index)} kanji: {by}, {size / 1e6:.1f} MB, {flagged} descriptions to check")


if __name__ == "__main__":
    main()
