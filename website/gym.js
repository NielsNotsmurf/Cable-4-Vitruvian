/* Cable Gym: original, dependency-free 3D projection engine. */
(() => {
  const journey = document.querySelector('.gym-journey');
  let canvas = journey?.querySelector('canvas');
  if (!journey || !canvas || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  let gl = null, ctx = null;
  try { gl=canvas.getContext('webgl',{alpha:false,antialias:true,depth:true,powerPreference:'high-performance',preserveDrawingBuffer:false}); } catch {}
  if(!gl){ctx=canvas.getContext('2d',{alpha:false});if(!ctx)return;}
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
  const X=7.1,L=38,H=5.1;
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
      for(const x of [-4.25,4.25]){box(x,H-.48,z,3.8,.075,.22,'#202124');box(x,H-.49,z,3.56,.024,.135,'#f1f0eb',true);}
    }
    for(const x of [-1.9,1.9]){box(x,H-.24,z,.135,.11,1.985,'#313136');box(x,H-.265,z,.048,.035,1.92,'#ff3344',true);}
    if(z>3&&z<34){
      for(const side of [-1,1]){
        const x=side*(X-.18);
        if(z%6===1){box(x,.95,z,.075,2.4,1.82,'#383d43');box(x-side*.05,1.02,z,.045,2.26,1.71,'#404650');}
        else {for(let j=0;j<8;j++)box(x,.38,z-.83+j*.235,.075,3.2,.055,'#3a3b3e');}
      }
    }
  }
  box(0,0,L+.08,X*2,H,.25,'#232326');
  box(0,.35,L-.16,11.8,4.05,.14,'#191a1d');
  for(let x=-5.85;x<5.9;x+=.32) box(x,.38,L-.25,.048,3.94,.035,'#282a2d');
  box(0,.56,L-.30,8.65,3.64,.065,'#101114');
  box(0,.57,L-.35,8.6,.035,.01,'#f2303c',true);
  for(const x of [-5.6,5.6])box(x,.35,L-.28,.06,3.8,.08,'#e5252a',true);
  const environmentCount=faces.length;
  // Contact patches keep the equipment grounded while the room geometry stays behind it.
  function contact(x,z,w,d){
    const verts=[[x-w/2,.006,z-d/2],[x-w/2,.006,z+d/2],[x+w/2,.006,z+d/2],[x+w/2,.006,z-d/2]];
    add(verts,'#111215',.92);faces[faces.length-1].contact=true;
  }
  function platform(x,z,rot=false){
    contact(x,z,3.03,1.85);
    const w=2.45,d=1.18;
    box(x,.025,z,w+.14,.12,d+.14,'#131416');
    box(x,.145,z,w,.16,d,'#333438');
    box(x,.29,z,w-.17,.04,d-.14,'#303236');
    for(const side of [-1,1]){
      box(x+side*(w/2-.055),.16,z,.055,.13,d-.15,'#73767a');
      box(x,.155,z+side*(d/2-.04),w-.13,.035,.055,'#56585e');
    }
    box(x,.22,z-d/2,.67,.055,.025,'#e5252a',true);
    for(const x2 of [x-1.08,x+1.08]){
      box(x2,.33,z,.18,.09,.25,'#77777c');
      tube([x2,.42,z],[x2,.99,z-.20],.011,'#acafb4',12);
      tube([x2-.135,1,z-.20],[x2+.135,1,z-.20],.044,'#303237',16);
      tube([x2-.135,1,z-.20],[x2-.10,1,z-.20],.05,'#85888d',12);
      tube([x2+.10,1,z-.20],[x2+.135,1,z-.20],.05,'#85888d',12);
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
  // No projected UI on walls: the app screenshots are regular, crisp HTML images.
  // The gym only contains a large architectural wordmark, rendered at high resolution.
  const tile=document.createElement('canvas');tile.width=2048;tile.height=1024;
  const logo=tile.getContext('2d');
  logo.fillStyle='#101114';logo.fillRect(0,0,tile.width,tile.height);
  logo.fillStyle='#f0f0f1';logo.font='800 370px system-ui';logo.textAlign='center';logo.fillText('Cable.',1024,546);
  logo.fillStyle='#e5252a';logo.fillRect(946,615,156,12);
  signs.push({points:[[-4.22,4.13,L-.39],[4.22,4.13,L-.39],[4.22,.63,L-.39],[-4.22,.63,L-.39]],tile,center:[0,2.38,L-.39]});
  // GPU triangles with material grain, proper perspective and depth testing.
  function makeGPU(g){
    const shader=(type,source)=>{const sh=g.createShader(type);g.shaderSource(sh,source);g.compileShader(sh);if(!g.getShaderParameter(sh,g.COMPILE_STATUS))throw Error(g.getShaderInfoLog(sh));return sh};
    const program=(vs,fs)=>{const p=g.createProgram();g.attachShader(p,shader(g.VERTEX_SHADER,vs));g.attachShader(p,shader(g.FRAGMENT_SHADER,fs));g.linkProgram(p);if(!g.getProgramParameter(p,g.LINK_STATUS))throw Error(g.getProgramInfoLog(p));return p};
    const worldVS=`
      attribute vec3 aPos; attribute vec3 aNorm; attribute vec3 aColor;
      attribute vec2 aMat;
      uniform vec3 uEye; uniform vec4 uCam; uniform vec2 uScale;
      varying vec3 vPos; varying vec3 vNormal; varying vec3 vColor; varying vec2 vMat; varying float vDepth;
      void main(){
        vec3 p=aPos-uEye;float f=p.x*uCam.x+p.z*uCam.y;
        vec3 q=vec3(p.x*uCam.y-p.z*uCam.x,p.y*uCam.w-f*uCam.z,f*uCam.w+p.y*uCam.z);
        vDepth=q.z; vPos=aPos;vNormal=aNorm;vColor=aColor;vMat=aMat;
        gl_Position=vec4(q.x*uScale.x,q.y*uScale.y,1.003*q.z-.2003,q.z);
      }`;
    const worldFS=`
      precision highp float;
      varying vec3 vPos; varying vec3 vNormal; varying vec3 vColor; varying vec2 vMat; varying float vDepth;
      uniform vec3 uEye;
      float hash(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}
      void main(){
        vec3 n=normalize(vNormal);float emissive=vMat.y;
        vec3 eye=normalize(uEye-vPos);
        vec3 top=normalize(vec3(-.2,.94,-.25));
        float bay=abs(mod(vPos.z+1.,4.)-2.);
        float pool=1.0/(1.0+bay*bay*.65);
        float diffuse=.57+max(dot(n,top),0.)*.63+pool*.28;
        vec3 col=vColor*diffuse;
        float stripes=sin(vPos.z*6.283*.25);
        float redRail=exp(-abs(abs(vPos.x)-1.9)*.8)*exp(-vPos.y*.26);
        col+=vec3(.11,.009,.018)*redRail*(.72+.28*pool)*(.35+max(n.y,0.)*.65);
        float wallLight=exp(-abs(abs(vPos.x)-6.8)*1.3)*exp(-abs(vPos.y-4.)*1.25);
        col+=vec3(.15,.021,.027)*wallLight;
        float spec=pow(max(dot(n,normalize(top+eye)),0.),36.) * (.055+.11*pool);
        col+=vec3(spec)*smoothstep(.15,.48,length(vColor));
        // Fine material variation is attenuated in the distance to avoid aliasing.
        float grain=(hash(floor(vPos.xz*230.+vPos.y*vec2(119.,97.)))-.5) * .028/(1.+vDepth*.075);
        col+=grain; col*=vMat.x;
        if(emissive>.5)col=mix(col,vColor*1.30,.92);
        float fade=1.-exp(-max(0.,vDepth)*.016);
        col=mix(col,vec3(.033,.035,.042),min(fade,.52));
        gl_FragColor=vec4(clamp(col,0.,1.),1.);
      }`;
    const texVS=`attribute vec3 aPos;attribute vec2 aUV;uniform vec3 uEye;uniform vec4 uCam;uniform vec2 uScale;varying vec2 vUV;
      void main(){vec3 p=aPos-uEye;float f=p.x*uCam.x+p.z*uCam.y;vec3 q=vec3(p.x*uCam.y-p.z*uCam.x,p.y*uCam.w-f*uCam.z,f*uCam.w+p.y*uCam.z);gl_Position=vec4(q.x*uScale.x,q.y*uScale.y,1.003*q.z-.2003,q.z);vUV=aUV;}`;
    const texFS=`precision mediump float;uniform sampler2D uTex;varying vec2 vUV;void main(){gl_FragColor=texture2D(uTex,vUV);}`;
    const wp=program(worldVS,worldFS),tp=program(texVS,texFS);
    const raw=[];
    for(const face of faces){
      for(let j=1;j<face.verts.length-1;j++){
        for(const v of [face.verts[0],face.verts[j],face.verts[j+1]])raw.push(...v,...face.normal,...face.base.map(n=>n/255),face.shade,face.glow?1:0);
      }
    }
    const vb=g.createBuffer();g.bindBuffer(g.ARRAY_BUFFER,vb);g.bufferData(g.ARRAY_BUFFER,new Float32Array(raw),g.STATIC_DRAW);
    const tb=g.createBuffer(),p=signs[0].points;
    g.bindBuffer(g.ARRAY_BUFFER,tb);g.bufferData(g.ARRAY_BUFFER,new Float32Array([...p[0],0,0,...p[1],1,0,...p[2],1,1,...p[0],0,0,...p[2],1,1,...p[3],0,1]),g.STATIC_DRAW);
    const texture=g.createTexture();g.bindTexture(g.TEXTURE_2D,texture);
    g.texImage2D(g.TEXTURE_2D,0,g.RGBA,g.RGBA,g.UNSIGNED_BYTE,tile);
    g.texParameteri(g.TEXTURE_2D,g.TEXTURE_MIN_FILTER,g.LINEAR_MIPMAP_LINEAR);g.texParameteri(g.TEXTURE_2D,g.TEXTURE_MAG_FILTER,g.LINEAR);g.generateMipmap(g.TEXTURE_2D);
    const ext=g.getExtension('EXT_texture_filter_anisotropic');if(ext)g.texParameterf(g.TEXTURE_2D,ext.TEXTURE_MAX_ANISOTROPY_EXT,Math.min(8,g.getParameter(ext.MAX_TEXTURE_MAX_ANISOTROPY_EXT)));
    const attrib=(p,name,size,stride,offset)=>{const at=g.getAttribLocation(p,name);if(at>=0){g.enableVertexAttribArray(at);g.vertexAttribPointer(at,size,g.FLOAT,false,stride,offset);return at;}return -1};
    const uniform=(p,name)=>g.getUniformLocation(p,name);
    function camera(pr,pose,fovy,aspect){const [x,y,z,ya,pi]=pose;g.uniform3f(uniform(pr,'uEye'),x,y,z);g.uniform4f(uniform(pr,'uCam'),Math.sin(ya),Math.cos(ya),Math.sin(pi),Math.cos(pi));let f=1/Math.tan(fovy/2);g.uniform2f(uniform(pr,'uScale'),f/aspect,f)}
    return (pose,fovy,aspect)=>{
      g.viewport(0,0,g.drawingBufferWidth,g.drawingBufferHeight);g.clearColor(.033,.035,.042,1);g.clear(g.COLOR_BUFFER_BIT|g.DEPTH_BUFFER_BIT);g.enable(g.DEPTH_TEST);g.depthFunc(g.LEQUAL);
      g.useProgram(wp);g.bindBuffer(g.ARRAY_BUFFER,vb);
      const attrs=[attrib(wp,'aPos',3,44,0),attrib(wp,'aNorm',3,44,12),attrib(wp,'aColor',3,44,24),attrib(wp,'aMat',2,44,36)];
      camera(wp,pose,fovy,aspect);g.drawArrays(g.TRIANGLES,0,raw.length/11);attrs.forEach(a=>{if(a>=0)g.disableVertexAttribArray(a)});
      g.useProgram(tp);g.bindBuffer(g.ARRAY_BUFFER,tb);const at=[attrib(tp,'aPos',3,20,0),attrib(tp,'aUV',2,20,12)];camera(tp,pose,fovy,aspect);
      g.activeTexture(g.TEXTURE0);g.bindTexture(g.TEXTURE_2D,texture);g.uniform1i(uniform(tp,'uTex'),0);g.drawArrays(g.TRIANGLES,0,6);at.forEach(a=>{if(a>=0)g.disableVertexAttribArray(a)});
    };
  }
  let gpu=null;
  if(gl){try {gpu=makeGPU(gl);canvas.dataset.renderer='webgl';}catch(err){
    // A replacement canvas is required after successfully acquiring a WebGL context.
    console.warn('Cable 3D GPU fallback',err);const next=canvas.cloneNode(false);canvas.replaceWith(next);canvas=next;gl=null;ctx=canvas.getContext('2d',{alpha:false});
  }}
  if(!gpu){canvas.dataset.renderer='canvas';if(!ctx)return;}
  // Scroll-driven virtual camera, damped so motion feels like a dolly.
  let W=1,Hh=1,ratio=1,target=0,position=0,frame=0,lastTime=0,visible=true;
  const stops=[[-2.4,1.75,.3,.11,-.035],[-.8,1.85,5.1,.30,-.08],[.9,1.9,13.4,-.28,-.06],[1.0,2.3,22.0,-.25,-.06],[0,2.1,30.9,0,.0]];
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
    const cameraPose=pose(s),fovy=(W/Hh<.9?85:63)*Math.PI/180;
    if(gpu){gpu(cameraPose,fovy,W/Hh);return;}
    const [cx,cy,cz,yaw,pitch]=cameraPose,sy=Math.sin(yaw),co=Math.cos(yaw),sp=Math.sin(pitch),cp=Math.cos(pitch);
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
    shade.addColorStop(0,'rgba(5,5,7,0)');shade.addColorStop(1,'rgba(5,5,7,.33)');ctx.fillStyle=shade;ctx.fillRect(0,0,W,Hh);
  }
  function readScroll(){
    const rect=journey.getBoundingClientRect(),scrollLength=journey.offsetHeight-canvas.clientHeight;
    target=clamp(-rect.top/Math.max(1,scrollLength)*4,0,4);journey.style.setProperty('--gym-progress',String(target/4));journey.classList.toggle('gym-view-right',target>1.55&&target<3.55);invalidate();
  }
  function resize(){
    const b=canvas.getBoundingClientRect();W=Math.max(1,b.width);Hh=Math.max(1,b.height);ratio=Math.min(Math.max(1.5,devicePixelRatio||1),2.5,Math.sqrt(5500000/(W*Hh)));canvas.width=Math.round(W*ratio);canvas.height=Math.round(Hh*ratio);readScroll();
  }
  function invalidate(){if(!frame&&visible)frame=requestAnimationFrame(tick)}
  function tick(now){frame=0;const dt=Math.min(.05,(now-lastTime)/1000||.016);lastTime=now;position+=(target-position)*(1-Math.exp(-dt*9));if(Math.abs(target-position)<.002)position=target;render(position);if(position!==target)invalidate();}
  // No JS / reduced motion remains a regular readable layout; no scroll trapping.
  journey.classList.add('gym-active');
  addEventListener('scroll',readScroll,{passive:true});addEventListener('resize',resize,{passive:true});
  if('IntersectionObserver' in window)new IntersectionObserver(([entry])=>{visible=entry.isIntersecting;if(visible){readScroll();invalidate();}else if(frame){cancelAnimationFrame(frame);frame=0;}},{rootMargin:'100px'}).observe(journey);
  resize();position=target;invalidate();
})();
