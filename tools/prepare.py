"""Fetch only the pinned build inputs. Uses Python standard library, no Android device."""
from pathlib import Path
import argparse
import hashlib
import json
import shutil
import tempfile
import urllib.request

ROOT = Path(__file__).resolve().parents[1]


def files():
    tesseract = json.loads((ROOT / "third_party/ocr/dependencies.json").read_text(encoding="utf8"))
    scene = json.loads((ROOT / "third_party/scene-ocr/dependencies.json").read_text(encoding="utf8"))
    records = tesseract["components"]
    yield "third_party/ocr/tesseract4android-4.9.0.aar", records[0]
    yield "app/src/main/assets/ocr/chi_sim.traineddata", records[1]
    for path, digest in scene["sha256"].items():
        if path.endswith("characters.json"):
            yield path, {"sha256": digest}
        else:
            yield path, next(d for d in scene["downloads"] if d["sha256"] == digest)


def matches(path, digest):
    return path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == digest


def prepare(path, entry, cache, check):
    target = ROOT / path
    if matches(target, entry["sha256"]):
        print("OK", path)
        return
    if check or "url" not in entry:
        raise SystemExit(f"Missing or damaged: {path}")
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
        staged = Path(tmp) / target.name
        if cache:
            shutil.copyfile(cache / path, staged)
        else:
            print("Downloading", entry["url"], flush=True)
            with urllib.request.urlopen(entry["url"], timeout=120) as remote, staged.open("wb") as out:
                shutil.copyfileobj(remote, out)
        if not matches(staged, entry["sha256"]):
            raise SystemExit(f"Checksum mismatch: {path}. Existing files unchanged.")
        staged.replace(target)
    print("Verified", path)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group()
    source.add_argument("--from-dir", type=Path, help="Local cache with the same relative paths")
    source.add_argument("--check", action="store_true", help="Only verify files, no network")
    args = parser.parse_args()
    for name, record in files():
        prepare(name, record, args.from_dir, args.check)
