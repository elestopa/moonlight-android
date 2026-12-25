// Draws the 15 frames of encode.html's scene at a given size, as f<height>/NN.png in the current folder: node render.js 2560 1440
const {chromium}=require('playwright'),fs=require('fs');
(async()=>{const [W,H]=process.argv.slice(2).map(Number);
let h=fs.readFileSync(__dirname+'/encode.html','utf8');
h=h.slice(0,h.indexOf('(async()=>{const draw')).replace('width=1920 height=1080','width='+W+' height='+H).replace('W=1920,H=1080','W='+W+',H='+H).replace('const p=900/z','const p=900*W/1920/z')+'window.draw=scene(N);</script>';
fs.writeFileSync('p'+H+'.html',h);
const b=await chromium.launch(),p=await b.newPage();p.setDefaultTimeout(0);await p.goto('file://'+process.cwd()+'/p'+H+'.html');
fs.mkdirSync('f'+H,{recursive:true});
for(let i=0;i<15;i++){const d=await p.evaluate(i=>{draw(i);return c.toDataURL('image/png')},i);fs.writeFileSync(`f${H}/${String(i).padStart(2,'0')}.png`,Buffer.from(d.split(',')[1],'base64'))}
await b.close()})();
