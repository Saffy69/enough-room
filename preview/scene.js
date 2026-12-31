const id = name => document.getElementById(name);
const svg = document.querySelector(".plan-svg");
const state = {chair:0, slide:0, margin:room.comfort, progress:0, playing:false, paused:false,
  frame:0, drag:null, flat:false, sweep:true};
const profile = () => room.chairs[state.chair];
const report = () => profile().reports[state.slide];
const plan = () => profile().plans[state.margin];
const stopAt = () => report()[5] ? report()[2] : 1;
const clamp = (v,a,b) => Math.max(a,Math.min(b,v));
const [start,pivot,,goal] = room.route;
const table = room.fixtures.find(r=>r[0]==="table");
const left = room.fixtures.find(r=>r[0]==="left-jamb")[4];
const right = room.fixtures.find(r=>r[0]==="right-jamb")[2];
const [, ,bx,by,bx2,by2] = room.sideboard;
const width = bx2-bx, depth = by2-by;
function pose(t) {
  const k = t <= room.approach ? 0 : t <= room.turnEnd ? 1 : 2;
  const breaks = [0,room.approach,room.turnEnd,1];
  const v = (t-breaks[k])/(breaks[k+1]-breaks[k]);
  return room.route[k].map((value,i)=>value+(room.route[k+1][i]-value)*v);
}
// Parallel projection of metre coordinates. The inverse floor transform is also
// used for dragging so that pointer motion has the same meaning in either view.
function floorMatrix() {
  return new DOMMatrix(state.flat ? [100,0,0,-100,149,388] : [121,24,35,-83,34,350]);
}
let floor = floorMatrix();
function project([x,y,h=0]) {
  const p = floor.transformPoint({x,y});
  return [p.x,p.y-(state.flat?0:h*91)];
}
const f = n=>Math.round(n*10)/10;
const xy = p=>project(p).map(f).join(",");
const poly = (ps,fill,attrs="")=>'<polygon points="'+ps.map(xy).join(" ")+'" fill="'+fill+'" '+attrs+'/>';
const path = (ps,color,weight=1,attrs="")=>'<polyline points="'+ps.map(xy).join(" ")+'" fill="none" stroke="'+color+'" stroke-width="'+weight+'" stroke-linejoin="round" stroke-linecap="round" '+attrs+'/>';
function corners(x,y,w,d,z=0) { return [[x,y,z],[x+w,y,z],[x+w,y+d,z],[x,y+d,z]] }
const rect = (x,y,w,d,z,fill,attrs)=>poly(corners(x,y,w,d,z),fill,attrs);
function dot(p,r,fill,attrs="") {
  return '<circle cx="'+xy(p).split(",")[0]+'" cy="'+xy(p).split(",")[1]+'" r="'+r+'" fill="'+fill+'" '+attrs+'/>';
}
function disc(x,y,z,r,color,attrs="") {
  return poly(Array.from({length:36},(_,i)=>[x+Math.cos(i*Math.PI/18)*r,y+Math.sin(i*Math.PI/18)*r,z]),color,attrs);
}
function solid(base,h,top,front,side) {
  const cap=base.map(([x,y,z])=>[x,y,z+h]);
  let sides="";
  if (!state.flat) for (let i=0;i<4;i++) {
    const j=(i+1)%4;
    if (project(base[i])[0]<project(base[j])[0]) sides+=poly([base[i],base[j],cap[j],cap[i]],i%2?side:front);
  }
  return sides+poly(cap,top);
}
const box = (x,y,w,d,z,...args)=>solid(corners(x,y,w,d,z),...args);
function label(point,text,dx,dy,color="#fffefa",ink="#183b32") {
  const [x,y]=project(point);
  const size = window.innerWidth<=540 ? 23 : window.innerWidth<=1050 ? 18 : 15;
  const w = text.length*size*.55+22, h=size+15;
  const cx=clamp(x+dx,w/2+3,757-w/2), cy=clamp(y+dy,h/2+3,502-h/2);
  return `<g transform="translate(${f(cx)} ${f(cy)})" pointer-events="none">
    <path d="M0 0 L${f(x-cx)} ${f(y-cy)}" stroke="${color}" stroke-width="2"/>
    <rect x="${-w/2}" y="${-h/2}" width="${w}" height="${h}" rx="${h/2}" fill="${color}"/>
    <text text-anchor="middle" dy=".34em" fill="${ink}">${text}</text></g>`;
}
function buildPlan() {
  floor=floorMatrix();
  const W=room.width,D=room.depth;
  let ground=rect(-.12,-.22,W+.24,D+.21,0,"#071e19",'opacity=".55" filter="url(#shadow)"')
    +box(-.1,-.1,W+.2,D+.2,-.11,.11,"url(#ground)","#aa987e","#8d816f")
    +box(left,-1.09,right-left,1.1,-.09,.09,"#e2d6b9","#a99b83","#9b917b");
  if (state.flat) {
    for (let x=.5;x<W;x+=.5) ground+=path([[x,0],[x,D]],"#d4ccb7");
    for (let y=.5;y<D;y+=.5) ground+=path([[0,y],[W,y]],"#d4ccb7");
  } else {
    for (let i=0;i<18;i++) {
      const y=D*i/18;
      ground+=rect(0,y,W,D/18,0,i%3===0?"#d0ae79":"#fff",'opacity=".13"')
        +path([[0,y],[W,y]],"#b0976a",.7,'opacity=".33"');
      for(let x=.4+(i*1.17)%1.55;x<W;x+=1.66) ground+=path([[x,y],[x,y+D/18]],"#b0976a",.8,'opacity=".36"');
    }
  }
  const wall = ([name,,x,y,x2,y2])=>box(x,y,x2-x,y2-y,0,name.endsWith("jamb")?.16:.245,"#fffdf0","#c1bfae","#a4ae9f");
  ground+=room.fixtures.filter(r=>["back-wall","left-wall"].includes(r[0])).map(wall).join("");
  ground+=path([[left,0],[right,0]],"#385d50",2,'stroke-dasharray="4 5"');
  id("fixed").innerHTML=ground;
  id("front").innerHTML=room.fixtures.filter(r=>r[0].endsWith("jamb")||r[0]==="right-wall").map(wall).join("")
    +label([right,-.13],Math.round((right-left)*100)+" cm door",state.flat?103:122,48,"#173d35","#f8f6e6");
  let footprints="";
  for (let i=0;i<=110;i++) {
    const p=pose(i/110);
    for(const [,,x,y,x2,y2] of profile().parts)
      footprints+=poly(localBox(p,x,y,x2-x,y2-y),"#37a983");
  }
  id("sweep").innerHTML=footprints;
  id("sweep").setAttribute("opacity",".31");
  id("route").innerHTML=path([start,pivot,goal],"#206750",3,'stroke-dasharray="6 8"')
    +dot(goal,9,"#18725a",'stroke="white" stroke-width="3"')+dot(goal,3,"white");
  const [,,x,y,x2,y2]=table;
  let dining=rect(x-.06,y-.12,x2-x+.06,y2-y+.1,0,"#473925",'opacity=".27" filter="url(#shadow)"');
  for(const a of [x+.06,x2-.15]) for(const b of [y+.06,y2-.15])
    dining+=box(a,b,.09,.09,0,.7,"#9b7352","#886343","#75523b");
  dining+=box(x,y,x2-x,y2-y,.69,.1,"url(#wood)","#b17a51","#8e603d");
  for(let i=1;i<=6;i++) dining+=path([[x+i*.15,y,.791],[x+i*.15,y2,.791]],"#b28156",.9,'opacity=".38"');
  for(const [a,b] of [[x+.25,pivot[1]],[x2-.24,pivot[1]+.4],[x2-.24,pivot[1]-.35]]) {
    dining+=rect(a-.18,b-.243,.36,.486,.792,"#577d6d")
      +disc(a,b-.018,.8,.127,"#344e43")+disc(a,b,.81,.13,"#fffef3")
      +disc(a,b,.813,.093,"#e9e2cf")+disc(a,b,.815,.08,"#f9f9ed")
      +path([[a-.08,b-.179,.8],[a+.08,b-.179,.8]],"#f4e4ca",2.3);
  }
  dining+=disc(x+.31,y2-.23,.80,.117,"#856741")+disc(x+.31,y2-.23,.83,.12,"#f8f4da");
  for (const [u,v,c] of [[.27,.20,"#ec7643"],[.36,.24,"#a3b54e"],[.29,.28,"#efac36"]])
    dining+=dot([x+u,y2-v,.85],5.3,c);
  id("furniture").innerHTML=dining;
  id("front").insertAdjacentHTML("beforeend",label([x2-.01,pivot[1],.8],"Table",state.flat?105:51,-18,"#fffdf3"));
}
function cabinet() {
  const x=bx+room.railDx*state.slide/room.railCm, y=by+room.railDy*state.slide/room.railCm;
  const z=.82, mid=x+width/2, edge=y+depth;
  let shape=path([[bx+width/2,by+depth/2],[bx+width/2+room.railDx,by+depth/2+room.railDy]],"#a8562f",3,'stroke-dasharray="4 5"')
    +rect(x-.05,y-.12,width+.07,depth+.1,0,"#4d301a",'filter="url(#shadow)" opacity=".32"')
    +box(x+.035,y+.02,width-.07,depth-.05,0,.09,"#a26a41","#805235","#71452a")
    +box(x,y,width,depth,.09,.69,"#f8bb80","#ca7846","#a85b36");
  if(!state.flat) for(let i=0;i<3;i++) {
    const a=x+i*width/3;
    shape+=poly([[a+.013,y,.117],[a+width/3-.013,y,.117],[a+width/3-.013,y,.746],[a+.013,y,.746]],i===1?"#e3935b":"#e99b64")
      +path([[a+.14,y,.649],[a+.25,y,.649]],"#704329",3.6);
  }
  shape+=box(x,y,width,depth,.78,.04,"url(#oak)","#f6b678","#b57042");
  if (!state.flat) {
    shape+=box(x+.68,y+.09,.265,.19,z,.048,"#2e695c","#214638","#1b4839")
      +box(x+.69,y+.10,.24,.18,z+.05,.042,"#f9e5bf","#e8d2ac","#e4c498");
    const pot=[x+.185,y+.19,z];
    shape+=disc(...pot,.12,"#9c643a")+disc(pot[0],pot[1],z+.08,.105,"#f3e4c7");
    for(let i=0;i<12;i++) {
      const a=i*2.4,r=.10+i*.006;
      shape+=poly([[pot[0],pot[1],1],[pot[0]+Math.cos(a)*r,pot[1]+Math.sin(a)*r,1.06+i%3*.05],
        [pot[0]+Math.cos(a+.86)*.075,pot[1]+Math.sin(a+.86)*.075,.91]],["#21644b","#3f8956","#77a553"][i%3]);
    }
  }
  const anchor=[mid,edge,z];
  shape+=label(anchor,"Sideboard",state.flat?47:61,-31,"#ffddb2","#58331d");
  id("cabinet-drag").innerHTML=shape;
}
function local(p,x,y,h=0) {
  const c=Math.cos(p[2]),s=Math.sin(p[2]);
  return [p[0]+x*c+y*s,p[1]-x*s+y*c,h];
}
function localBox(p,x,y,w,d,h=0) { return corners(x,y,w,d,h).map(pt=>local(p,...pt)) }
function chairAt(p,hit) {
  const [base,toe]=profile().parts, [,,a,b,c,d]=base;
  const piece=(x,y,w,l,h,height,top,face,side)=>solid(localBox(p,x,y,w,l,h),height,top,face,side);
  const dark="#132f2a", frame="#36554e", seat="#267a62", rim="#98b8aa";
  let chair=poly(localBox(p,a-.02,b-.08,c-a+.05,d-b+.18),"#19362a",'opacity=".36" filter="url(#shadow)"');
  const wheel=(side,r,y)=>{
    const x=side*(c-.04), at=(i,scale=1,off=.045)=>local(p,x+side*off,y+Math.cos(i)*r*scale,r+Math.sin(i)*r*scale);
    if(state.flat) return piece(x-.04,y-r,.08,2*r,0,0,dark);
    const ring=(scale,off)=>Array.from({length:36},(_,i)=>at(i*Math.PI/18,scale,off));
    let result=poly(ring(1,-.04),dark)+poly(ring(1,.04),dark)
      +poly(ring(.82,.045),rim)+poly(ring(.72,.045),frame);
    if (r>.15) for(let i=0;i<10;i++) result+=path([at(0,0),at(i*Math.PI/5,.73)],rim,1.1);
    return result+dot(at(0,0),r*20,"#d8e4c7");
  };
  const r=state.chair ? .19 : .28;
  const frontSide=project(local(p,1,0))[1]>project(local(p,0,0))[1]?1:-1;
  const wheels=side=>wheel(side,r,b+r)+wheel(side,.078,d-.083);
  chair+=wheels(-frontSide)
    +piece(a+.08,b+.05,c-a-.16,d-b-.1,.145,.22,frame,dark,dark)
    +piece(toe[2],toe[3],toe[4]-toe[2],toe[5]-toe[3],.12,.038,hit?"#f15a32":"#427566",dark,dark)
    +path([local(p,toe[2],toe[5],.16),local(p,toe[4],toe[5],.16)],hit?"#ffcc9b":"#cdf4d9",2.5)
    +piece(a+.085,b+.085,c-a-.17,.54,.39,.1,"#409877",seat,"#174f42");
  for(const x of [a+.09,c-.135]) {
    chair+=piece(x,b+.135,.045,.31,.5,.13,frame,dark,dark)
      +piece(x-.01,b+.11,.065,.39,.63,.04,dark,dark,dark);
  }
  chair+=piece(a+.08,b+.05,c-a-.16,.075,.43,.45,"#60b499","#22634e",seat);
  if(!state.flat) {
    chair+=path([local(p,a+.1,b+.05,.77),local(p,c-.1,b+.05,.77)],"#469077",1.6);
    if(!state.chair) for(const x of [a+.10,c-.10]) {
      chair+=path([local(p,x,b+.05,.53),local(p,x,b+.05,.91),local(p,x,b,.91)],"#183e35",4);
    }
  }
  chair+=wheels(frontSide);
  return chair;
}
function renderPose() {
  const r=report(), t=state.progress, contact=r[5]&&t>=r[2]-1e-6;
  const closest=!r[5]&&Math.abs(t-r[2])<1e-6;
  const p=[r[3],r[4],.16], q=[r[7],r[8],.16];
  id("chair").innerHTML=chairAt(pose(t),contact);
  id("marker").setAttribute("visibility",contact?"visible":"hidden");
  id("closest").setAttribute("visibility",closest?"visible":"hidden");
  if(contact) id("marker").innerHTML=label(p,"Contact",-76,-71,"#be421e","#fff")
    +dot(p,18,"#ed562f",'opacity=".28"')+dot(p,10,"#de4724",'stroke="#fff6df" stroke-width="3"')+dot(p,3,"white");
  if(closest) id("closest").innerHTML=label(p,r[1]<=1e-9?"Uncertain":r[0]?"≥ "+r[0]+" cm":"Sub-cm gap",r[6]==="Table"?-20:-90,-85,"#104c40","#fff")
    +path([p,q],"#145648",6)+path([p,q],"#ccffac",3)+dot(p,4,"#114238")+dot(q,4,"#114238");
}
