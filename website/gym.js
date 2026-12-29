/* Cable Gym: original, dependency-free 3D projection engine. */
(() => {
  const journey = document.querySelector('.gym-journey');
  const canvas = journey?.querySelector('canvas');
  if (!journey || !canvas || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const ctx = canvas.getContext('2d', {alpha:false});
  if (!ctx) return;
  const faces = [], signs = [];
  const color = (s) => [parseInt(s.slice(1,3),16),parseInt(s.slice(3,5),16),parseInt(s.slice(5,7),16)];
  const mul = (a,b) => a.map((v,i)=>v*b[i]);
  const clamp = (x,a,b) => Math.max(a,Math.min(b,x));
  const add = (verts,hex,shade=1,glow=false) => {
    const center = verts.reduce((o,p)=>o.map((v,i)=>v+p[i]/verts.length),[0,0,0]);
    const v=verts[1].map((x,i)=>x-verts[0][i]), w=verts[2].map((x,i)=>x-verts[0][i]);
    const n=[v[1]*w[2]-v[2]*w[1],v[2]*w[0]-v[0]*w[2],v[0]*w[1]-v[1]*w[0]];
    const d=Math.hypot(...n)||1; const normal=n.map(x=>x/d);
    faces.push({verts,base:color(hex),center,normal,shade,glow});
  };
  const box=(x,y,z,w,h,d,c,glow=false)=>{
    const l=x-w/2,r=x+w/2,b=y,t=y+h,f=z-d/2,k=z+d/2;
    const A=[l,b,f],B=[r,b,f],C=[r,t,f],D=[l,t,f],E=[l,b,k],F=[r,b,k],G=[r,t,k],H=[l,t,k];
    add([A,D,C,B],c,.92,glow);add([E,F,G,H],c,.62,glow);
    add([A,E,H,D],c,.75,glow);add([B,C,G,F],c,1.04,glow);
    add([D,H,G,C],c,1.24,glow);add([A,B,F,E],c,.5,glow);
  };
  function tube(a,b,r,hex,segments=8){
    const vector=b.map((v,i)=>v-a[i]);const len=Math.hypot(...vector);if(!len)return;
    const n=vector.map(x=>x/len);
    const ref=Math.abs(n[1])>.9?[1,0,0]:[0,1,0];
    const cr=(u,v)=>[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]];
    let u=cr(n,ref);let m=Math.hypot(...u);u=u.map(x=>x/m);const v=cr(n,u);
    const rings=[a,b].map(p=>Array.from({length:segments},(_,i)=>p.map((x,j)=>x+r*(Math.cos(i*2*Math.PI/segments)*u[j]+Math.sin(i*2*Math.PI/segments)*v[j]))));
    for(let i=0;i<segments;i++){let j=(i+1)%segments;add([rings[0][i],rings[0][j],rings[1][j],rings[1][i]],hex,.75+.35*Math.cos(i*2*Math.PI/segments));}
    add(rings[0].slice().reverse(),hex,.8);add(rings[1],hex,1);
  }
  const X=6.6,L=37,H=4.8;
  // Rubber floor in staggered square tiles, central graphite runway and red inlaid rails.
  for(let z=0;z<L;z+=2)for(let x=-X;x<X;x+=2.2){
    const k=Math.min(X,x+2.2),end=Math.min(L,z+2);
    const variation=((Math.round((x+X)/2.2)*17+z*13)%5)*2;
    const tones=['#242527','#27282a','#2a2b2d','#242528','#292a2c'];
    add([[x+.012,0,z+.012],[x+.012,0,end-.012],[k-.012,0,end-.012],[k-.012,0,z+.012]],tones[variation/2],1.05);
  }
  for(const x of [-1.65,1.65])box(x,.012,18.5,.045,.009,36.8,'#d72b32',true);
  // Wall bays alternate concrete and ribbed soundproof panels.
  for(let z=1;z<L;z+=2){
    for(const side of [-1,1]){
      const x=side*X;
      box(x,0,z,.20,H,1.99,(Math.floor(z/2)%3===1)?'#303033':'#242427');
      box(side*(X-.13),0,z,.09,.16,1.99,'#101114');
      box(side*(X-.12),4.03,z,.06,.045,1.94,'#93202a',true);
      if(Math.floor(z/2)%2===0)box(side*(X-.18),.15,z,.14,4.55,.09,'#444448');
    }
    // Ceiling bays and exposed crossbeams.
    box(0,H,z,X*2,.09,2,'#191a1c');
    if(z%4===1){
      box(0,H-.38,z,X*2,.31,.16,'#303034');
      for(const x of [-4.25,4.25])box(x,H-.48,z,3.8,.07,.17,'#e0e2e4',true);
    }
    for(const x of [-2,2])box(x,H-.25,z,.065,.09,1.9,'#90232b',true);
  }
  box(0,0,L+.08,X*2,H,.25,'#232326');
  box(0,.35,L-.16,11,3.8,.14,'#141416');
  for(const x of [-5.6,5.6])box(x,.35,L-.28,.06,3.8,.08,'#e5252a',true);
  const environmentCount=faces.length;
  // Contact patches keep the equipment grounded while the room geometry stays behind it.
  function contact(x,z,w,d){
    const verts=[[x-w/2,.006,z-d/2],[x-w/2,.006,z+d/2],[x+w/2,.006,z+d/2],[x+w/2,.006,z-d/2]];
    add(verts,'#111215',.92);faces[faces.length-1].contact=true;
  }
  function platform(x,z,rot=false){
    contact(x,z,3.03,1.85);
    const w=2.65,d=1.38;
    box(x,.025,z,w+.14,.12,d+.14,'#131416');
    box(x,.145,z,w,.16,d,'#333438');
    box(x,.29,z,w-.25,.04,d-.20,'#44454a');
    box(x,.22,z-d/2,.67,.055,.025,'#e5252a',true);
    for(const x2 of [x-1.08,x+1.08]){
      box(x2,.33,z,.18,.09,.25,'#77777c');
      tube([x2,.42,z],[x2,.99,z-.20],.017,'#9b9b9f',6);
      tube([x2-.135,1,z-.20],[x2+.135,1,z-.20],.055,'#b3b3b7',8);
    }
    for(let k=0;k<8;k++)box(x-w/2+.24+k*.32,.337,z,.018,.006,d-.35,'#242527');
  }
  function bench(x,z){
    contact(x,z,1.25,2.1);
    for(const zz of [z-.62,z+.62]){
      box(x,.035,zz,1.03,.10,.18,'#37383d');
      box(x,.12,zz,.11,.5,.13,'#505158');
    }
    box(x,.53,z,.18,.085,1.5,'#4e4f55');
    box(x,.63,z,.60,.14,1.88,'#202126');
    box(x,.78,z,.54,.022,1.82,'#333439');
    box(x,.64,z-.94,.52,.06,.035,'#b52f35',true);
  }
  function rack(x,z){
    contact(x,z,2.15,1.8);
    for(const sx of [-.78,.78]){
      for(const sz of [-.56,.56]){
        box(x+sx,.06,z+sz,.13,2.72,.13,'#505158');
        box(x+sx,.02,z+sz,.42,.09,.34,'#242529');
        for(let y=.4;y<2.66;y+=.23)box(x+sx,y,z+sz-.071,.036,.038,.006,'#101113');
      }
      box(x+sx,2.66,z,.14,.12,1.25,'#43444b');
    }
    box(x,2.63,z-.56,1.68,.15,.13,'#34353a');box(x,2.63,z+.56,1.68,.15,.13,'#34353a');
    tube([x-1.25,1.45,z-.7],[x+1.25,1.45,z-.7],.037,'#a4a4aa',10);
    for(const side of [-1,1]){
      const u=x+side*.97;
      tube([u-.09,1.45,z-.7],[u+.09,1.45,z-.7],.24,'#252629',12);
      tube([u+side*.14-.08,1.45,z-.7],[u+side*.14+.08,1.45,z-.7],.19,'#37383c',12);
    }
  }
  function dumbbells(x,z){
    contact(x,z,1.12,3.3);
    for(const zz of [z-1.48,z+1.48]){
      box(x,.03,zz,1.05,.10,.13,'#3b3c40');box(x,.1,zz,.10,1.18,.13,'#414247');
    }
    for(const y of [.5,1.06]){
      box(x,y,z,.81,.07,3.15,'#27282d');
      for(let j=0;j<7;j++){
        const zz=z-1.25+j*.42;
        tube([x,y+.17,zz-.13],[x,y+.17,zz+.13],.045,'#b5b5ba',6);
        for(const s of [-1,1])tube([x,y+.17,zz+s*.125-.065],[x,y+.17,zz+s*.125+.065],.12+.008*j,'#343539',8);
      }
    }
  }
  // Three spatial stations, each with a different training setup.
  platform(3.55,7.8);bench(4.05,10.05);rack(-4.3,8.5);
  platform(-3.9,16.3);platform(3.9,17.0);bench(-4.15,18.9);bench(4.1,19.5);
  dumbbells(-5.3,13.2);dumbbells(5.3,13.2);rack(4.1,24.5);bench(3.65,26.8);
  platform(-3.8,27.15);dumbbells(-5.3,24.5);
  // Dark wall monitor with glass bezel. Screen contents are first-party screenshots.
  function signPlane(x,y,z,w,h,angle,paint){
    const u=[Math.cos(angle),0,Math.sin(angle)];
    const p=(a,b)=>[x+u[0]*a,y+b,z+u[2]*a];
    const tile=document.createElement('canvas');tile.width=768;tile.height=384;
    const c=tile.getContext('2d');paint(c,tile);
    signs.push({points:[p(-w/2,h/2),p(w/2,h/2),p(w/2,-h/2),p(-w/2,-h/2)],tile,center:[x,y,z]});return tile;
  }
  function panel(label,subtitle,accent,src){
    return (c,tile)=>{
      const paint=(img)=>{
        c.fillStyle='#111216';c.fillRect(0,0,768,384);
        c.strokeStyle='#4b4d51';c.lineWidth=5;c.strokeRect(4,4,760,376);
        c.fillStyle=accent;c.fillRect(34,40,47,5);
        c.fillStyle='#d5d5d7';c.font='700 18px system-ui';c.fillText('CABLE / TRAINING',34,35);
        if(img){const h=290,w=h*img.width/img.height;c.drawImage(img,680-w,50,w,h);}
        c.fillStyle='#f8f8f9';c.font='800 52px system-ui';
        label.split('|').forEach((line,i)=>c.fillText(line,34,132+i*59));
        c.fillStyle='#a7a8ad';c.font='400 23px system-ui';c.fillText(subtitle,34,302);
        c.fillStyle=accent;c.fillRect(34,337,120,4);
      };paint();
      if(src){const img=new Image();img.onload=()=>{paint(img);invalidate()};img.src=src;}
    };
  }
  signPlane(6.44,2.42,8.8,3.9,1.95,-Math.PI/2,panel('TRAIN|YOUR WAY','Live load / reps / modes','#ec363c','/images/train.png'));
  signPlane(-6.43,2.43,17.2,4.1,2.05,Math.PI/2,panel('4 LIFTERS.|ONE SESSION.','Individual loads & profiles','#ec363c','/images/welcome.png'));
  signPlane(-6.43,2.42,27.8,4.3,2.15,Math.PI/2,panel('KNOW YOUR|PROGRESS.','History / strength / muscle map','#ec363c','/images/analytics.png'));
  signPlane(0,2.35,L-.34,8.9,4.05,0,(c)=>{
    c.fillStyle='#111215';c.fillRect(0,0,768,384);
    c.strokeStyle='#2d2e31';c.lineWidth=4;c.strokeRect(2,2,764,380);
    c.fillStyle='#f7f7f8';c.font='800 150px system-ui';c.textAlign='center';c.fillText('Cable.',384,207);
    c.fillStyle='#eb323b';c.fillRect(350,248,68,6);
    c.font='600 25px system-ui';c.fillStyle='#b4b4b9';c.fillText('OWN YOUR TRAINING',384,306);
  });
  // Scroll-driven virtual camera, damped so motion feels like a dolly.
  let W=1,Hh=1,ratio=1,target=0,position=0,frame=0,lastTime=0,visible=true;
  const stops=[[-2.8,1.85,.1,.13,-.02],[-.45,1.7,4.7,.45,-.08],[1.3,1.88,12.5,-.4,-.08],[1.5,2.08,21.0,-.34,-.03],[0,2.05,30.5,0,.0]];
  const smooth=t=>t*t*(3-2*t);
  function pose(s){
    const q=clamp(s,0,stops.length-1),i=Math.min(stops.length-2,Math.floor(q)),t=smooth(q-i);
    const p=stops[i].map((v,j)=>v+(stops[i+1][j]-v)*t);if(i===2){const lift=Math.sin(t*Math.PI);p[1]+=.8*lift;p[4]-=.13*lift;}return p;
  }
  const project=(v,f)=>({x:W*.5+v[0]*f/v[2],y:Hh*.5-v[1]*f/v[2]});
  const clip=(poly,near=.16)=>{
    const out=[];for(let i=0;i<poly.length;i++){const a=poly[i],b=poly[(i+1)%poly.length],ina=a[2]>=near,inb=b[2]>=near;if(ina)out.push(a);if(ina!==inb){const t=(near-a[2])/(b[2]-a[2]);out.push(a.map((x,j)=>x+(b[j]-x)*t));}}return out;
  };
  function drawTexture(tile,pp){
    const sw=tile.width,sh=tile.height;
    const src=[[0,0],[sw,0],[sw,sh],[0,sh]];
    function triangle(i,j,k){
      const [x0,y0]=src[i],[x1,y1]=src[j],[x2,y2]=src[k], a=pp[i],b=pp[j],d=pp[k];
      const den=x0*(y1-y2)+x1*(y2-y0)+x2*(y0-y1);if(Math.abs(den)<1)return;
      const coeff=(v0,v1,v2)=>[(v0*(y1-y2)+v1*(y2-y0)+v2*(y0-y1))/den,(v0*(x2-x1)+v1*(x0-x2)+v2*(x1-x0))/den,(v0*(x1*y2-x2*y1)+v1*(x2*y0-x0*y2)+v2*(x0*y1-x1*y0))/den];
      const X=coeff(a.x,b.x,d.x),Y=coeff(a.y,b.y,d.y);
      ctx.save();ctx.beginPath();ctx.moveTo(a.x,a.y);ctx.lineTo(b.x,b.y);ctx.lineTo(d.x,d.y);ctx.closePath();ctx.clip();ctx.transform(X[0],Y[0],X[1],Y[1],X[2],Y[2]);ctx.drawImage(tile,0,0);ctx.restore();
    }
    triangle(0,1,2);triangle(0,2,3);
  }
  function render(s){
    const [cx,cy,cz,yaw,pitch]=pose(s),sy=Math.sin(yaw),co=Math.cos(yaw),sp=Math.sin(pitch),cp=Math.cos(pitch);
    const transform=p=>{const x=p[0]-cx,y=p[1]-cy,z=p[2]-cz;const forward=x*sy+z*co;return [x*co-z*sy,y*cp-forward*sp,forward*cp+y*sp]};
    const f=Hh/(2*Math.tan((W/Hh<.9?85:63)*Math.PI/360));
    ctx.setTransform(ratio,0,0,ratio,0,0);ctx.fillStyle='#111215';ctx.fillRect(0,0,W,Hh);
    const draws=[];
    for(let faceIndex=0;faceIndex<faces.length;faceIndex++){
      const face=faces[faceIndex];
      const {normal,center}=face,front=normal[0]*(cx-center[0])+normal[1]*(cy-center[1])+normal[2]*(cz-center[2]);
      if(front<=.002)continue;
      const c=transform(center);if(c[2]<-3||c[2]>85)continue;
      const points=clip(face.verts.map(transform));if(points.length<3)continue;
      const projected=points.map(v=>project(v,f));if(projected.every(p=>p.x<0)||projected.every(p=>p.x>W)||projected.every(p=>p.y<0)||projected.every(p=>p.y>Hh))continue;
      draws.push({depth:points.reduce((a,p)=>a+p[2],0)/points.length,p:projected,face,layer:faceIndex<environmentCount?0:face.contact?1:3});
    }
    for(const sign of signs){const coords=sign.points.map(transform);if(coords.some(v=>v[2]<.25))continue;draws.push({depth:coords.reduce((a,p)=>a+p[2],0)/4-.02,p:coords.map(v=>project(v,f)),sign,layer:2});}
    draws.sort((a,b)=>a.layer-b.layer||b.depth-a.depth);
    for(const item of draws){
      if(item.sign){drawTexture(item.sign.tile,item.p);continue;}
      const {face,p,depth}=item;
      // Ambient overhead lighting and reddish pools near wall fixtures; mild atmospheric depth.
      const light=face.glow?1.18:face.shade*(1.09+.18*Math.cos(face.center[2]*Math.PI/4)+.22*Math.max(0,face.normal[1]));
      const fog=face.glow?Math.min(.25,depth*.007):Math.min(.48,depth*.012);
      const rgb=face.base.map((v,j)=>Math.round(clamp(v*light*(1-fog)+[16,17,20][j]*fog,0,255)));
      ctx.beginPath();ctx.moveTo(p[0].x,p[0].y);for(let i=1;i<p.length;i++)ctx.lineTo(p[i].x,p[i].y);ctx.closePath();
      ctx.fillStyle='rgb('+rgb.join(',')+')';ctx.fill();
      if(!face.glow){ctx.strokeStyle=ctx.fillStyle;ctx.lineWidth=.65;ctx.stroke();}
      else if(depth<20){ctx.save();ctx.shadowBlur=8;ctx.shadowColor='rgba('+rgb.join(',')+',.42)';ctx.fill();ctx.restore();}
    }
    const shade=ctx.createRadialGradient(W*.55,Hh*.46,Math.min(W,Hh)*.12,W*.55,Hh*.46,Math.max(W,Hh)*.72);
    shade.addColorStop(0,'rgba(5,5,7,0)');shade.addColorStop(1,'rgba(5,5,7,.43)');ctx.fillStyle=shade;ctx.fillRect(0,0,W,Hh);
  }
  function readScroll(){
    const rect=journey.getBoundingClientRect(),scrollLength=journey.offsetHeight-canvas.clientHeight;
    target=clamp(-rect.top/Math.max(1,scrollLength)*4,0,4);journey.style.setProperty('--gym-progress',String(target/4));journey.classList.toggle('gym-view-right',target>1.55&&target<3.55);invalidate();
  }
  function resize(){
    const b=canvas.getBoundingClientRect();W=Math.max(1,b.width);Hh=Math.max(1,b.height);ratio=Math.min(devicePixelRatio||1,W<700?1.4:1.55,Math.sqrt(2300000/(W*Hh)));canvas.width=Math.round(W*ratio);canvas.height=Math.round(Hh*ratio);readScroll();
  }
  function invalidate(){if(!frame&&visible)frame=requestAnimationFrame(tick)}
  function tick(now){frame=0;const dt=Math.min(.05,(now-lastTime)/1000||.016);lastTime=now;position+=(target-position)*(1-Math.exp(-dt*9));if(Math.abs(target-position)<.002)position=target;render(position);if(position!==target)invalidate();}
  // No JS / reduced motion remains a regular readable layout; no scroll trapping.
  journey.classList.add('gym-active');
  addEventListener('scroll',readScroll,{passive:true});addEventListener('resize',resize,{passive:true});
  if('IntersectionObserver' in window)new IntersectionObserver(([entry])=>{visible=entry.isIntersecting;if(visible){readScroll();invalidate();}else if(frame){cancelAnimationFrame(frame);frame=0;}},{rootMargin:'100px'}).observe(journey);
  resize();position=target;invalidate();
})();
