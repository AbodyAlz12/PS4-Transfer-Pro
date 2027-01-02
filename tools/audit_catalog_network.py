#!/usr/bin/env python3
"""Network audit of all built-in PS4 PKG and cover URLs."""
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError
import json, re, sys, time

SOURCE = Path("app/src/main/java/com/abody/ps4transfer/MainActivity.kt")
OUT = Path("build/catalog-network-audit")
OUT.mkdir(parents=True, exist_ok=True)
source = SOURCE.read_text(encoding="utf-8")

entries = {}
for line in source.splitlines():
    m = re.search(r'Ps4AppEntry\("([^"]+)",\s*"([^"]*)".*?,\s*"([^"]*)"\)\s*,?\s*$', line)
    if m:
        app_id, name, pkg_url = m.groups()
        entries[app_id] = {"id": app_id, "name": name, "pkg": pkg_url}

start = source.find("private fun loadPs4AppCover")
end = source.find("private fun ", start + 20)
cover_section = source[start:end if end > start else len(source)]
covers = dict(re.findall(r'"([^"]+)"\s+to\s+"(https?://[^"]+)"', cover_section))

def probe(url, kind):
    if not url:
        return {"ok": False, "status": None, "error": "missing URL"}
    headers = {"User-Agent": "PS4-Transfer-Pro-Catalog-Audit/1.0", "Range": "bytes=0-1023"}
    try:
        req = Request(url, headers=headers, method="GET")
        with urlopen(req, timeout=25) as response:
            status = response.status
            data = response.read(1024)
            final_url = response.geturl()
            ctype = response.headers.get("Content-Type", "").lower()
            if not (200 <= status < 300):
                return {"ok": False, "status": status, "error": "non-success HTTP status", "final_url": final_url}
            if not data:
                return {"ok": False, "status": status, "error": "empty response", "final_url": final_url}
            if kind == "image":
                valid = (data.startswith(b"\x89PNG\r\n\x1a\n") or data.startswith(b"\xff\xd8\xff")
                         or data.startswith((b"GIF87a", b"GIF89a")) or (len(data) > 12 and data[:4] == b"RIFF" and data[8:12] == b"WEBP"))
                if not valid and not ctype.startswith("image/"):
                    return {"ok": False, "status": status, "error": "response is not a recognized image", "content_type": ctype, "final_url": final_url}
            return {"ok": True, "status": status, "content_type": ctype, "final_url": final_url}
    except HTTPError as e:
        return {"ok": False, "status": e.code, "error": str(e.reason)}
    except Exception as e:
        return {"ok": False, "status": None, "error": f"{type(e).__name__}: {e}"}

tasks = []
for app_id, app in entries.items():
    tasks.append((app_id, "pkg", app["pkg"]))
    tasks.append((app_id, "image", covers.get(app_id, "")))

results = []
with ThreadPoolExecutor(max_workers=12) as pool:
    futures = {pool.submit(probe, url, kind): (app_id, kind, url) for app_id, kind, url in tasks}
    for future in as_completed(futures):
        app_id, kind, url = futures[future]
        result = future.result()
        results.append({"id": app_id, "name": entries[app_id]["name"], "kind": kind, "url": url, **result})

results.sort(key=lambda x: (x["id"], x["kind"]))
failed = [r for r in results if not r["ok"]]
summary = {
    "checked_at_utc": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
    "catalogue_entries": len(entries),
    "cover_urls_found": sum(bool(covers.get(i)) for i in entries),
    "checks_total": len(results),
    "passed": len(results) - len(failed),
    "failed": len(failed),
    "results": results,
}
(OUT / "report.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
lines = ["# PS4 catalogue network audit", "", f"- Entries: {len(entries)}", f"- Cover URLs: {summary['cover_urls_found']}", f"- Checks: {len(results)}", f"- Passed: {summary['passed']}", f"- Failed: {len(failed)}", "", "| App ID | Name | Type | HTTP | URL | Error |", "|---|---|---|---:|---|---|"]
for r in failed:
    lines.append(f"| {r['id']} | {r['name']} | {r['kind']} | {r.get('status') or '-'} | {r['url']} | {r.get('error','')} |")
(OUT / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
print("\n".join(lines))
if len(entries) != 150:
    print(f"ERROR: expected 150 catalogue entries, found {len(entries)}", file=sys.stderr)
    sys.exit(2)
if summary["cover_urls_found"] != 150:
    print(f"ERROR: expected 150 cover URLs, found {summary['cover_urls_found']}", file=sys.stderr)
    sys.exit(2)
if failed:
    print(f"NETWORK AUDIT FAILED: {len(failed)} broken URL(s); see build/catalog-network-audit/report.md", file=sys.stderr)
    sys.exit(1)
print("NETWORK AUDIT PASSED: all 150 PKG and 150 cover URLs responded successfully.")
