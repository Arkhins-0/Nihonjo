"""Builds the order the course teaches each JLPT level's kanji in: by theme, look-alikes apart.

Usage: python dictionary/kanji_order.py
Reads the app database and writes
core/src/commonMain/kotlin/com/arkhins/nihonjo/core/course/CourseKanjiOrderData.kt

Why themes: kanji of one topic work together, so real words open sooner, and themed sets are
learned faster than random or frequency order (Tinkham 1997). Why look-alikes apart: items too
similar learned together get mixed up (Tinkham 1993; Nation 2000).

How:
1. Each kanji gets a theme from its meanings (first meaning that names one), see THEMES.
   Kanji of no theme go to "Ideas and other words"; kanji outside the Joyo list (mostly
   names) come last.
2. Within a theme, the most used kanji come first.
3. A look-alike (one mostly made of the same part, as 清 晴 情, or a pair in LOOKALIKES) is
   pushed back until it is at least SPACING places after the other.
N5 is written by hand (N5_ORDER).
"""
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DB = ROOT / "core/src/commonMain/composeResources/files/nihonjo-data-base-v1.sql"
OUT = ROOT / "core/src/commonMain/kotlin/com/arkhins/nihonjo/core/course/CourseKanjiOrderData.kt"

SPACING = 8  # two days at the slowest pace

N5_ORDER = [
    ("Numbers and money", "一二三四五六七八九十百千万円"),
    ("Time", "日月年時間分半今午前後毎"),
    ("People and school", "人男女子父母友名先生学校誰"),
    ("Places and directions", "上下中外東西南北右国"),
    ("Nature and the days of the week", "山川天気雨水火木金土"),
    ("Size and description", "大小高長白"),
    ("Verbs", "行来見聞食読書話休入出貼"),
    ("The rest", "何語本電車左丈無"),
]

# Each theme's name in Japanese, for the deck page.
JAPANESE = {
    "Numbers and money": "数とお金",
    "Time": "時間",
    "People and school": "人と学校",
    "Places and directions": "場所と方角",
    "Nature and the days of the week": "自然と曜日",
    "Size and description": "大きさと様子",
    "Verbs": "動き",
    "The rest": "その他",
    "Numbers and amounts": "数と量",
    "Time and the calendar": "時間と暦",
    "People and family": "人と家族",
    "Body and health": "体と健康",
    "Food and drink": "食べ物と飲み物",
    "Home and daily life": "家と暮らし",
    "School, study and language": "学校と言葉",
    "Work, business and money": "仕事とお金",
    "Society, government and law": "社会と法律",
    "Places, travel and directions": "場所と移動",
    "Nature, weather and animals": "自然と天気と動物",
    "Feelings and the mind": "気持ちと心",
    "Actions and movement": "動作",
    "Qualities, colours and shapes": "様子と色と形",
    "Ideas and other words": "その他の言葉",
    "Mostly in names": "主に名前の漢字",
}

