"""
Lookup tables the app searches instead of reading every row ("Words with it", "Sentences").

For every kanji (and 々 〆 〇) the build lists which sentences and which word spellings hold it.
The app takes one kanji of the text it looks for (SqlDelightAppDataRepository.searchKeyOf), reads
the rows that hold it through these tables and only then checks the whole text with LIKE, so the
results and their order stay what a full scan gives.

The character set must stay the same as `isSearchKeyCodePoint` in SqlDelightAppDataRepository.kt:
a character the app picks as key but the build did not index would find nothing.
Changing these tables means raising AppDataSchemaVersion in AppAssets.kt and Vocab.sq to match.
"""

import sqlite3


def is_search_character(code_point: int) -> bool:
    return (
        0x3005 <= code_point <= 0x3007            # 々 〆 〇
        or 0x3400 <= code_point <= 0x4DBF         # CJK extension A
        or 0x4E00 <= code_point <= 0x9FFF         # CJK unified ideographs
        or 0xF900 <= code_point <= 0xFAFF         # CJK compatibility ideographs
        or 0x20000 <= code_point <= 0x3FFFF       # CJK extensions B and later
    )


def search_characters(text: str) -> set[str]:
    return {ch for ch in text if is_search_character(ord(ch))}


# table -> (id column, query giving (id, text))
TABLES = {
    "sentence_character": ("tatoeba_id", "SELECT tatoeba_id, sentence FROM sentence"),
    "vocab_kanji_element_character": ("element_id", "SELECT element_id, reading FROM vocab_kanji_element"),
    "vocab_kana_element_character": ("element_id", "SELECT element_id, reading FROM vocab_kana_element"),
}


def add_search_tables(conn: sqlite3.Connection) -> dict[str, int]:
    """(Re)creates the lookup tables from the data as it is now. Returns the row count of each."""
    counts = {}
    for table, (id_column, select) in TABLES.items():
        conn.execute(f"DROP TABLE IF EXISTS {table}")
        conn.execute(
            f"CREATE TABLE {table}(\n"
            f"    character TEXT NOT NULL,\n"
            f"    {id_column} INTEGER NOT NULL,\n"
            f"    PRIMARY KEY(character, {id_column})\n"
            f") WITHOUT ROWID"
        )
        rows = [
            (ch, row_id)
            for row_id, text in conn.execute(select).fetchall()
            for ch in search_characters(text or "")
        ]
        conn.executemany(f"INSERT INTO {table}(character, {id_column}) VALUES (?, ?)", rows)
        counts[table] = len(rows)
    return counts


def drop_search_tables(conn: sqlite3.Connection) -> None:
    for table in TABLES:
        conn.execute(f"DROP TABLE IF EXISTS {table}")
