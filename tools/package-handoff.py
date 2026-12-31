"""Assemble the local handoff from the checked distributables and project sources."""
import hashlib
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

root = Path(__file__).resolve().parents[1]
dest = root / "deliverables"
apk = dest / "enough-room-0.2.0-debug.apk"
video = dest / "enough-room-browser-walkthrough.mp4"
preview = root / "preview/index.html"
checksums = dest / "SHA256SUMS"
checksums.write_text("".join(
    f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {name}\n"
    for path, name in [(apk, apk.name), (video, video.name), (preview, "../preview/index.html")]
))

files = [apk, video, checksums]
files += [root / f for f in [".gitignore", "README.md", "gradlew", "gradlew.bat", "gradle.properties",
                            "settings.gradle.kts", "app/build.gradle.kts", "output/pdf/enough-room-floor-plan.pdf"]]
for directory in ["gradle/wrapper", "app/src", "geometry/src", "docs", "preview", "tools"]:
    files.extend(p for p in (root / directory).rglob("*")
                 if p.is_file() and not p.is_symlink() and p.suffix not in {".pyc", ".class"}
                 and p.name != ".DS_Store")

archive = dest / "enough-room-local-handoff.zip"
draft = archive.with_suffix(".zip.tmp")
with ZipFile(draft, "w", ZIP_DEFLATED) as bundle:
    for path in sorted(files):
        bundle.write(path, Path("EnoughRoom") / path.relative_to(root))
with ZipFile(draft) as bundle:
    if bundle.testzip() is not None:
        raise RuntimeError("Archive verification failed")
draft.replace(archive)
print(f"Packaged {len(files)} files in {archive}")
