// Makes res/raw/codec_test_*.bin with Edge (no window) and an NVIDIA GPU on Windows: node tools/codec-test/encode.js
const http=require('http'),fs=require('fs'),cp=require('child_process'),os=require('os');
const s=http.createServer((q,r)=>{if(q.method=='GET'){r.setHeader('content-type','text/html');return r.end(fs.readFileSync(__dirname+'/encode.html'))}
const b=[];q.on('data',d=>b.push(d)).on('end',()=>{const x=Buffer.concat(b);if(q.url.startsWith('/save'))fs.writeFileSync(__dirname+'/../../app/src/main/res/raw/codec_test_'+q.url.split('?')[1].replace(/\W/g,'')+'.bin',x);else{console.log(x+'');if(x=='END')setTimeout(()=>{cp.spawnSync('taskkill',['/T','/F','/PID',''+e.pid]);process.exit()},300)}r.end()})});
let e;s.listen(8931,'127.0.0.1',()=>{e=cp.spawn('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',['--user-data-dir='+os.tmpdir()+'\\codec-test-encode','--guest','--enable-features=PlatformHEVCEncoderSupport','--no-first-run','--headless=new','http://localhost:8931/'])});
setTimeout(()=>{console.log('TIMEOUT');cp.spawnSync('taskkill',['/T','/F','/PID',''+e.pid]);process.exit(1)},50000);
