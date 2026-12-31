# Verification record for 0.2.0

## Development host

| Check | Observed result |
|---|---|
| Android | Gradle 8.12 assembled the debug build offline using JDK 17, Android Platform 35, Build Tools 36.1.0 and PICO Spatial SDK 6.3.4. SDK metadata and read-only platform-tools warnings appeared during builds. |
| APK | Android Build Tools verified one v2 signer and 16 KiB zip alignment. Package `org.enoughroom.spatial`, version code 2, launch activity `org.enoughroom.spatial.LaunchActivity`, ABI `arm64-v8a`. The signing certificate digest matches the earlier 0.1.0 APK. |
| Generated data | The packaged MANUAL.bin and POWER.bin matched the generated assets byte for byte. Tests round-trip all 146 reports including coordinates and unrounded bounds. |
| Geometry | 276,888 checks passed. The suite tests phase boundaries, an independent finer sampling grid, the contact pair and witness, ruler endpoints, all furniture positions, and minimum or infeasible recommendations for both profiles at 0–25 cm margins. |
| Offline browser | Playwright and Chromium exercised contact and arrival, pause/resume across view changes, dragging in both projections, keyboard input, both chairs, reduced motion and the guide. The test covered 52 recommendations and 3,796 verdict combinations. No external requests or page errors occurred. Layout checks passed at 320, 360, 600, 830, 850, 1024, 1280 and 1600 px. |
| Presentation | Captioned browser recording, 44 seconds, 1440 × 960 H.264, silent. The capture script exercised the live controls and checked critical outcomes. FFmpeg decoded the file end to end and sampled frames were inspected. |

## Why the recommendation changes

All four phase boundaries are separated in the original room. During rotation, the manual footrest contacts the sideboard at 43.311% of replay (1.470 m, 2.448 m). The power footrest contacts it at 41.707% (1.470 m, 2.561 m).

| 5 cm request | Last insufficient move | First verified move | Gap at that move, rounded down |
|---|---|---|---|
| Manual | 13 cm | 14 cm | 5 cm |
| Power | 23 cm | 24 cm | 5 cm |

At 18 cm for the power chair, samples are separated but the continuous lower bound is non-positive. No clearance is claimed. At 26 cm and beyond the table limits the verified gap to 16 whole centimetres for manual and 7 for power. For a power chair requesting 8 cm, every tested move fails the margin check. That result applies only to these inputs and the built-in route.

## Reproduce the checks

Run the [build and test commands](../README.md#build-and-verify). To check the supplied APK, walkthrough and standalone demo, run the following from the project root.

```sh
(cd deliverables && sha256sum -c SHA256SUMS)
apk=deliverables/enough-room-0.2.0-debug.apk
tools="$ANDROID_HOME/build-tools/36.1.0"
"$tools/apksigner" verify --verbose "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
"$tools/aapt" dump badging "$apk"
ffmpeg -v error -xerror -i deliverables/enough-room-browser-walkthrough.mp4 -f null -
```

## Pending external checks

ADB listed no connected targets. The earlier PICO CLI diagnostic reported that its emulator does not support this Linux host. The new APK has not been installed or launched on PICO. Stage visibility, scale, tap and drag behavior, sound, panel fit and sustained performance need verification on a supported runtime. The walkthrough shows browser output only. No measured-room trial or participant session has been conducted. See the [device checklist](pico-test-and-capture.md) and [study protocol](measurement-and-study.md).
