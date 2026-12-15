#!/usr/bin/env python3
"""Convert a String Catalog (.xcstrings) into <lang>.lproj/Localizable.strings files.

Used only for xtool (Linux/WSL) builds, where Apple's xcstringstool isn't available.
Xcode builds compile Localizable.xcstrings directly.

usage: xcstrings_to_lproj.py Localizable.xcstrings OUT_DIR
"""
import json
import sys
from pathlib import Path


def escape(value: str) -> str:
    return value.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")


def main(catalog_path: str, out_dir: str) -> None:
    catalog = json.loads(Path(catalog_path).read_text(encoding="utf-8"))
    source = catalog.get("sourceLanguage", "en")
    tables: dict[str, dict[str, str]] = {}
    for key, entry in catalog["strings"].items():
        localizations = entry.get("localizations", {})
        for lang, loc in localizations.items():
            value = loc.get("stringUnit", {}).get("value")
            if value is not None:
                tables.setdefault(lang, {})[key] = value
        # Keys without a source-language value fall back to the key itself.
        tables.setdefault(source, {}).setdefault(key, key)

    for lang, table in tables.items():
        lproj = Path(out_dir) / f"{lang}.lproj"
        lproj.mkdir(parents=True, exist_ok=True)
        lines = [f'"{escape(k)}" = "{escape(v)}";' for k, v in sorted(table.items())]
        (lproj / "Localizable.strings").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"wrote {len(tables)} languages to {out_dir}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
