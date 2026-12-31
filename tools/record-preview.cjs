"use strict";

const drag = require("./drag.cjs");
const assert = require("node:assert/strict");
const { spawnSync } = require("node:child_process");
const { mkdtempSync, rmSync } = require("node:fs");
const { tmpdir } = require("node:os");
const { join, resolve } = require("node:path");
const { pathToFileURL } = require("node:url");
const { chromium } = require("playwright");

const width = 1440, height = 960;
const url = pathToFileURL(join(__dirname, "..", "preview", "index.html")).href;
const out = resolve(process.argv[2] || "deliverables/enough-room-browser-walkthrough.mp4");

async function run() {
  const scratch = mkdtempSync(join(tmpdir(), "enough-room-recording-"));
  try {
    const browser = await chromium.launch({ executablePath: process.env.CHROME });
    let videoPath;
    try {
      const context = await browser.newContext({
        viewport: { width, height },
        recordVideo: { dir: scratch, size: { width, height } },
        reducedMotion: "no-preference",
      });
      const page = await context.newPage();
      const errors = [], external = [];
      page.on("pageerror", error => errors.push(error.message));
      page.on("request", request => {
        if (!request.url().startsWith("file:")) external.push(request.url());
      });
      await page.goto(url);
      await page.addStyleTag({ content: `
        .mast { min-height: 55px }
        .intro { padding-block: 12px }
        .intro h1 { font-size: 2.7rem }
        .intro p { margin-top: 3px }
        .controls { gap: 14px; padding:18px }
        .comparison { margin-top: 12px; padding: 15px 24px }
        .foot { padding-block: 8px; }
        #capture-caption {
          position: fixed; bottom: 0; left: 0; right: 0; min-height: 78px;
          display: flex; align-items: center; gap: 20px; padding: 10px 50px;
          background: #193129; color: #f2f5ea; font-size: 1.22rem; z-index: 10;
        }
        #capture-step { color: #c7ebc9; font-size: .75rem; letter-spacing: .13em; font-weight: 750 }
        #capture-pointer {
          position: fixed; left: -25px; top: -25px; width: 20px; height: 20px;
          color: #193129; pointer-events: none; z-index: 11;
          filter: drop-shadow(0 1px 2px #142720aa);
        }` });
      await page.evaluate(() => {
        document.querySelector(".mast .tag").textContent = "Browser walkthrough · Synthetic room";
        const band = document.createElement("div");
        band.id = "capture-caption";
        band.innerHTML = '<span id="capture-step"></span><span id="capture-copy"></span>';
        document.body.append(band);
        const pointer = document.createElement("div");
        pointer.id = "capture-pointer";
        pointer.setAttribute("aria-hidden", "true");
        pointer.innerHTML = '<svg viewBox="0 0 20 20"><path d="M2 1.5v13l3.8-3.2 3 5.4 2.5-1.4-3-5.5 5.2-.2Z" fill="white" stroke="currentColor" stroke-width="1.3" stroke-linejoin="round"/></svg>';
        document.body.append(pointer);
        window.addEventListener("pointermove", e => {
          pointer.style.left = e.clientX + "px";
          pointer.style.top = e.clientY + "px";
        }, true);
      });
      const captions = [
        ["01   THE DOOR", "The wheelchair fits through the 106 cm door. Can it reach the table?"],
        ["02   THE TURN", "The footrest catches the sideboard partway through the turn."],
        ["03   THE PLAN", "Every endpoint looks clear. Checking the whole sweep reveals the collision."],
        ["04   MANUAL CHAIR", "Of 73 positions, a 14 cm move is the first to leave the requested 5 cm gap."],
        ["05   SAME LAYOUT", "Now try a power chair. Its longer footrest catches at the very same setting."],
        ["06   DRAG", "Drag the sideboard to 40 cm. Both chairs now clear the turn."],
        ["07   POWER CHAIR", "How far did we need to move it? Just 24 cm for this chair and margin."],
        ["08   THE LIMIT", "Ask for 8 cm. No sideboard position can verify that much clearance."],
        ["09   CLOSEST POINT", "The table now limits the gap. A different approach would need a new test."],
      ];
      const mark = index => page.evaluate(([step, caption]) => {
        document.querySelector("#capture-step").textContent = step;
        document.querySelector("#capture-copy").textContent = caption;
      }, captions[index]);
      const target = page.getByRole("button", { name: "Replay turn" });
      async function replay(expected, selector="#replay") {
        const rect = await page.locator(selector).boundingBox();
        assert.ok(rect);
        await page.mouse.move(rect.x + rect.width / 2, rect.y + rect.height / 2);
        await page.waitForTimeout(280);
        await page.mouse.down();
        await page.mouse.up();
        await page.getByRole("button", { name: "Pause" }).waitFor();
        await target.waitFor({ timeout: 8_500 });
        assert.equal(await page.locator("#phase").textContent(), expected);
      }

      await mark(0);
      assert.ok(await page.evaluate(() =>
        document.querySelector(".foot").getBoundingClientRect().bottom <
        document.querySelector("#capture-caption").getBoundingClientRect().top
      ), "caption stays below the preview content");
      await page.waitForTimeout(1700);
      await replay("First contact");
      await mark(1);
      await page.waitForTimeout(2700);

      await mark(2);
      await page.click("#floor");
      await page.waitForTimeout(3600);
      await page.click("#tabletop");
      await mark(3);
      await replay("At the table","#apply");
      assert.equal(await page.inputValue("#slide"),"14");
      await page.waitForTimeout(1000);
      await mark(4);
      await page.click("#power");
      assert.equal(await page.textContent("#phase"),"First contact");
      await page.waitForTimeout(4200);
      await mark(5);
      await drag(page,26,30,24);
      assert.equal(await page.inputValue("#slide"),"40");
      assert.equal(await page.textContent("#current"),"At least 7 cm");
      await page.waitForTimeout(2400);
      await mark(6);
      await replay("At the table","#apply");
      assert.equal(await page.inputValue("#slide"),"24");
      await mark(7);
      await page.locator("#margin").focus();
      for (let i=0; i<3; i++) {
        await page.keyboard.press("ArrowRight");
        await page.waitForTimeout(400);
      }
      assert.equal(await page.textContent("#plan-title"),"No move meets 8 cm");
      await page.waitForTimeout(2700);
      await mark(8);
      await page.click("#floor");
      await page.click("#apply");
      assert.equal(await page.getAttribute("#closest","visibility"),"visible");
      assert.equal(await page.textContent("#verdict-title"),"Below your margin");
      await page.mouse.move(16,height-12);
      assert.deepEqual(errors, []);
      assert.deepEqual(external, []);
      await page.waitForTimeout(4000);
      const recording = page.video();
      await context.close();
      videoPath = join(scratch, "walkthrough.webm");
      await recording.saveAs(videoPath);
    } finally {
      await browser.close();
    }
    const ffmpeg = spawnSync("ffmpeg", [
      "-hide_banner", "-loglevel", "error", "-y", "-i", videoPath,
      "-c:v", "libx264", "-crf", "18", "-pix_fmt", "yuv420p",
      "-movflags", "+faststart", "-an", out,
    ], { stdio: "inherit" });
    if (ffmpeg.error) throw ffmpeg.error;
    assert.equal(ffmpeg.status, 0, "FFmpeg transcode");
    console.log("Recorded " + out);
  } finally {
    rmSync(scratch, { recursive: true, force: true });
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
