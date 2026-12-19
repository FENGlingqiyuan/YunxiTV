"""Complete the en/ja/ko/ru/zh-TW dictionaries from the full de/la key sets.

Uses MyMemory's free translation endpoint for the missing keys and for the
dynamic sentence patterns. Existing high-quality translations are preserved.
"""
import json
import pathlib
import re
import sys
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed

ROOT = pathlib.Path(__file__).resolve().parent.parent
I18N = ROOT / "app" / "src" / "main" / "assets" / "i18n"
PH = re.compile(r"\{\d+\}")


def post_batch(lines, target, retries=3):
    data = urllib.parse.urlencode({
        "q": "\n".join(lines), "langpair": "zh-CN|" + target,
        "de": "yunxi.tv.localization@example.com",
    }).encode()
    for attempt in range(retries):
        try:
            req = urllib.request.Request(
                "https://api.mymemory.translated.net/get", data=data,
                headers={"User-Agent": "Mozilla/5.0 YunxiTV-localization"},
            )
            obj = json.loads(urllib.request.urlopen(req, timeout=45).read().decode("utf-8", "replace"))
            if obj.get("quotaFinished"):
                return None
            out = obj.get("responseData", {}).get("translatedText", "").split("\n")
            if len(out) == len(lines):
                return [x.strip() for x in out]
        except Exception as exc:  # noqa: BLE001
            print("retry", type(exc).__name__, flush=True)
        time.sleep(1.2 * (attempt + 1))
    return None


def translate_segments(segments, target):
    todo = [s for s in segments if s.strip()]
    unique = list(dict.fromkeys(todo))
    print(target, "segments", len(unique), flush=True)
    result = {}
    batch_size = 10
    batches = [unique[i:i + batch_size] for i in range(0, len(unique), batch_size)]
    with ThreadPoolExecutor(max_workers=2) as pool:
        futures = {pool.submit(post_batch, b, target): b for b in batches}
        done = 0
        for fut in as_completed(futures):
            batch = futures[fut]
            out = fut.result()
            done += 1
            if out is None:
                # Fall back to per-line requests so one bad line cannot spoil a batch.
                out = []
                for line in batch:
                    one = post_batch([line], target, retries=4)
                    out.append(one[0] if one else line)
            for a, b in zip(batch, out):
                result[a] = b
            if done % 5 == 0 or done == len(batches):
                print(target, "batches", done, "/", len(batches), flush=True)
    return result


def main():
    targets = sys.argv[1:] or ["en", "ja", "ko", "ru", "zh-TW"]
    ref = json.loads((I18N / "de.json").read_text(encoding="utf-8"))
    for target in targets:
        base_name = target + ".json"
        base = json.loads((I18N / base_name).read_text(encoding="utf-8"))
        exact = dict(base.get("exact", {}))
        missing_keys = [k for k in ref["exact"] if k not in exact]
        src_patterns = [p["zh"] for p in ref["patterns"]]
        pieces = []
        for k in missing_keys:
            pieces.extend(k.split("\n"))
        for zh in src_patterns:
            pieces.extend(zh.split("\n"))
        tr = translate_segments(pieces, target)

        def tr_text(s):
            return "\n".join(tr.get(part, part) for part in s.split("\n"))

        for k in missing_keys:
            exact[k] = tr_text(k)

        patterns = []
        en_patterns = None
        if target != "en" and target != "zh-TW":
            en_final = I18N / "en.json"
            if en_final.exists():
                try:
                    en_patterns = {p["zh"]: p["tr"] for p in json.loads(en_final.read_text(encoding="utf-8")).get("patterns", [])}
                except Exception:
                    en_patterns = None
        for zh in src_patterns:
            t = tr_text(zh)
            if sorted(set(PH.findall(zh))) != sorted(set(PH.findall(t))):
                if target == "en":
                    t = zh
                elif en_patterns and zh in en_patterns:
                    t = en_patterns[zh]
                else:
                    t = zh
            patterns.append({"zh": zh, "tr": t})
        final = I18N / (target + ".json")
        final.write_text(json.dumps({"exact": exact, "patterns": patterns}, ensure_ascii=False, indent=2), encoding="utf-8")
        print("WROTE", final.name, "exact", len(exact), "patterns", len(patterns), flush=True)


if __name__ == "__main__":
    main()
