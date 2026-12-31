# Measurement and study guide

The shipped room is a synthetic example. This guide is for replacing it with one actual route and evaluating whether the prototype helps people make a furniture decision.

## Measure one meaningful route

Let a wheelchair user choose the start, the turning maneuver they would use, and their place at the table. Ask how they define an acceptable gap and whether their typical route changes with approach direction, attachments, or fatigue. Household members can measure or take notes if invited.

Record lengths in centimetres and uncertainty alongside each reading. Use the inside left corner of the entry wall as the floor-plan origin, with positive x to the right and positive y into the room. Repeat dimensions that would materially change the result, especially near the obstruction.

| Area | Record |
|---|---|
| Room | Interior width and depth, wall offsets and recesses, doorway opening at its narrowest installed width, door swing and handle, threshold, and any trim or protrusions. |
| Destination | Table outline, leg locations, under-table clearance, a clear stopping pose, and any occupied seating that must stay. The current engine treats the entire table outline as occupied. |
| Sideboard | Bounds at relevant heights including pulls, exact starting corners, available translation, and floor space needed once moved. Record both offsets for each candidate position. |
| Chair as used | Overall width and length, rear extent, footrest extent and height, front caster positions, accessories, and the likely pivot. Confirm dimensions with the participant in their usual configuration. |
| Chosen route | Start, rotation location or positions along the curve, end, heading at each point, and how the user would steer. Record alternative approaches only if they matter to the task. |
| Presentation | Nominal eye height if the participant chooses to share it, comfortable view distance, preferred input method, and the individual comfort margin. |

Transfer the floor plane to metres in [Room.java](../geometry/src/main/java/org/enoughroom/core/Room.java). Update stage visual details in [NativeRoom.kt](../app/src/main/java/org/enoughroom/spatial/NativeRoom.kt) and dimension labels in the floor-plan exporter and views when the layout changes. If the actual route requires a curved translation, additional turns, or rolling constraints, extend the path representation and its travel bound before making clearance claims. Update regression expectations from the new measurements. Check the model against annotated measure points before inviting a participant. Keep unknown or uncertain inputs visible.

## Ask wheelchair users to critique the workflow

An initial round with three to five volunteers can reveal usability issues. It is exploratory and cannot establish general effectiveness. Invite people who use manual or power chairs as applicable. Ask what setup is comfortable, offer a screen-based option, and let people stop at any time without explanation. Agree on compensation and recording preferences beforehand. A headset operator can follow participant instructions if direct input is uncomfortable. Record that assistance.

Start without the answer. Ask the participant where they would want to go, what needs measuring, what they think the contact marker means, and whether the suggested translation is feasible in their household. Ask them to choose a margin and explain it in their own words.

## Compare XR with the dimensioned drawing

Use the [printable drawing](../output/pdf/enough-room-floor-plan.pdf) for the example pilot and regenerate it for the measured room. Print at actual size and verify that the 1 m scale bar measures 33⅓ mm. Give the same room dimensions, chair outlines, pivot, starting position, movement guide, and chosen margin in both conditions. Let people use a ruler, the scale bar and the printed chair and sideboard cutouts for the floor-plan condition. The XR condition shows the animated sweep and contact marker. Offer an optional comparison with the interactive 2D preview, which shares the XR calculation, if you want to explore which benefits come from viewing in 3D.

Give the same task prompt in both conditions. “Your goal is to reach your place at the table. Identify what blocks this route and choose a position for the sideboard that leaves your chosen gap.” Ask participants to predict before checking. Record the chosen position before revealing any clearance result in the floor-plan condition. Alternate which condition a participant tries first. If the identical layout is repeated, record the order and treat the second attempt as subject to recall. Use independent, equivalent configurations only after verifying they present similar difficulty.

| Record | Definition |
|---|---|
| Obstruction found | The participant identifies the sideboard and what part of the chair contacts it during rotation. |
| Move usable in the model | Their proposed position is within the permitted range and meets the chosen margin according to the shared geometry. |
| Time and help | Time from prompt to a final proposed move and whether the participant requested help or used the setup alternative. |
| Preference and rationale | What made the obstruction easier to understand, what made the move easier to choose, and what each view omitted. |
| Setup and comfort | Input used, seated or screen setup, discomfort, effort, and any tasks skipped. |

Report counts with denominators, observations about task order, and individual comments only with permission. Include drawbacks in each condition and measurements that changed the outcome. Use participant codes and keep consent records separate. Keep the study voluntary, and do not ask anyone to attempt the modeled maneuver physically or move heavy furniture for the test.
