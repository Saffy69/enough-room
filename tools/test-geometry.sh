#!/usr/bin/env bash
set -euo pipefail

project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
classes="$(mktemp -d)"
trap 'find "$classes" -depth -delete' EXIT
main="$project_root/geometry/src/main/java/org/enoughroom/core"
test="$project_root/geometry/src/test/java/org/enoughroom/core"
javac --release 17 -d "$classes" "$main/Room.java" "$main/Clearance.java" "$main/RailStudy.java" "$test/ClearanceTest.java"
java -Xmx192m -cp "$classes" org.enoughroom.core.ClearanceTest
