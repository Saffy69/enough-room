#!/usr/bin/env bash
set -euo pipefail

project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
classes="$(mktemp -d)"
trap 'find "$classes" -depth -delete' EXIT
main="$project_root/geometry/src/main/java/org/enoughroom/core"
javac --release 17 -d "$classes" "$main/Room.java" "$main/Clearance.java" "$main/RailStudy.java" \
    "$project_root/tools/java/org/enoughroom/tools/PreviewData.java"
java -Xmx192m -cp "$classes" org.enoughroom.tools.PreviewData > "$classes/data.json"
python3 - "$project_root/preview" "$classes/data.json" <<'PY'
import json
from pathlib import Path
import sys

preview, data = map(Path, sys.argv[1:])
source = (preview / "source.html").read_text()
for name, file in [("STYLE", "study.css"), ("SIMULATION", "scene.js"), ("CONTROLS", "controls.js")]:
    marker = f"/* {name} */"
    assert source.count(marker) == 1
    source = source.replace(marker, (preview / file).read_text())
raw = data.read_text().strip()
json.loads(raw)
marker = "/* ROOM_DATA */ null"
assert source.count(marker) == 1, "Expected a single data insertion point"
(preview / "index.html").write_text(source.replace(marker, raw))
PY
printf 'Built %s\n' "$project_root/preview/index.html"
