# PICO test and capture guide

## Run the demo

Install the [0.2.0 APK](../deliverables/enough-room-0.2.0-debug.apk) using the [ADB commands in the README](../README.md#install-on-a-compatible-pico-target). Stay seated, keep the physical area clear and stop if the view is uncomfortable. Use the panel buttons if the stage or a gesture is unavailable. Record any fallback used.

## Target check

Use a supported PICO headset or the official PICO emulator. Record the target model, PICO OS or emulator version, date, package version, and APK checksum with the results. Run the checklist on each target used in the submission.

| Check | Expected result |
|---|---|
| Install and cold launch | Enough Room opens to the plan with both chair profiles and usable controls. It works without a network connection. |
| Open, close, reopen | Opening yields a 3D room and usable controls. Closing and reopening three times preserves the chosen chair and furniture position, with no duplicate model or accumulating errors. System dismissal returns control to the panel. |
| Seated use | The user can see and operate the controls, watch the door and turn, and switch views while staying seated. Note any occlusion or need to recenter. Stop if the view causes discomfort. |
| Spatial scale | Compare the 106 cm doorway and the 119 cm sideboard width with the known stage scale or a safe reference. Record whether the 34% tabletop scale looks consistent. The example seated viewpoint is a nominal offset. |
| Original manual replay | At 0 cm, the chair crosses the jambs then stops at the sideboard in the turn. **Show contact** puts the marker on the cabinet edge at footrest height. |
| Actual drag | Point at the sideboard body and use the target’s select-and-drag gesture. Moving along the guide increases the displayed distance. Reversing reduces it. Off-axis movement projects onto the guide. The range stops at 0 and 72 cm. Check both scales. |
| Suggested placement | At 0 cm with Manual and 5 cm, open the tabletop model. The mint outline and check show a 14 cm move. Tap the check. The chair should replay to the table. Compare with **Original** followed by **Replay at 14 cm**. |
| Change the chair | At 14 cm switch to Power. The footrest should hit. Use **+1** four times. The 18 cm setting should read “Too close to confirm”. Choose **Replay at 24 cm**. The chair should reach the table. |
| Unreachable margin | With Power, press **+1 cm** under comfort margin three times to reach 8 cm. The check should disappear. Select **Inspect best gap**. The sideboard should be at 26 cm, the marker at the table and the verdict tight, with 7 cm verified. |
| Exact comparison | At a 40 cm move, both profiles reach the table along the same path. Manual shows at least 16 cm and power at least 7 cm. **Original** restores the contact. |
| Margin | At 40 cm for power, raise the margin above the displayed supported minimum. The verdict becomes tight while replay still completes. Reduce the margin to 5 cm to return to clear. |
| Pause and view changes | Pause during playback. Switch between full scale and tabletop. The same pose and layout appear in both. Choose **Resume** and verify that the replay continues from that pose. |
| Sound | Cues start off. Enable sound, replay one blocked and one clear layout and compare the ending cues. Turn sound off and repeat. All information should remain available visually. |
| Display and input | Verify that the full panel fits, labels are legible, and the panel and scene use the intended input targets. Note which controller or hand input was tested. |

For diagnostics, collect `adb logcat -d -s EnoughRoom AndroidRuntime` after reproducing an issue. Record a short internal clip if the tester agrees. Before using personal spaces or participants on camera, obtain their separate permission.

## 75-second capture script

Capture the running PICO app on a supported headset or official emulator. Identify the target and label the room as synthetic. Keep the drag gesture and the exact-position button press in frame so viewers can distinguish them.

| Time | Action | Suggested narration |
|---|---|---|
| 0–10 s | Open the tabletop stage. Replay the original manual route. | “This doorway leaves twenty centimetres on each side. Can I get to my place at the table?” |
| 10–20 s | Stop at contact. Go full scale and point to the footrest. | “The door is fine. During the turn, the footrest catches the sideboard. If I only checked where the turn starts and ends, I’d miss it.” |
| 20–34 s | Return to tabletop. Drag briefly, restore Original and tap the check. | “I want five centimetres of space. Enough Room checks 73 sideboard positions. Fourteen centimetres is the smallest move that works for this chair.” |
| 34–48 s | Switch to Power without changing the layout. Replay at 24 cm. | “Same room, different chair. Now the footrest catches again. Moving the sideboard ten centimetres farther gives both chairs the gap.” |
| 48–62 s | Raise the margin to 8 cm. Inspect the best gap and show the ruler. | “What if I want eight? Moving the cabinet farther won’t verify that. The closest point is now at the table.” |
| 62–75 s | Return to the tabletop overview and show the plan. | “This is one modeled route. The next step is to measure a real room and test the maneuver with the person who uses it.” |

The [browser walkthrough](../deliverables/enough-room-browser-walkthrough.mp4) is suitable for explaining the geometry or rehearsing the story. Keep browser footage clearly labeled. Only report tests performed on the actual target.

## Submission logistics

The organizer’s [program site](https://picospaceprogram.com/), checked December 31, 2026, lists **February 1, 2027 at noon Pacific** as the deadline. It asks for a GitHub repository, APK, testing instructions, and demo video. It says the official emulator can be used for most prizes and lists four equally weighted criteria. The following evidence is relevant to Track A.

| Criterion | Evidence to show |
|---|---|
| Innovation | A route that clears endpoint checks, a mid-turn hit and different minimum moves for the same room. |
| Spatial experience design | A seated view of contact, tabletop editing, the suggested placement and direct drag alongside button controls. |
| Technical implementation | A continuous clearance bound, uncertainty handling, automated tests and a recorded cold launch on the named target. Describe AI-assisted development separately from runtime geometry. |
| Polish and presentation | The actual stage, legible results, optional feedback sounds, failure case and a concise video with captions. |

The linked [official rules](https://pico-space-program.devpost.com/rules) returned HTTP 403 from this workspace. Confirm the exact residency and team requirements, video length and hosting, account and Discord requirements, and award-specific terms there before submitting. The supplied brief calls for a public YouTube demo under three minutes. The local project has not been published or submitted.
