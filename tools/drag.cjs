"use strict";

// Derive a pointer trajectory from the rendered floor, not from slider events.
// Start on the cabinet face in tabletop mode or on its top in plan mode.
module.exports = async function drag(page, deltaCm, steps = 12, delay = 0) {
  const {from,to} = await page.evaluate(delta=>{
    const screen = document.querySelector(".plan-svg").getScreenCTM();
    const startX=bx+width/2+room.railDx*state.slide/room.railCm;
    const startY=by+(state.flat?depth/2:0)+room.railDy*state.slide/room.railCm;
    function at(n) {
      const point=project([startX+room.railDx*n/room.railCm,startY+room.railDy*n/room.railCm,.45]);
      return new DOMPoint(...point).matrixTransform(screen).toJSON();
    }
    return {from:at(0),to:at(delta)};
  },deltaCm);
  await page.mouse.move(from.x,from.y);
  if(delay) await page.waitForTimeout(600);
  await page.mouse.down();
  for(let step=1;step<=steps;step++) {
    const t=step/steps, eased=t*t*(3-2*t);
    await page.mouse.move(from.x+(to.x-from.x)*eased,from.y+(to.y-from.y)*eased);
    if(delay) await page.waitForTimeout(delay);
  }
  await page.mouse.up();
};
