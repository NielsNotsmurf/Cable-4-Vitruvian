import assert from 'node:assert/strict';
import worker from './worker.mjs';
const origin='https://cable.nielsscholtes.nl';
const pages=['/','/features','/vitruvian-alternative','/vitruvian-without-subscription','/cable-vs-project-phoenix','/getting-started','/faq','/privacy','/support','/delete-data','/move','/about','/other-projects'];
for(const p of pages){
 const response=await worker.fetch(new Request(origin+p));
 assert.equal(response.status,200,p);
 const html=await response.text();
 assert.equal([...html.matchAll(/<h1>/g)].length,1,p);
 assert.ok(html.includes('rel="canonical" href="'+origin+p+'"'),p);
 const ld=html.match(/<script type="application\/ld\+json">([^<]+)<\/script>/);
 assert.ok(ld,p); JSON.parse(ld[1]);
 console.log('PASS',p,html.length);
}
for (const path of ['/app','/demo']) assert.equal((await worker.fetch(new Request(origin+path))).status,301);
assert.equal((await worker.fetch(new Request(origin+'/404'))).status,404);
assert.equal((await worker.fetch(new Request(origin+'/faq/'))).status,301);
const xml=await (await worker.fetch(new Request(origin+'/sitemap.xml'))).text();
for(const p of pages)assert.ok(xml.includes('<loc>'+origin+p+'</loc>'),p);
assert.ok((await (await worker.fetch(new Request(origin+'/robots.txt'))).text()).includes(origin+'/sitemap.xml'));
assert.equal((await worker.fetch(new Request(origin,{method:'HEAD'}))).status,200);
assert.equal((await worker.fetch(new Request(origin,{method:'POST'}))).status,405);
console.log('PASS: canonical, schema, app redirects, sitemap, robots, 404, HEAD, method handling');
const savedFetch=globalThis.fetch;
try {
  globalThis.fetch=async (url,options)=>{
    assert.equal(url.origin,'https://nielsnotsmurf.github.io');
    assert.equal(url.pathname,'/Cable-4-Vitruvian/app/pwa.js');
    assert.ok(!options.headers.Cookie);
    assert.ok(!options.headers.Authorization);
    return new Response('/* app script */',{headers:{'Content-Type':'application/javascript','Set-Cookie':'should-not-leak=1'}});
  };
  const proxy=await worker.fetch(new Request(origin+'/app/pwa.js',{headers:{Cookie:'example=private',Authorization:'Bearer example'}}));
  assert.equal(proxy.status,200);
  assert.equal(proxy.headers.get('X-Robots-Tag'),'noindex');
  assert.equal(proxy.headers.get('Service-Worker-Allowed'),'/app/');
  assert.equal(proxy.headers.get('Set-Cookie'),null);
  assert.equal(await proxy.text(),'/* app script */');
  console.log('PASS: proxy path, privacy, noindex and service-worker scope');
}finally{globalThis.fetch=savedFetch}
const compare=await (await worker.fetch(new Request(origin+'/cable-vs-project-phoenix'))).text();
for (const value of ['0 paid features','$60–$300/yr','€408/yr','Coming soon','Comparison methodology','compare-status yes','compare-status paid','compare-status unknown','Core training','Tracking and group training','Data and access']) assert.ok(compare.includes(value),value);
assert.equal((compare.match(/<th scope="row">/g)||[]).length,17);
console.log('PASS: compact comparison, pricing and 17 core features');
for(const word of ['✓ Free','>€408/yr<','>$60–$300/yr<','>Coming soon<','>Unavailable<','>Unverified<','Available*']) assert.ok(compare.includes(word),word);
console.log('PASS: explicit statuses with no legend required');
const homepage=await (await worker.fetch(new Request(origin))).text();
for(const word of ['gym-journey','gym-canvas','gym-phone','gym-training','gym-together','gym-progress','gym-free','id="support"','github.com/sponsors/NielsNotsmurf','gofundme.com/f/cable-to-the-next-level-or-start-on-a-new-community-project','src="/gym.js?v=3"'])assert.ok(homepage.includes(word),word);
const gymRes=await worker.fetch(new Request(origin+'/gym.js'));
assert.equal(gymRes.status,200);assert.ok(gymRes.headers.get('Content-Type').includes('javascript'));
const gymSource=await gymRes.text();assert.ok(gymSource.includes('requestAnimationFrame'));assert.ok(gymSource.includes('prefers-reduced-motion'));assert.ok(gymSource.includes('g.DEPTH_TEST'));assert.ok(gymSource.includes("getContext('webgl'"));
console.log('PASS: scroll gym, donation links and reduced-motion fallback');
const {readFileSync}=await import('node:fs');assert.equal(gymSource,readFileSync(new URL('./gym.js',import.meta.url),'utf8'),'Build embedded gym after edits');
console.log('PASS: standalone Worker script matches the source');
for(const p of ['/privacy','/support','/delete-data']){
 const html=await (await worker.fetch(new Request(origin+p))).text();
 for(const word of ['gofundme','github.com/sponsors','/#support'])assert.ok(!html.includes(word),p+' '+word);
}
console.log('PASS: pages linked from the stores carry no donation links');
