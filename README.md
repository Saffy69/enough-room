# Enough Room

**A wheelchair can fit through the door and still miss dinner.** In this dining room, the chair clears the doorway and every endpoint of the route. Halfway through the maneuver, a footrest catches the sideboard. Enough Room shows where that happens and finds the smallest furniture move that meets a chosen gap.

[Open the offline demo](preview/index.html) · [Watch the 44-second browser walkthrough](deliverables/enough-room-browser-walkthrough.mp4) · [Download the PICO APK](deliverables/enough-room-0.2.0-debug.apk) · [PICO test and capture guide](docs/pico-test-and-capture.md) · [Submission draft](docs/submission.md)

![Offline browser demo showing a footrest striking the sideboard and a suggested 14 cm move](docs/browser-demo.png)

## Try it in a minute

Open `preview/index.html` directly in a browser after downloading it. Everything runs locally. On a compatible PICO runtime, open **Enough Room**, then **Open room**. The spatial stage starts at tabletop scale.

1. Choose **Manual**, **Original** and a **5 cm** comfort margin. **Replay turn** stops at the footrest contact. Switch between full scale and tabletop on PICO, or between tabletop and plan in the browser.
2. On PICO, tap the mint check above the suggested sideboard position. The **Replay at 14 cm** button does the same thing on either platform. The chair reaches the table.
3. Switch to **Power**. Leave the furniture where it is. The longer footrest now hits the sideboard. Try dragging the sideboard, then choose **Replay at 24 cm**. Both example chairs now meet the 5 cm margin.
4. Raise the margin to **8 cm** for the power chair. **Inspect best gap** shows why more sideboard movement cannot verify that request. The table now limits the gap. Use **Original** to restore the furniture.

The recommendation is measured from the original position along a single diagonal guide. Every centimetre of travel moves the sideboard 6 mm right and 8 mm inward. A 24 cm setting means a total displacement of 14.4 cm right and 19.2 cm inward.

| Sideboard travel | Manual chair, 66 × 99 cm | Power chair, 76 × 121 cm |
| --- | --- | --- |
| 0 cm | Blocked at 43.31% | Blocked at 41.71% |
| 14 cm | ≥ 5 cm | Blocked |
| 18 cm | ≥ 9 cm | Too close to confirm |
| 24 cm | ≥ 15 cm | ≥ 5 cm |
| 40 cm | ≥ 16 cm | ≥ 7 cm |

**Prototype scope.** The room, chairs and route are synthetic. The Android build and browser demo have been checked on the development host. The PICO runtime, spatial gestures, real-room measurements and wheelchair-user study are pending. This is a way to explore a layout before deciding what to measure. It cannot establish real-world safety or accessibility compliance.

## What makes this spatial

The PICO app uses Kotlin and the Native Spatial SDK. A seated viewer can examine the point of contact at full scale, then shrink the room to 34% to see the entire sweep and move the sideboard. The drag is transformed from world space to the room frame and projected onto the guide. A translucent outline and a tappable check show a proposed placement. A contact beacon rises above the furniture, and a gap marker connects the nearest points during inspection. The panel provides a non-drag alternative and optional sound cues.

The companion browser view uses a separate SVG renderer and the same Java geometry. Switch to **Plan** for the 50 cm grid. Keyboard users can adjust the sliders with arrow keys. Reduced motion skips to the end of each replay. **Print study** captures the selected chair, position, margin, result and comparison. For a physical scale drawing, use the [dimensioned A4 plan](output/pdf/enough-room-floor-plan.pdf) and [measurement guide](docs/measurement-and-study.md).

## Install on a compatible PICO target

Follow PICO’s [development environment setup](https://developer.picoxr.com/document/spatial-sdk/set-up-development-environment/) for a supported headset or official emulator. Use an ARM64-compatible runtime with Spatial SDK support and enable developer mode or debugging as the vendor directs. A standard Android emulator does not provide the PICO spatial runtime. The PICO CLI’s emulator diagnostic reported this Linux host as unsupported.

```sh
adb devices -l
adb install -r deliverables/enough-room-0.2.0-debug.apk
adb shell am start -n org.enoughroom.spatial/.LaunchActivity
```

Select a specific target with `adb -s SERIAL` if more than one is connected. The supplied APK uses a development signing key. A build signed with a different key cannot update it in place. Use the device’s normal uninstall flow only if you can discard the previously installed prototype.

## Build and verify

Use JDK 17, Gradle Wrapper 8.12, Android SDK Platform 35, and Android Build Tools 36.1.0. Set `ANDROID_HOME` to the Android SDK path or configure the SDK in Android Studio. The first build resolves Android, Kotlin, and PICO SDK 6.3.4 dependencies from the repositories in `settings.gradle.kts`. Once cached, add `--offline` when needed. On Windows, use `gradlew.bat`.

```sh
./gradlew :app:assembleDebug
./tools/test-geometry.sh
./tools/build-preview.sh
./tools/build-floor-plan.sh
```

The native build output is `app/build/outputs/apk/debug/app-debug.apk`. The shell tools require Bash, and the preview builder also uses Python 3. The browser regression uses Playwright and Chromium. With Playwright resolvable by Node and its Chromium installed, run `node tools/test-preview.cjs`. Set `CHROME` to use an existing Chromium executable and `PREVIEW_SCREENSHOTS` to save captures. Read [the build verification record](docs/verification.md) for the checks run against the handoff.

Edit `preview/source.html`, `preview/study.css`, `preview/scene.js` and `preview/controls.js`, then run `./tools/build-preview.sh`. The generated `preview/index.html` is the distribution file.

To regenerate the walkthrough, install Playwright’s FFmpeg dependency and make system FFmpeg available on your path. Run `node tools/record-preview.cjs` from the project root. The recording uses the live browser controls and labels the room as synthetic.

## How clearance works

[`Room.java`](geometry/src/main/java/org/enoughroom/core/Room.java) defines a 4.62 × 3.72 m room, a 106 cm opening, two chair footprints with separate footrests, and three route phases. [`Clearance.java`](geometry/src/main/java/org/enoughroom/core/Clearance.java) checks rotated chair rectangles against furniture and walls. It refines the first sampled overlap and uses an upper bound on movement between samples to give clear layouts a conservative minimum separation. The translucent footprints are a visual sampling of the sweep.

[`RailStudy.java`](geometry/src/main/java/org/enoughroom/core/RailStudy.java) evaluates all 73 integer-centimetre positions from 0 to 72 cm. It chooses the first verified position for a given margin. When none qualifies, it finds the maximum conservative bound and labels it below the request. Gradle builds and bundles the full reports so a drag only needs a lookup. The browser builder embeds reports and recommendations into a standalone HTML file.

A **blocked** route has a detected contact. **Too close to confirm** means no positive separation could be verified between samples. A **tight** route has a verified gap below the requested margin. **Clear** means the modeled route meets that margin. Reported centimetres round down. The ruler spans the nearest sampled points, so its geometric length can be slightly larger than the displayed guarantee.

The app models horizontal footprints. It treats the table footprint as solid and assumes idealized motion, including a fixed pivot. It cannot determine under-table fit, chair handling, effects of thresholds or floor slope, or a person’s preferred clearance. The stage’s nominal seated offset has yet to be checked on a headset. Keep physical movement outside the demo and verify room, chair, and route measurements before trying any change.
