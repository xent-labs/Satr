// Build-time only. Preserve Java/WebView entry points, never ship source maps.
const fs=require('node:fs'),path=require('node:path'),{minify}=require('terser')
const source='src/main/assets',target=process.argv[2]
const reserved=['worker','feed','syncNow','wake','failure','denied','saved','exported','stored','onmessage']
async function compact(code){
 const r=await minify(code,{compress:{passes:2,top_retain:reserved},mangle:{toplevel:true,reserved},format:{comments:false},sourceMap:false})
 return r.code
}
async function run(){
 fs.mkdirSync(target,{recursive:true})
 for(const name of fs.readdirSync(source)){
  const src=path.join(source,name),dst=path.join(target,name)
  if(name.endsWith('.js'))fs.writeFileSync(dst,await compact(fs.readFileSync(src,'utf8')))
  else if(name.endsWith('.css'))fs.writeFileSync(dst,fs.readFileSync(src,'utf8').trim().replace(/\s*\n\s*/g,''))
  else fs.copyFileSync(src,dst)
 }
}
run().catch(e=>{console.error(e);process.exitCode=1})
