"use strict";

const drag = require("./drag.cjs");
const assert = require("node:assert/strict");
const { join } = require("node:path");
const { pathToFileURL } = require("node:url");
const { chromium } = require("playwright");

const url = pathToFileURL(join(__dirname, "..", "preview", "index.html")).href;
const layoutWidths = [320, 360, 600, 830, 850, 1024, 1280, 1600];
const title = page => page.locator("#verdict-title").textContent();
const phase = page => page.locator("#phase").textContent();

async function run() {
  const browser = await chromium.launch({ executablePath: process.env.CHROME });
  try {
    const errors = [], external = [];
    const page = await browser.newPage({ viewport: { width: 1280, height: 970 } });
    page.on("pageerror", e => errors.push(e.message));
    page.on("request", request => {
      if (!request.url().startsWith("file:")) external.push(request.url());
    });
    await page.goto(url);

    assert.equal(await title(page), "Blocked at the turn");
    assert.equal(await phase(page), "First contact");
    assert.equal(await page.locator("#marker").getAttribute("visibility"), "visible");
    await page.getByRole("button", { name: "Replay turn" }).click();
    await page.getByRole("button", { name: "Pause" }).waitFor();
    await page.getByRole("button", { name: "Replay turn" }).waitFor({ timeout: 7000 });
    assert.equal(await phase(page), "First contact");
    assert.equal(await page.locator("#progress").inputValue(), "433");

    await drag(page,40);
    assert.equal(await page.locator("#slide").inputValue(), "40");
    assert.equal(await title(page), "The turn clears");
    assert.equal(await page.locator("#original").isEnabled(), true);
    assert.equal(await page.locator("#current").textContent(), "At least 16 cm");
    assert.equal(await page.locator("#marker").getAttribute("visibility"), "hidden");
    await page.click("#floor");
    await drag(page,-26);
    assert.equal(await page.locator("#slide").inputValue(), "14");
    assert.equal(await page.locator("#current").textContent(), "At least 5 cm");
    assert.match(await page.innerText("#results"),/Power chair · Blocked/);
    await page.click("#tabletop");
    await page.click("#example");
    await page.click("#replay");
    await page.waitForTimeout(480);
    await page.getByRole("button", { name:"Pause" }).click();
    const paused = await page.inputValue("#progress");
    assert.ok(+paused > 20);
    await page.click("#floor");
    assert.equal(await page.inputValue("#progress"),paused);
    await page.getByRole("button", { name:"Resume" }).click();
    await page.waitForTimeout(150);
    assert.ok(+(await page.inputValue("#progress")) > +paused);
    await page.click("#inspect");

    await page.getByRole("button", { name: "Replay turn" }).click();
    await page.getByRole("button", { name: "Pause" }).waitFor();
    await page.getByRole("button", { name: "Replay turn" }).waitFor({ timeout: 8500 });
    assert.equal(await phase(page), "At the table");

    await page.getByRole("button", { name: "Closest point" }).click();
    assert.equal(await page.locator("#closest").getAttribute("visibility"), "visible");
    await page.getByRole("button", { name: "Power chair" }).click();
    assert.equal(await page.locator("#current").textContent(), "At least 7 cm");
    await page.getByRole("slider", { name: "Comfort margin" }).press("End");
    assert.equal(await title(page), "Below your margin");
    assert.match(await page.innerText("#plan-detail"),/table.*7 cm/);
    await page.click("#apply");
    assert.equal(await title(page),"Below your margin");
    assert.equal(await page.inputValue("#slide"),"26");
    assert.equal(await page.getAttribute("#closest","visibility"),"visible");
    await page.getByRole("slider", { name: "Comfort margin" }).press("Home");
    assert.equal(await title(page), "The turn clears");

    const slide = page.getByRole("slider", { name: "Sideboard move" });
    await slide.press("End");
    assert.equal(await slide.inputValue(), "72");
    await slide.press("Home");
    assert.equal(await title(page), "Blocked at the turn");
    await slide.press("ArrowRight");
    assert.equal(await slide.inputValue(), "1");
    await page.getByRole("button", { name: "Show contact" }).click();
    assert.equal(await phase(page), "First contact");

    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.getByRole("button", { name: "Try 40 cm" }).click();
    await page.getByRole("button", { name: "Replay turn" }).click();
    assert.equal(await phase(page), "At the table");
    await page.getByRole("button", { name: "Original" }).click();
    assert.equal(await slide.inputValue(), "0");
    await page.getByRole("button", { name: "Replay turn" }).click();
    assert.equal(await phase(page), "First contact");

    await page.reload();
    await page.getByRole("button", { name:"Replay at 14 cm" }).click();
    assert.equal(await page.inputValue("#slide"),"14");
    assert.equal(await phase(page),"At the table");
    await page.click("#power");
    assert.equal(await title(page),"Blocked at the turn");
    for(let i=0;i<4;i++) await slide.press("ArrowRight");
    assert.equal(await slide.inputValue(),"18");
    assert.equal(await title(page),"Too close to confirm");
    assert.match(await page.textContent("#closest"),/Uncertain/);
    await page.getByRole("button", { name:"Replay at 24 cm" }).click();
    assert.equal(await page.inputValue("#slide"),"24");
    assert.equal(await phase(page),"At the table");
    assert.equal(await title(page),"The turn clears");
    await page.click("#show-sweep");
    assert.equal(await page.isVisible("#sweep"),false);
    await page.click("#help");
    assert.ok(await page.isVisible("dialog"));
    await page.keyboard.press("Escape");
    assert.ok(!await page.isVisible("dialog"));
    const summary=await page.evaluate(()=>{
      const counts={blocked:0,clear:0,tight:0,uncertain:0};
      for(const i of [0,1]) {
        document.querySelector(i?"#power":"#manual").click();
        for(let n=0;n<=25;n++) {
          const margin=document.querySelector("#margin");
          margin.value=n;
          margin.dispatchEvent(new Event("input"));
          const first=profile().reports.findIndex(r=>!r[5] && r[1]>1e-9 && r[1]+1e-9>=n/100);
          if((plan().fits?plan().slide:-1)!==first) throw Error("Wrong suggested move");
          for(const r of profile().reports) counts[verdict(r).state]++;
        }
      }
      return counts;
    });
    assert.equal(summary.blocked+summary.clear+summary.tight+summary.uncertain,73*26*2);
    assert.ok(summary.blocked && summary.tight && summary.clear && summary.uncertain);
    await page.reload();
    for (const width of layoutWidths) {
      await page.setViewportSize({ width, height: 970 });
      const box = await page.evaluate(() => ({
        width: document.documentElement.clientWidth,
        scroll: document.documentElement.scrollWidth,
        room: document.querySelector(".room-card").getBoundingClientRect().toJSON(),
        settings: document.querySelector(".controls").getBoundingClientRect().toJSON(),
      }));
      assert.ok(box.scroll <= box.width, "no viewport overflow at " + width);
      if (width <= 830) assert.ok(box.room.bottom <= box.settings.top, "stacked at " + width);
      else assert.ok(box.room.right <= box.settings.left, "side by side at " + width);
    }

    if (process.env.PREVIEW_SCREENSHOTS) {
      await page.reload();
      for (const [label, width] of [["desktop", 1280], ["mobile", 360], ["tablet", 850]]) {
        await page.setViewportSize({ width, height: 970 });
        await page.screenshot({ path: join(process.env.PREVIEW_SCREENSHOTS, label + ".png"), fullPage: true });
      }
      await page.setViewportSize({ width: 1280, height: 970 });
      await page.getByRole("button", { name: "Try 40 cm" }).click();
      await page.getByRole("button", { name: "Replay turn" }).click();
      await page.screenshot({ path: join(process.env.PREVIEW_SCREENSHOTS, "clear.png"), fullPage: true });
    }
    assert.deepEqual(errors, []);
    assert.deepEqual(external, []);
    console.log("PASS — offline playback, resume, both drag views, 52 recommendations, 3,796 verdicts, keyboard, reduced motion and layouts at " + layoutWidths.join(", ") + " px.");
  } finally {
    await browser.close();
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