# Theme name, then words that, found in a kanji's meaning, put it in that theme. Checked in
# this order for each meaning, so a more specific theme comes before a looser one.
THEMES = [
    ("Numbers and amounts", "number count numeral half many much few all every each both "
     "amount quantity measure degree percent ten hundred thousand million billion zero single "
     "double pair plural sum total majority minority several"),
    ("Time and the calendar", "seasons following next time hour minute second day week month year morning noon afternoon "
     "evening night tonight today tomorrow yesterday season spring summer autumn fall winter "
     "early late now period era age past future always sometimes moment instant date "
     "calendar century while already soon recent ancient"),
    ("People and family", "marriage marry relatives young infancy childhood go-between he she retainer leader commander person people man woman male female child children boy girl baby "
     "father mother parent brother sister son daughter husband wife family relative ancestor "
     "grandchild friend companion guest host master lord king queen prince emperor self "
     "oneself someone member employee fellow adult youth elder old man name surname "
     "gentleman lady sir mister teacher student pupil"),
    ("Body and health", "voice buttocks hips loins entrails viscera breasts milk forehead exhausted tire tired suck smell sniff poison virus body hand arm finger foot leg knee head face eye ear nose mouth lip "
     "tongue tooth teeth neck throat shoulder back chest breast belly stomach heart-organ "
     "skin bone blood flesh muscle hair brain organ lung liver breath breathe sick illness "
     "disease ill ache pain wound injury cure heal medicine medical doctor hospital health "
     "healthy death die dead life alive birth born pregnant sweat tears sleep sneeze"),
    ("Food and drink", "pot pan bake boil roast eat drink food meal rice cooked tea coffee meat fish vegetable fruit "
     "cook cooking taste sweet bitter sour salt sugar egg wine sake alcohol bean beans wheat "
     "flour bread soup noodle oil delicious hungry thirsty dish cup bowl"),
    ("Home and daily life", "seat pillow sleeve cap headgear bottle vial tin pillar post plank board cylinder pipe rod stick cotton belt sash wipe mop house home room door gate window roof wall floor stairs garden "
     "clothes clothing wear garment dress hat shoe shoes bag umbrella bed furniture desk "
     "table chair box tool towel bath wash laundry clean sweep cloth thread needle paper "
     "pen brush ink lamp mirror key"),
    ("School, study and language", "history chronicle ticket stamp seal printing compilation argument discourse riddle puzzle testing study learn learning teach school class lesson book "
     "write writing read reading letter character word words say speak speech talk tell "
     "language sentence grammar question answer test exam examination research knowledge "
     "know meaning explain picture painting drawing music song sing art poem poetry story "
     "literature dictionary print publish report record note copy translate science "
     "theory chapter section document essay newspaper magazine"),
    ("Work, business and money", "income wealth treasure fortune blessing prize reward agriculture farmers farm fishing fishery livestock till plow mineral ore warehouse storehouse work job labor business company firm office industry "
     "money price cheap expensive cost buy purchase sell sale trade pay payment fee profit "
     "loss tax bank product goods merchandise employ employment salary wages economy market "
     "shop store commerce finance invest account deposit loan debt rent customer "
     "factory manufacture produce production manage management"),
    ("Society, government and law", "kill murder steal rob theft prohibition ban ritual worship prayers celebrate congratulate castle jurisdiction dominion orders laws admonish enroll register country nation national government politics political law "
     "rule regulation public official society social world city town village prefecture "
     "district region citizen vote election war army military soldier troops battle fight "
     "weapon police crime criminal guilt court judge justice right rights duty peace "
     "religion god gods temple shrine buddha buddhist festival ceremony custom tradition "
     "state minister parliament diet council committee party association organization "
     "union treaty foreign international diplomacy"),
    ("Places, travel and directions", "europe gulf bay land building hall mansion tower pagoda corner nook ride sail navigate transit ford environs center middle side place location site area spot direction north south east "
     "west above top below bottom inside inner outside outer left right front "
     "behind near close far distant road street way path avenue bridge station car vehicle "
     "train railway ship boat airplane plane fly travel trip journey tour go come return "
     "arrive arrival depart departure cross pass enter exit transport map port harbor "
     "airport capital"),
    ("Nature, weather and animals", "smoke heat temperature waves billows coal charcoal mud mire ashes melt dissolve frozen congeal liquid fluid scenery view sunshine elephant shellfish flock drown quake sky heaven sun star moon cloud rain snow wind storm "
     "thunder lightning weather mountain hill river stream sea ocean lake pond water wave "
     "fire flame tree wood forest grove flower blossom grass plant leaf seed root branch "
     "bamboo pine stone rock earth ground soil sand field island shore beach valley animal "
     "dog cat cow cattle horse sheep pig bird fish insect bug dragon tiger deer bear "
     "monkey shell light shine dark shadow hot cold warm cool frost ice steam gold silver "
     "copper iron metal jewel"),
    ("Feelings and the mind", "doubt distrust trust dreadful frightened busy admirable cheerful pleasant longing perplexed astray accustomed grieve heart mind spirit soul feel feeling emotion love like dislike "
     "hate happy happiness glad sad sorrow grief anger angry fear afraid scared worry "
     "anxiety think thought consider believe belief faith hope wish desire intention idea "
     "memory remember forget recall laugh smile cry weep surprise surprised pleasure "
     "enjoy joy pity shame courage brave patience proud pride kind kindness respect "
     "honor dream"),
    ("Actions and movement", "continue advance proceed retreat withdraw strike hit stab pierce scatter disperse hang suspend compete contend dispute permit approve request petition distribute expand stretch prolong burn blaze dig delve sink submerged grind polish paint plaster pinch beheading offer submit equip attach adhere move motion stand rise sit walk run jump climb carry hold "
     "have take grab give receive send push pull throw catch open close shut put "
     "use utilize make build construct create cut break broken change turn begin start "
     "end finish stop halt wait meet see look watch hear listen call shout help aid save "
     "choose select decide try attempt follow chase gather collect fall drop raise lift "
     "lower hide show appear disappear search seek find lose win defeat protect defend "
     "attack escape flee wear-out bend tie connect join separate divide mix add remove "
     "lend borrow return borrow welcome invite visit live dwell stay rest play swim dance"),
    ("Qualities, colours and shapes", "pure purity genuine rare curious pointed sharpness tender usual ordinary miscellaneous suitable refined honesty utmost most mutual mutually big large great small little tiny long short high tall "
     "low new old good bad evil strong weak heavy light fast quick slow same different "
     "correct true false real easy difficult hard beautiful pretty ugly clean dirty "
     "bright color colour red blue green white black yellow purple brown shape form "
     "round square circle wide broad narrow deep shallow thick thin fat important "
     "special simple complex rich poor full empty wet dry soft hard sharp dull straight "
     "flat smooth rough loud quiet noisy safe dangerous"),
]
OTHER = "Ideas and other words"

