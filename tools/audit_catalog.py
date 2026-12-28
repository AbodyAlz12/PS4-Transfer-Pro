#!/usr/bin/env python3
"""Static regression checks for the PS4 Transfer Pro app catalogue and requested removals."""
from pathlib import Path
import re
import sys

source_path = Path("app/src/main/java/com/abody/ps4transfer/MainActivity.kt")
source = source_path.read_text(encoding="utf-8")
server_path = Path("app/src/main/java/com/abody/ps4transfer/LocalPkgHttpServer.kt")
server = server_path.read_text(encoding="utf-8")

ids = re.findall(r'Ps4AppEntry\("([^"]+)"', source)
if len(ids) != 150:
    sys.exit(f"Catalogue audit failed: expected 150 built-in app entries, found {len(ids)}")
if len(set(ids)) != len(ids):
    duplicates = sorted({item for item in ids if ids.count(item) > 1})
    sys.exit("Catalogue audit failed: duplicate app IDs: " + ", ".join(duplicates))

checks = {
    "all app categories are generated from catalogue data":
        '(listOf("الكل") + all.map { it.category }' in source,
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
    "queue progress reads the title from the nested info column":
        "val infoView = nameView.getChildAt(1) as? LinearLayout" in source,
    "queue card updates both byte text and progress bar":
        "(cardView.getChildAt(2) as? ProgressBar)?.progress = percent" in source,
    "transfer speed uses a smoothed moving average":
        "(displayedSpeed * 0.65) + (measured * 0.35)" in source,
    "direct-install speed and ETA use bytes-per-second consistently":
        'String.format(Locale.US, "%.2f MB/s", speed / 1_048_576.0)' in source and
        "/ speed).toLong()" in source,
    "app cover cache persists to disk and retries failed requests":
        '"ps4-app-covers"' in source and "for (attempt in 0..2)" in source,
    "Arabic app descriptions use RTL and adaptive height":
        "View.TEXT_DIRECTION_FIRST_STRONG_RTL" in source and "maxLines = 3" in source,
    "settings button has a visible light-blue border":
        'Color.parseColor("#72C5FF")' in source,
    "What's New acknowledgement is version-scoped":
        '"whats_new_ack_version"' in source and "showWhatsNewIfNeeded()" in source,
    "navigation height adapts to larger system fonts":
        "LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)" in source,
    "PKG source errors preserve provider details and remediation":
        "تعذر فتح ملف PKG من مزود التخزين" in source,
    "direct-install server reports real source read failures":
        "private val onError: (String) -> Unit = {}" in server and
        "onError(e.message" in server,
    "direct-install progress is based on merged unique byte ranges":
        "coverage.entries.sumOf { it.value - it.key + 1L }" in server and
        "if (progressBytes > latestProgressBytes)" in server,
    "direct-install notification speed uses MB/s conversion":
        'String.format(Locale.US, "%.2f MB/s", speed / 1_048_576.0)' in source,
}
failed = [label for label, passed in checks.items() if not passed]
if failed:
    sys.exit("Catalogue audit failed:\n- " + "\n- ".join(failed))

print("PS4 Transfer Pro static audit passed:")
print(f"- {len(ids)} built-in apps; all IDs are unique")
for label in checks:
    print("- " + label)
