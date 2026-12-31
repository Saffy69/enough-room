# Enough Room · Submission draft

**Track A · Native Spatial SDK**

**One-line pitch**  
See where a wheelchair turn catches, then test the smallest furniture move that leaves your chosen gap.

## The problem

A 66 cm wheelchair has 20 cm to spare on each side of a 106 cm doorway. That sounds generous. Inside our example dining room, the footrest strikes a sideboard just after the chair begins turning toward the table. Even a check of the start and end of each movement misses it.

## What we built

Enough Room lets someone explore that turn while seated. See the contact at full scale, shrink the room to a tabletop and drag the sideboard along a measured guide. A mint outline shows a candidate position. Tap the check to move the cabinet and replay the same route. The floor plan and buttons provide an alternative to spatial drag.

The interesting moment comes when you change chairs. For a 5 cm margin, moving the cabinet 14 cm works for the manual chair. The power chair still catches. At 24 cm both clear. Ask for 8 cm with the power chair and the app shows why it cannot verify that gap. The next constraint is the table.

## How it works

Kotlin and the PICO Native Spatial SDK render a room, a wheelchair with a separate footrest, and its swept footprint. A shared Java engine checks rotated rectangles along the path. It accounts for motion between samples and withholds a clearance claim if it cannot verify separation. The build packages results for all 73 permitted cabinet positions per chair. Spatial dragging, changing the margin and comparing chairs work offline.

OpenAI Codex assisted with implementation, analysis of the geometry, regression tests and the browser walkthrough. The clearance decisions are deterministic. The app sends no room measurements to an AI service.

## What we know and what comes next

The model uses one synthetic room, a prescribed pivot and two example chairs. The [verification record](verification.md) documents the host-side tests. The APK still requires a supported PICO runtime check. The next study would let wheelchair users choose a meaningful route, measure it together and compare the spatial view with a dimensioned drawing. The prototype cannot certify a home or predict how a particular person steers.

## Before publishing

- Record a supported PICO run using the [capture guide](pico-test-and-capture.md). Replace the pending runtime statement only after recording results.
- Confirm eligibility, video hosting and submission rules on Devpost. Include the repository URL, 0.2.0 APK, installation instructions and the actual PICO demo link.
- Keep the synthetic-room label visible. Only include participant feedback or personal spaces with consent.