# Kanji whose first meaning would put them in the wrong theme.
OVERRIDES = {
    "田": "Nature, weather and animals",   # rice field, not rice
    "空": "Nature, weather and animals",   # sky before empty
    "注": "Actions and movement",          # pour, note: not tears
    "不": OTHER,                           # negative
    "立": "Actions and movement",          # stand up
    "京": "Places, travel and directions", # capital city
    "私": "People and family",             # I, me
    "勉": "School, study and language",    # 勉強
    "漢": "School, study and language",    # 漢字
    "英": "School, study and language",    # 英語
    "曜": "Time and the calendar",         # 曜日
    "音": "School, study and language",    # 音楽, sound
    "急": "Actions and movement",          # hurry
    "研": "School, study and language",    # 研究
    "題": "School, study and language",    # topic
    "的": OTHER,                           # target, -like (bull's eye)
    "古": "Qualities, colours and shapes", # old
    "安": "Qualities, colours and shapes", # cheap, safe
    "仕": "Work, business and money",      # 仕事
    "工": "Work, business and money",      # 工場, construction
    "町": "Places, travel and directions", # town
    "度": "Numbers and amounts",           # degrees, times
    "以": OTHER,                           # 以上, 以下
    "起": "Actions and movement",          # get up
}
NAMES = "Mostly in names"

# Pairs too small to share a part, yet easily mixed up.
LOOKALIKES = ["人入", "右左", "日白", "日目", "目自", "大天", "大犬", "大太", "天夫", "土士", "千干",
              "未末", "午牛", "己已", "刀力", "夕名", "田由", "由甲", "甲申", "王玉", "玉主", "矢失",
              "貝見", "木本", "木未", "休体", "母毎", "問間", "間聞", "待持", "持特", "輸輪", "復複",
              "祖組", "官管", "栄営", "識織", "織職", "徴微", "績積", "険検", "検験", "往住", "住注",
              "末未", "氷水", "永水", "兄兑", "牛生", "考老", "治冶", "壁璧", "崎埼", "戊戌", "瓜爪"]


