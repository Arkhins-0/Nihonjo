"""
Builds the kanji book picture pack (app/src/debug/assets/kanji_book) from the owner's book scans in
../kanji-pictures/books: one picture per kanji, Kanji Look and Learn first and Kanji Pict-O-Graphix
where Look and Learn has none. Each picture is the book's own panel, with its description in it.

A Look and Learn panel is a wide strip (the kanji in a box, the picture, then the story in English and
Japanese): too wide to read on a phone. It is laid out again as a card, the kanji and the picture on
top and the story under them. A Pict-O-Graphix panel is already card shaped and keeps its layout.
A kanji in neither list keeps the older Pict-O-Graphix crop the last data release had for it.

Needs Pillow and numpy. Usage: python build_book_pack.py [books folder] [pack folder]
"""
import csv
import json
import shutil
import sqlite3
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
BOOKS = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "kanji-pictures" / "books"
PACK = Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT / "app" / "src" / "debug" / "assets" / "kanji_book"

# The last data release's pictures, for the older crops of kanji the two lists don't have.
LAST_PICTURES = ROOT / "dictionary" / ".work" / "data" / "last" / "pictures.sql"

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


def look_and_learn_card(path: Path) -> Image.Image:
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

    # The kanji and the picture: everything left of the story, its empty right edge cut off.
    # Bits of a rule left at the picture's right are small and stand apart from it: not the picture.
    # The panel's top and bottom rules run on into the story, so the rows at the edges don't count.
    used = runs(ink[8:h - 8, :text_start].sum(axis=0) > 0)
    while len(used) > 1 and used[-1][1] - used[-1][0] <= 6 and used[-1][0] - used[-2][1] >= 5 \
            and ink[:, used[-1][0]:used[-1][1]].sum() < 60:
        used.pop()
    head = gray.crop((0, 0, min(used[-1][1] + 8, text_start) if used else text_start, h))

    pad = 16
    width = max(head.width, 420)
    scale = min(1.5, (width - 2 * pad) / story.width)
    if scale > 1.02:
        story = story.resize((round(story.width * scale), round(story.height * scale)), Image.LANCZOS)
    card = Image.new("L", (width, head.height + story.height + pad * 2), 255)
    card.paste(head, (0, 0))
    card.paste(story, (pad, head.height + pad))
    return card


def pict_o_graphix_card(path: Path) -> Image.Image:
    a = np.array(clean(Image.open(path).convert("L")))
    # A page's cut edge: a nearly solid column at the very side.
    for x in list(range(0, 8)) + list(range(a.shape[1] - 8, a.shape[1])):
        if (a[:, x] < 110).mean() > 0.5:
            a[:, x] = 255
    gray = Image.fromarray(a, "L")
    rows = np.where((a < 110).sum(axis=1) > 0)[0]
    cols = np.where((a < 110).sum(axis=0) > 0)[0]
    if len(rows) and len(cols):
        gray = gray.crop((max(0, cols.min() - 8), max(0, rows.min() - 8), min(a.shape[1], cols.max() + 9), min(a.shape[0], rows.max() + 9)))
    return gray


def rows_of(csv_path: Path) -> list[dict]:
    with csv_path.open(encoding="utf-8-sig") as f:
        return [r for r in csv.DictReader(f) if r["status"] == "ok" and r["file"] and (BOOKS / r["file"]).is_file()]


def main() -> None:
    chosen: dict[str, tuple[str, Path]] = {}
    for row in rows_of(BOOKS / "look-and-learn.csv"):
        chosen.setdefault(row["kanji"], (LOOK_AND_LEARN, BOOKS / row["file"]))
    for row in rows_of(BOOKS / "pictographix.csv"):
        chosen.setdefault(row["kanji"], (PICT_O_GRAPHIX, BOOKS / row["file"]))

    older: dict[str, bytes] = {}
    if LAST_PICTURES.exists():
        db = sqlite3.connect(LAST_PICTURES)
        older = {k: image for k, image in db.execute(
            "SELECT kanji, image FROM kanji_picture WHERE source = ?", (PICT_O_GRAPHIX,)) if k not in chosen}
        db.close()

    if PACK.exists():
        shutil.rmtree(PACK)
    for folder in ("ll", "pg", "pog"):
        (PACK / folder).mkdir(parents=True)
    index: dict[str, list[dict]] = {}
    size = 0
    for kanji, image in sorted(older.items()):
        name = f"pog/{ord(kanji):x}.webp"
        (PACK / name).write_bytes(image)
        size += len(image)
        index[kanji] = [{"source": PICT_O_GRAPHIX, "file": name}]
    for kanji, (source, path) in sorted(chosen.items()):
        card = look_and_learn_card(path) if source == LOOK_AND_LEARN else pict_o_graphix_card(path)
        name = f"{'ll' if source == LOOK_AND_LEARN else 'pg'}/{ord(kanji):x}.webp"
        card.save(PACK / name, "WEBP", quality=QUALITY, method=6)
        size += (PACK / name).stat().st_size
        index[kanji] = [{"source": source, "file": name}]
    index = dict(sorted(index.items()))
    (PACK / "index.json").write_text(json.dumps({"kanji": index}, ensure_ascii=False, indent=0), encoding="utf-8")
    by = {s: sum(1 for v in index.values() if v[0]["source"] == s) for s in (LOOK_AND_LEARN, PICT_O_GRAPHIX)}
    print(f"{len(index)} kanji: {by} ({len(older)} older crops), {size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
