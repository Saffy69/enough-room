function verdict(r) {
  if(r[5]) return {state:"blocked",title:"Blocked at the turn",mini:"Blocked",
    detail:"The "+r[5].toLowerCase()+" hits the "+r[6].toLowerCase()+" at "+(100*r[2]).toFixed(1)+"% of the route."};
  if(r[1]<=1e-9) return {state:"uncertain",title:"Too close to confirm",mini:"Uncertain",detail:"The model cannot verify a gap along the whole route."};
  const cm=r[0]?"At least "+r[0]+" cm":"Positive gap";
  if(r[1]+1e-9<state.margin/100) return {state:"tight",title:"Below your margin",mini:cm,detail:cm+" verified. Your target is "+state.margin+" cm."};
  return {state:"clear",title:"The turn clears",mini:cm,detail:cm+" along the route. Closest to the "+r[6].toLowerCase()+"."};
}
function write(name,value) {
  const el=id(name);
  if(el.textContent!==value) el.textContent=value;
}
function range(name,value,label) {
  const el=id(name);
  el.value=value;
  el.style.setProperty("--value",(100*value/el.max)+"%");
  el.setAttribute("aria-valuetext",label);
}
function offsets(n) {
  return +(n*room.railDx*100/room.railCm).toFixed(1)+" cm right · "+ +(n*room.railDy*100/room.railCm).toFixed(1)+" cm inward";
}
function settings() {
  const r=report(), result=verdict(r), target=plan();
  id("verdict").dataset.state=result.state;
  id("status-path").setAttribute("d",result.state==="blocked"?"M6 6l12 12M18 6 6 18":result.state==="clear"?"M4 12l5 5L20 6":"M12 5v9m0 5h.01");
  write("verdict-title",result.title);
  write("verdict-detail",result.detail);
  write("print-chair",profile().label);
  write("dimensions",profile().width+" × "+profile().length+" cm");
  write("margin-value",state.margin+" cm");
  write("slide-value",state.slide+" cm");
  write("offset",state.slide?offsets(state.slide):"0–"+room.railCm+" cm");
  range("slide",state.slide,state.slide+" centimeters from original");
  range("margin",state.margin,state.margin+" centimeter comfort margin");
  id("original").disabled=!state.slide;
  id("example").disabled=state.slide===room.demoSlide;
  id("manual").setAttribute("aria-pressed",state.chair===0);
  id("power").setAttribute("aria-pressed",state.chair===1);
  write("inspect",r[5]?"Show contact":"Closest point");
  write("plan-title",target.fits?"Smallest move · "+target.slide+" cm":"No move meets "+state.margin+" cm");
  write("plan-detail",target.fits?offsets(target.slide)+" from the original position.":
    target.slide<0?"No verified gap along this guide.":"The "+target.obstacle.toLowerCase()+" limits the best verified gap to "+target.cm+" cm. Moving the sideboard farther won’t help.");
  id("apply").hidden=target.slide<0;
  id("apply").querySelector("span").textContent=target.fits?"Replay at "+target.slide+" cm":"Inspect best gap";
  write("comparison-detail","Sideboard at "+state.slide+" cm · "+state.margin+" cm margin");
  id("results").innerHTML=room.chairs.map((chair,i)=>{
    const v=verdict(chair.reports[state.slide]), p=chair.plans[state.margin];
    return `<div class="result"><strong>${chair.label} · <span data-state="${v.state}" ${i===state.chair?'id="current"':''}>${v.mini}</span></strong>
      <small>${v.state==="tight"?"Below margin · ":""}${p.fits?"Smallest move "+p.slide+" cm":"No move meets this margin"}</small></div>`;
  }).join("");
  cabinet();
}
function playback() {
  const t=state.progress;
  renderPose();
  const phase = report()[5]&&t>=stopAt()-1e-6?"First contact":t===1?"At the table":t<=room.approach?"Approach":t<=room.turnEnd?"Right turn":"To the table";
  range("progress",Math.round(t*1000),phase+", "+Math.round(t*100)+" percent of route");
  write("phase",phase);
  write("percent",Math.round(t*100)+"%");
  write("replay-label",state.playing?"Pause":state.paused?"Resume":"Replay turn");
  id("play-icon").setAttribute("d",state.playing?"M4 3h3v10H4zM9 3h3v10H9z":"M4 2l10 6-10 6z");
}
function pause(resumable=false) {
  cancelAnimationFrame(state.frame);
  state.frame=0;
  state.playing=false;
  state.paused=resumable;
}
function inspect() {
  pause();
  state.progress=report()[2];
  playback();
}
function replay() {
  if(state.playing) { pause(true); playback(); return }
  const from=state.paused?state.progress:0;
  pause();
  if(matchMedia("(prefers-reduced-motion: reduce)").matches) {
    state.progress=stopAt(); playback(); return;
  }
  state.progress=from; state.playing=true;
  const startTime=performance.now(), limit=stopAt();
  function tick(time) {
    state.progress=clamp(from+(time-startTime)/6200,from,limit);
    if(state.progress>=limit) pause();
    else state.frame=requestAnimationFrame(tick);
    playback();
  }
  playback(); state.frame=requestAnimationFrame(tick);
}
function move(value) {
  const next=clamp(Math.round(value),0,room.railCm);
  if(next===state.slide) return;
  pause(); state.slide=next; state.progress=report()[2];
  settings(); playback();
}
function localPointer(event) {
  return new DOMPoint(event.clientX,event.clientY).matrixTransform(svg.getScreenCTM().inverse()).matrixTransform(floor.inverse());
}
const handle=id("cabinet-drag");
handle.addEventListener("pointerdown",event=>{
  if(event.button!==0||state.drag) return;
  event.preventDefault();
  state.drag={pointer:event.pointerId,from:localPointer(event),slide:state.slide,transform:svg.getScreenCTM().inverse()};
  handle.setPointerCapture(event.pointerId);
});
handle.addEventListener("pointermove",event=>{
  if(event.pointerId!==state.drag?.pointer) return;
  const {from,slide,transform}=state.drag;
  const to=new DOMPoint(event.clientX,event.clientY).matrixTransform(transform).matrixTransform(floor.inverse());
  const moved=((to.x-from.x)*room.railDx+(to.y-from.y)*room.railDy)/(room.railCm/100);
  move(slide+100*moved);
});
for(const name of ["pointerup","pointercancel","lostpointercapture"]) {
  handle.addEventListener(name,event=>{if(event.pointerId===state.drag?.pointer) state.drag=null});
}
function view(flat) {
  state.flat=flat;
  id("tabletop").setAttribute("aria-pressed",!flat);
  id("floor").setAttribute("aria-pressed",flat);
  write("room-size",room.width.toFixed(2)+" × "+room.depth.toFixed(2)+" m"+(flat?" · 50 cm grid":""));
  buildPlan(); cabinet(); playback();
}
for(const [index,name] of ["manual","power"].entries()) id(name).onclick=()=>{
  if(state.chair===index) return;
  state.chair=index;
  buildPlan(); settings(); inspect();
};
id("slide").oninput=event=>move(event.target.valueAsNumber);
id("margin").oninput=event=>{ state.margin=event.target.valueAsNumber; settings() };
id("progress").oninput=event=>{
  state.progress=clamp(event.target.valueAsNumber/1000,0,stopAt());
  pause(state.progress>0&&state.progress<stopAt()); playback();
};
id("apply").onclick=()=>{
  const target=plan();
  if(target.slide<0) return;
  pause(); move(target.slide);
  if(target.fits) replay(); else inspect();
  if(window.innerWidth<=830) svg.scrollIntoView({block:"center"});
};
id("tabletop").onclick=()=>view(false);
id("floor").onclick=()=>view(true);
id("show-sweep").onclick=()=>{
  state.sweep=!state.sweep;
  id("sweep").style.display=state.sweep?"":"none";
  id("show-sweep").setAttribute("aria-pressed",state.sweep);
};
id("example").onclick=()=>move(room.demoSlide);
id("original").onclick=()=>move(0);
id("inspect").onclick=inspect;
id("replay").onclick=replay;
id("help").onclick=()=>{
  if(state.playing) { pause(true); playback() }
  document.querySelector("dialog").showModal();
};
id("print").onclick=()=>window.print();
window.addEventListener("beforeprint",()=>{ if(state.playing){pause(true);playback()} });
window.addEventListener("resize",()=>view(state.flat));
id("slide").max=room.railCm;
view(false); settings(); inspect();
