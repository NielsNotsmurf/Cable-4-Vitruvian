import {readFileSync,writeFileSync} from "node:fs";
const worker=new URL('./worker.mjs',import.meta.url);
const script=readFileSync(new URL('./gym.js',import.meta.url),'utf8');
let source=readFileSync(worker,'utf8');
const start=source.indexOf('const gymScript = '),end=source.indexOf('\nconst security=',start);
if(start<0||end<0)throw new Error('Embedded gym script markers missing');
source=source.slice(0,start)+'const gymScript = '+JSON.stringify(script)+';'+source.slice(end);
writeFileSync(worker,source);
console.log('Updated standalone Worker gym script');