def main() -> None:
    db = sqlite3.connect(f"file:{DB}?mode=ro", uri=True)
    classes: dict[str, set[str]] = {}
    for kanji, cls in db.execute("SELECT kanji, class FROM kanji_classification"):
        classes.setdefault(kanji, set()).add(cls)
    joyo = {k for k, c in classes.items() if c & {"g1", "g2", "g3", "g4", "g5", "g6", "g8"}}
    frequency = {k: (f if f else 99999) for k, f in db.execute("SELECT kanji, frequency FROM kanji_data")}
    meanings: dict[str, list[str]] = {}
    for kanji, meaning in db.execute("SELECT kanji, meaning FROM kanji_meaning ORDER BY kanji, priority"):
        meanings.setdefault(kanji, []).append(meaning.lower())
    parts: dict[str, dict[str, int]] = {}
    for kanji, radical, strokes in db.execute("SELECT kanji, radical, strokes_count FROM kanji_radical"):
        parts.setdefault(kanji, {})[radical] = strokes
    strokes = {k: n for k, n in db.execute("SELECT character, COUNT(*) FROM character_stroke GROUP BY character")}

    theme_words = [(name, set(words.split())) for name, words in THEMES]

    def theme_of(kanji: str) -> str:
        if kanji not in joyo:
            return NAMES
        if kanji in OVERRIDES:
            return OVERRIDES[kanji]
        for meaning in meanings.get(kanji, [])[:3]:
            words = set(re.findall(r"[a-z]+(?:-[a-z]+)?", meaning))
            for name, keys in theme_words:
                if words & keys:
                    return name
        return OTHER

    pairs = {frozenset(p) for p in LOOKALIKES}

    def lookalike(a: str, b: str) -> bool:
        if frozenset((a, b)) in pairs:
            return True
        shared = set(parts.get(a, {})) & set(parts.get(b, {}))
        if not shared:
            return False
        biggest = max(parts[a][s] for s in shared)
        return biggest >= 3 and biggest * 2 >= strokes.get(a, 99) and biggest * 2 >= strokes.get(b, 99)

    def spaced(order: list[str], before: list[str]) -> list[str]:
        """The order, each look-alike pushed back until SPACING places after the other, within
        its own theme; [before] are the kanji of the themes taught before it."""
        waiting = list(order)
        placed: list[str] = list(before)
        while waiting:
            for i, kanji in enumerate(waiting):
                if not any(lookalike(kanji, other) for other in placed[-SPACING:]):
                    placed.append(waiting.pop(i))
                    break
            else:
                placed.append(waiting.pop(0))  # nothing fits: the first waits no longer
        return placed[len(before):]

    theme_order = [name for name, _ in THEMES] + [OTHER, NAMES]
    levels = {}
    for level in ["n4", "n3", "n2", "n1"]:
        kanji = [k for k, c in classes.items() if level in c]
        groups = {name: [] for name in theme_order}
        for k in kanji:
            groups[theme_of(k)].append(k)
        sections = []
        taught: list[str] = []
        for name in theme_order:
            if groups[name]:
                ks = spaced(sorted(groups[name], key=lambda k: frequency.get(k, 99999)), taught)
                taught += ks
                sections.append((name, "".join(ks)))
        levels[level] = sections
        print(level, len(kanji), {name: len(ks) for name, ks in sections}, file=sys.stderr)

    # Every kanji of each level is in exactly one of its themes.
    levels_with_n5 = {"n5": N5_ORDER, **levels}
    for level, sections in levels_with_n5.items():
        ordered = "".join(ks for _, ks in sections)
        expected = {k for k, c in classes.items() if level in c}
        assert len(ordered) == len(set(ordered)) and set(ordered) == expected, (
            level, set(ordered) ^ expected)

    write(levels)


def write(levels: dict[str, list[tuple[str, str]]]) -> None:
    def block(name: str, sections: list[tuple[str, str]]) -> str:
        lines = [f"    val {name}: List<KanjiTheme> = listOf("]
        for i, (title, kanji) in enumerate(sections):
            comma = "," if i < len(sections) - 1 else ""
            lines.append(f'        KanjiTheme("{title}", "{JAPANESE[title]}",')
            for j in range(0, len(kanji), 40):
                chunk = kanji[j:j + 40]
                last = j + 40 >= len(kanji)
                lines.append(f'            "{chunk}"' + (")" + comma if last else " +"))
        lines.append("    )")
        return "\n".join(lines)

    blocks = [block("N5", N5_ORDER)]
    for level in ["n4", "n3", "n2", "n1"]:
        blocks.append(block(level.upper(), levels[level]))
    OUT.write_text(
        "package com.arkhins.nihonjo.core.course\n\n"
        "// Made by dictionary/kanji_order.py: change the script and run it again rather than editing this.\n\n"
        "/** Each level's kanji in teaching order, theme by theme, look-alikes apart (see [CourseKanjiOrder]). */\n"
        "internal object CourseKanjiOrderData {\n\n"
        + "\n\n".join(blocks) +
        "\n\n}\n",
        encoding="utf-8",
    )
    print("wrote", OUT.relative_to(ROOT), file=sys.stderr)


if __name__ == "__main__":
    main()
