#!/usr/bin/env bash
set -euo pipefail

project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
classes="$(mktemp -d)"
trap 'find "$classes" -depth -delete' EXIT
main="$project_root/geometry/src/main/java/org/enoughroom/core"
javac --release 17 -d "$classes" "$main/Room.java" "$main/Clearance.java" "$main/RailStudy.java" \
    "$project_root/tools/java/org/enoughroom/tools/PreviewData.java"
java -Xmx192m -cp "$classes" org.enoughroom.tools.PreviewData > "$classes/data.json"
python3 "$project_root/tools/draw-floor-plan.py" "$classes/data.json" "$project_root/docs/floor-plan.svg"
printf 'Built %s\n' "$project_root/docs/floor-plan.svg"
