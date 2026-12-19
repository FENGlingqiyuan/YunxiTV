"""Bulk-translate the shared UI dictionary with MyMemory (free, no API key).

Usage: python tools/mm_translate.py <target-code> [max-segments]
Reads en.json exact keys (Chinese source keys) and writes <target>-auto.json.
"""
import json
import pathlib
import sys
import threading
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed

ROOT = pathlib.Path(__file__).resolve().parent.parent
I18N = ROOT / "app" / "src" / "main" / "assets" / "i18n"


def post_batch(lines, target, retries=3):
    q = "\n".join(lines)
    data = urllib.parse.urlencode({"q": q, "langpair": "zh-CN|" + target}).encode("utf-8")
    last = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(
                "https://api.mymemory.translated.net/get", data=data,
                headers={"User-Agent": "Mozilla/5.0 YunxiTV-localization"},
            )
            raw = urllib.request.urlopen(req, timeout=45).read().decode("utf-8", "replace")
            obj = json.loads(raw)
            if obj.get("quotaFinished"):
                return None, True
            translated = obj.get("responseData", {}).get("translatedText", "")
            out = translated.split("\n")
            if len(out) == len(lines):
                return out, False
            last = f"line mismatch {len(lines)}->{len(out)}"
        except Exception as exc:  # noqa: BLE001
            last = f"{type(exc).__name__}: {exc}"
        time.sleep(1.5 * (attempt + 1))
    return [None] * len(lines), False


def main():
    target = sys.argv[1]
    limit = int(sys.argv[2]) if len(sys.argv) > 2 else 9999
    en = json.loads((I18N / "en.json").read_text(encoding="utf-8"))["exact"]
    need = []
    for key in en:
        for seg in key.split("\n"):
            if seg.strip() and seg not in need:
                need.append(seg)
    need = need[:limit]
    print("segments", len(need), flush=True)
    batch_size = 12
    batches = [need[i:i + batch_size] for i in range(0, len(need), batch_size)]
    result = {}
    failed = 0
    quota = False
    with ThreadPoolExecutor(max_workers=4) as pool:
        futures = {pool.submit(post_batch, b, target): b for b in batches}
        done = 0
        for fut in as_completed(futures):
            batch = futures[fut]
            out, q = fut.result()
            done += 1
            if q:
                quota = True
            if out and all(x is not None for x in out):
                for a, b in zip(batch, out):
                    result[a] = b.strip()
            else:
                failed += len(batch)
            if done % 4 == 0 or done == len(batches):
                print("batches", done, "/", len(batches), "translated", len(result), "failed", failed, "quota", quota, flush=True)
            if quota:
                break
    # Reconstruct full keys from translated segments where available.
    exact = {}
    for key, val in en.items():
        segs = key.split("\n")
        tr_segs = []
        for seg in segs:
            if seg in result:
                tr_segs.append(result[seg])
            else:
                tr_segs.append(seg)
        if any(seg in result for seg in segs):
            exact[key] = "\n".join(tr_segs)
    out_path = I18N / f"{target}-auto.json"
    out_path.write_text(json.dumps({"exact": exact, "patterns": []}, ensure_ascii=False, indent=2), encoding="utf-8")
    print("WROTE", out_path.name, "exact", len(exact), "quota", quota, "failed", failed, flush=True)


if __name__ == "__main__":
    main()
