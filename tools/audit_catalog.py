#!/usr/bin/env python3
"""Static regression checks for the PS4 Transfer Pro app catalogue and requested removals."""
from pathlib import Path
import re
import sys

source_path = Path("app/src/main/java/com/abody/ps4transfer/MainActivity.kt")
source = source_path.read_text(encoding="utf-8")

ids = re.findall(r'Ps4AppEntry\("([^"]+)"', source)
if len(ids) != 150:
    sys.exit(f"Catalogue audit failed: expected 150 built-in app entries, found {len(ids)}")
if len(set(ids)) != len(ids):
    duplicates = sorted({item for item in ids if ids.count(item) > 1})
    sys.exit("Catalogue audit failed: duplicate app IDs: " + ", ".join(duplicates))

checks = {
    "local package filters are driven by PS4 SFO CATEGORY":
        '"gd", "gde" -> "الألعاب"' in source and '"al" -> "التطبيقات"' in source and '"gp", "gdp", "gdl" -> "التحديثات"' in source,
    "DLC and unknown package categories are excluded":
        '"gda"' not in source and '"ac" ->' not in source and 'it.category != "غير مصنف"' in source,
    "category strip is horizontally scrollable":
        "HorizontalScrollView(this)" in source,
    "source-only pages are detected by non-PKG URL paths":
        '!path.endsWith(".pkg", ignoreCase = true)' in source,
    "PS4Mount Payload is treated as a source page":
        'entry.id == "ps4mountpayload"' in source,
    "support button opens the configured wallet":
        'setOnClickListener { openSupportWallet() }' in source and
        "UQAaudGJwDeqpZrgJH0YYhk7wVX_BYqV8fojCbBE-E6eRsGp" in source,
    "removed legacy music app is not seeded":
        'Ps4AppEntry("chordwave"' not in source,
}
failed = [label for label, passed in checks.items() if not passed]
if failed:
    sys.exit("Catalogue audit failed:\n- " + "\n- ".join(failed))

print("PS4 Transfer Pro static audit passed:")
print(f"- {len(ids)} built-in apps; all IDs are unique")
for label in checks:
    print("- " + label)
