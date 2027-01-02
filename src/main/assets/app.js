'use strict'
const $=q=>document.querySelector(q),btn=$('#action'),label=$('#action span'),state=$('#state'),note=$('#note'),out=$('main'),copy=$('#copy'),clearBtn=$('#clear'),lang=$('#lang'),jump=$('#jump')
const copyEdit=document.querySelector('#copyEdit')
copyEdit.onclick=()=>{Phone.copy(editor.value);tick(copyEdit);message('تم النسخ')}
const importer=$('#import')
importer.onclick=()=>{
 const pick=()=>Phone.importFile(lang.value)
 if(out.textContent.trim())ask('إضافة ملف صوتي؟','سيُضاف التفريغ إلى نهاية النص الحالي. لن يتغيّر الملف الأصلي.',pick)
 else pick()
}
const defaultLang='ar-Levantine'
let previous=''
function choose(code,locked=false){
 lang.value=code==='ar'?'ar':defaultLang
 for(const item of lang.children){
  item.disabled=locked
  item.setAttribute('aria-pressed',String(item.dataset.code===lang.value))
 }
}
for(const item of lang.children)item.onclick=()=>{if(item.dataset.code!==lang.value)squash(lang);choose(item.dataset.code);Phone.setDialect(lang.value)}
choose(Phone.dialect())
// The sliding surface stretches while it travels, then settles.
function squash(bar){
 if(!reduced)bar.animate([{scale:'1 1'},{scale:'1.07 .86',offset:.35},{scale:'.98 1.03',offset:.75},{scale:'1 1'}],{duration:440,easing:'ease-out',pseudoElement:'::before'})
}
function tick(button){
 if(!button.querySelector('.tick'))button.insertAdjacentHTML('afterbegin','<svg class="tick" aria-hidden="true" viewBox="0 0 24 24"><path pathLength="1" d="m5 12.5 4.5 4.5L19 7"/></svg>')
 button.classList.add('ok')
 clearTimeout(button.okTimer);button.okTimer=setTimeout(()=>button.classList.remove('ok'),1400)
}
// A deliberate press and hold confirms on its own. A short tap still opens the dialog, which also serves TalkBack.
function hold(button,act){
 let timer,held=false
 const stop=()=>{clearTimeout(timer);button.classList.remove('holding')}
 button.classList.add('hold')
 button.addEventListener('pointerdown',()=>{held=false;button.classList.add('holding');timer=setTimeout(()=>{held=true;stop();act()},850)})
 for(const name of ['pointerup','pointerleave','pointercancel'])button.addEventListener(name,stop)
 button.addEventListener('contextmenu',e=>e.preventDefault())
 button.addEventListener('click',e=>{if(held){held=false;e.stopImmediatePropagation()}},true)
}
// Dialogs grow out of the control that opened them.
function present(box){
 const from=document.activeElement?.closest('button')?.getBoundingClientRect()
 box.showModal()
 box.style.transformOrigin=from?.width?(from.left+from.width/2-box.offsetLeft)+'px '+(from.top+from.height/2-box.offsetTop)+'px':''
}
let mode='loading',start=0,base='',follow=true,level=0,volume=0
let transfer
function endTransition(){
 if(!transfer)return
 cancelAnimationFrame(transfer.frame)
 sky.style.removeProperty('transform')
 sky.style.removeProperty('opacity')
 document.body.classList.remove('handoff')
 editor.style.removeProperty('height')
 editor.style.removeProperty('transform')
 editor.style.removeProperty('border-radius')
 editor.scrollTop=transfer.toScroll
 transfer=null
 fold=speed=0
 document.body.style.setProperty('--morph','0')
 sky.dataset.pose='0'
}
function finished(from){
 editor.classList.remove('manual')
 page('edit')
 if(!from||reduced||document.hidden||from.card.height<50){
  if(from&&follow)editor.scrollTop=editor.scrollHeight
  return
 }
 const dest=editor.getBoundingClientRect()
 const max=Math.max(0,editor.scrollHeight-editor.clientHeight)
 const toScroll=from.follow?max:Math.min(max,from.scroll)
 const diff=from.card.top-dest.top
 const begin=performance.now()
 transfer={toScroll}
 sky.style.setProperty('--from-top',from.sky.top+'px')
 sky.style.setProperty('--from-height',from.sky.height+'px')
 document.body.classList.add('handoff')
 // Preserve the line under the reader's eye as the document expands.
 function move(now){
  const u=clamp((now-begin)/480),k=1-Math.pow(1-u,3)
  editor.style.height=mix(from.card.height,dest.height,k)+'px'
  editor.style.transform='translateY('+diff*(1-k)+'px)'
  editor.style.borderRadius=(24*(1-k))+'px '+(24*(1-k))+'px 24px 24px'
  editor.scrollTop=mix(from.scroll,toScroll,k)
  sky.style.transform='translateY('+(-k*from.sky.height*.48)+'px) scale('+(1-.84*k)+')'
  sky.style.opacity=1-clamp((u-.22)/.48)
  if(u===1)endTransition()
  else transfer.frame=requestAnimationFrame(move)
 }
 move(begin)
}
function reset(){
 mode='ready';importer.disabled=false;btn.disabled=false;choose(lang.value);label.textContent='بدء الإملاء'
 document.body.classList.remove('live');$('#secondary').inert=false;jump.hidden=true;lang.inert=false;state.textContent='جاهز للاستماع'
 note.textContent='يستمر الإملاء عند قفل الشاشة حتى تضغط إيقاف'
 clearBtn.disabled=!out.textContent;btn.onclick=begin
}
function listen(){importer.disabled=true;btn.disabled=true;choose(lang.value,true);Phone.begin(lang.value)}
function begin(){
 if(!out.textContent.trim())return listen()
 ask('لديك مسودة سابقة','ابدأ نصاً جديداً وسنحفظ المسودة في «النصوص»، أو أكمل على المسودة نفسها.',()=>{
  storeEntry();editor.value='';updateText('');listen()
 },{yes:'نص جديد',no:'إكمال المسودة',other:listen})
}
// Words captured before a failure are already saved. Show them instead of an empty stage.
function rescue(from){
 if(!Phone.takeEdit()||!out.textContent.trim())return
 finished(from)
 message('انقطعت الجلسة. حُفظ النص الذي ظهر قبل الانقطاع.',5000)
}
function failure(msg){reset();state.textContent=msg}
function denied(){failure('لم يُمنح إذن الميكروفون');note.textContent='اسمح باستخدام الميكروفون من أذونات التطبيق';label.textContent='فتح الإعدادات';btn.onclick=()=>{reset();Phone.settings()}}
let seen=0,lastStatus='',pollTimer
function syncNow(force){
 clearTimeout(pollTimer)
 if(force===true)lastStatus=''
 const d=JSON.parse(Phone.snapshot(seen))
 if(d.state==='writing'){
  mode='writing'
  $('.introText').textContent='مساحة عربية للكتابة والحفظ على جهازك وتصدير مستندات Word.'
  state.textContent='مساحة الكتابة'
  note.textContent='النسخة العامة لا تتضمّن التفريغ الصوتي'
  lang.hidden=true
  $('#primary').hidden=true
  importer.hidden=true
  $('#secondary').style.gridTemplateColumns='1fr'
  const home=$('[data-tab="record"]')
  home.lastChild.textContent='الرئيسية'
  home.querySelector('svg').innerHTML='<path d="M3 11 12 3 21 11V21H15V14H9V21H3Z"/>'
  $('#manual span').textContent=out.textContent?'متابعة الكتابة':'ابدأ الكتابة'
  editor.placeholder='اكتب هنا…'
  return
 }
 const running=d.state==='live'||d.state==='ending'
 const wasLive=mode==='live'||mode==='ending'
 document.body.classList.toggle('loading',d.state==='loading')
 document.body.classList.toggle('filing',running&&!!d.file)
 document.body.classList.toggle('unmeasured',running&&!!d.file&&!(d.progress>=0))
 btn.style.setProperty('--done',running&&d.file&&d.progress>=0?d.progress/100:0)
 if(d.revision){
  seen=d.revision
  if(running||wasLive||lastStatus!==''){
   base=''
   render(d.fixed,d.pending)
  }
 }
 if(running){
  start=performance.now()-d.elapsed;volume=d.level/100
  if(!wasLive){
   mode='live';page('record');follow=true
   document.body.classList.add('live');$('#secondary').inert=true;lang.inert=true;clock.textContent='00:00'
   clearBtn.disabled=true
   choose(d.lang,true)
   label.textContent='إيقاف الإملاء';btn.disabled=false
   btn.onclick=()=>{Phone.stop();btn.disabled=true}
   state.textContent='أستمع الآن';note.textContent='يستمر الإملاء في الخلفية • أوقفه من الإشعار أو هنا'
  }
  if(d.file){
   label.textContent='إيقاف التفريغ'
   state.textContent='تفريغ الملف'+(d.progress>=0?' · '+d.progress+'٪':'…')
   note.textContent='معالجة محلية • الميكروفون متوقف'
  }
  if(!d.file){
   state.textContent=d.reconnecting?'إعادة وصل الميكروفون…':d.backlog>=30?'المعالجة متأخرة قليلاً':'أستمع الآن'
   if(d.interrupted)note.textContent='انقطع الميكروفون للحظات. قد تنقص بعض الكلمات.'
   if(d.silenced){
    state.textContent='الميكروفون مكتوم'
    note.textContent='لا يصل صوتك الآن. أنهِ المكالمة أو فعّل الميكروفون.'
   }
  }
  if(d.state==='ending'){mode='ending';btn.disabled=true;state.textContent=d.backlog>=10?'إنهاء الصوت المتبقّي…':'جارٍ إنهاء النص…'}
 }else if(lastStatus!==d.state||wasLive||d.revision){
  volume=0
  const from=wasLive?{card:out.getBoundingClientRect(),scroll:out.scrollTop,follow,sky:sky.getBoundingClientRect()}:null
  if(d.state==='broken'){
   failure(wasLive?'توقّف محرّك التفريغ':'تعذّر تحميل المحرّك');rescue(from);mode='broken';importer.disabled=true;label.textContent='إعادة المحاولة'
   btn.onclick=()=>{Phone.retry();btn.disabled=true;lastStatus=''}
  }else if(d.state==='loading'){mode='loading';btn.disabled=true;state.textContent='جارٍ تحميل العربية…'}
  else{
   reset()
   if(d.state==='done'||d.state==='ready'){
    if(Phone.takeEdit()){
     if(out.textContent.trim()){
      finished(from)
      if(d.interrupted)message('انقطع الميكروفون أثناء الجلسة. راجع النص.')
     }
     else state.textContent='لم ألتقط كلاماً'
    }else if(previous)state.textContent='مسودتك في التحرير'
   }
   if(d.state==='error'){
    state.textContent=d.file?'تعذّر تفريغ الملف':'توقّف التقاط الصوت'
    if(d.file)note.textContent='تأكد من سلامة الملف ودعم الهاتف لصيغته'
    rescue(from)
   }
   if(d.state==='empty')state.textContent='لم ألتقط كلاماً من الملف'
  }

 }
 lastStatus=d.state
 const brisk=d.state==='loading'||performance.now()-touched<rest
 if(!document.hidden)pollTimer=setTimeout(syncNow,running?90:brisk?260:2000)
}
document.addEventListener('visibilitychange',()=>{if(!document.hidden){wake();syncNow()}else clearTimeout(pollTimer)})
document.addEventListener('pointerdown',()=>{
 const idle=performance.now()-touched>=rest
 wake()
 if(idle&&mode!=='writing')syncNow()
},{passive:true})
function render(fixed,pending){
 if(!(base+fixed+pending).trim()){out.replaceChildren();copy.disabled=true;previous='';return}
 let span=document.createElement('span');span.id='pending';span.textContent=pending
 out.replaceChildren(document.createTextNode(base+fixed),span);previous=out.textContent
 document.body.classList.toggle('has',!!out.textContent.trim());copy.disabled=!out.textContent.trim()
 if(follow)out.scrollTop=out.scrollHeight
}
out.onscroll=()=>{follow=out.scrollHeight-out.clientHeight-out.scrollTop<42;jump.hidden=follow||mode!=='live'}
jump.onclick=()=>{out.scrollTop=out.scrollHeight;follow=true;jump.hidden=true}
copy.onclick=()=>{Phone.copy(out.textContent);tick(copy);$('#copy span').textContent='تم النسخ';setTimeout(()=>$('#copy span').textContent='نسخ',1400)}
function wipe(){
 editor.value=''
 updateText('')
 clock.textContent='00:00'
 if(mode==='ready')state.textContent='جاهز للاستماع'
 message('مُسحت المسودة')
}
clearBtn.onclick=()=>ask('مسح المسودة؟','سيُحذف النص الحالي فقط. ستبقى النسخ المحفوظة في «النصوص».',wipe)
hold(clearBtn,wipe)
const canvas=$('canvas'),ctx=canvas.getContext('2d'),clock=$('#time')
const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
// Each closed contour keeps the same ordered vertices in both poses.
const duration=760, strands=37, steps=160, tau=2*Math.PI
const angles=Array.from({length:steps},(_,i)=>{
 const a=tau*i/steps,x=Math.cos(a),q=Math.sin(a)
 return {x,q,s3:Math.sin(3*a),c3:Math.cos(3*a),s5:Math.sin(5*a),c5:Math.cos(5*a)}
})
const trace=new Float32Array(48)
let prev=0,phase=0,epoch,fold=0,speed=0,delay=0
const mix=(a,b,k)=>a+(b-a)*k
const clamp=x=>Math.min(1,Math.max(0,x))

new ResizeObserver(()=>{if(follow&&document.body.classList.contains('live'))out.scrollTop=out.scrollHeight}).observe(out)
const sky=$('#sky')
// Drawing stops when the stage is hidden or nobody has touched the idle screen for a while.
const rest=12000
let touched=performance.now(),ticking=false,calm=1
function wake(){
 touched=performance.now()
 if(!ticking){ticking=true;requestAnimationFrame(frame)}
}
new ResizeObserver(wake).observe(sky)
function frame(t){
 const busy=document.body.classList.contains('live')||!!transfer||fold!==0
 if(!sky.clientWidth||(!busy&&!calm&&t-touched>rest)){ticking=false;return}
 requestAnimationFrame(frame)
 if(epoch===undefined)epoch=t
 const target=Number(document.body.classList.contains('live'))
 const dt=Math.max(0,Math.min(64,t-prev))
 if(dt<((target||fold!==target||t-epoch<1100)?12:30))return
 prev=t
 calm=clamp(calm+(!busy&&t-touched>rest?-dt:dt)/1500)
 // Smooth critically damped tracking allows a reversal even mid-gesture.
 if(reduced){fold=target;speed=0}
 else{
  const time=9*dt/(transfer?245:duration),decay=Math.exp(-time),v=fold-target
  fold=clamp(target+(v+(speed+v)*time)*decay)
  speed=(speed-(speed+v)*time)*decay
  if(Math.abs(fold-target)<.0015&&Math.abs(speed)<.002){fold=target;speed=0}
  phase+=dt*.001*calm
 }
 if(fold!==target||sky.dataset.pose!==String(target)){
  document.body.style.setProperty('--morph',fold.toFixed(5))
  sky.dataset.pose=fold===target?String(target):'moving'
 }
 const loud=target?Math.pow(clamp((volume-.025)/.975),.73):0
 level+=(loud-level)*(1-Math.exp(-dt/(loud>level?44:280)))
 delay+=dt
 while(delay>=16){trace.copyWithin(1,0,47);trace[0]=level;delay-=16}
 if(target){
  btn.style.setProperty('--energy',level.toFixed(2))
  const n=Math.max(0,Math.floor((t-start)/1000))
  const tm=[Math.floor(n/60),n%60].map(i=>String(i).padStart(2,'0')).join(':')
  if(clock.textContent!==tm)clock.textContent=tm
 }
 const w=sky.clientWidth,h=sky.clientHeight,ratio=Math.min(devicePixelRatio,2)
 if(h<2)return
 // Stable backing surface during layout changes, clipped by the stage.
 const backing=Math.ceil(Math.min(w*1.1,innerHeight))
 if(canvas.width!==Math.round(w*ratio)||canvas.height!==Math.round(backing*ratio)){
  canvas.width=Math.round(w*ratio);canvas.height=Math.round(backing*ratio)
  canvas.style.height=backing+'px'
 }
 const c=ctx
 c.setTransform(ratio,0,0,ratio,w*ratio/2,backing*ratio/2)
 c.clearRect(-w/2,-backing/2,w,backing)
 const entry=reduced?1:1-Math.pow(1-clamp((t-epoch)/900),3)
 const dark=document.documentElement.classList.contains('night'),ink=dark?'241,241,241':'18,18,18'
 const f=fold,orb=transfer?Math.min(h*.34,w*.325):Math.min(.325*w,Math.max(h,sky.parentNode.clientHeight*.49)*.324,h*.36/Math.max(.05,1-f))
 const radius=orb*(.84+.16*entry)*(1+.024*Math.sin(phase*1.54))
 const half=Math.min(h*.465,backing*.45)
 const wave=Math.min(41,half*.79)
 const rot=(-.18+.075*Math.sin(phase*.49))*(1-f)
 c.translate(0,-f*9)
 c.rotate(rot)
 c.save()
 c.scale(mix(radius,w*.39,f),Math.max(1,Math.min(half,mix(radius,wave*.68,f))))
 const light=c.createRadialGradient(0,0,0,0,0,1.42)
 for(const [k,a] of [[0,.007],[.47,.026],[.67,dark?.095:.068],[.88,.014],[1,0]])light.addColorStop(k,'rgba('+ink+','+a+')')
 c.fillStyle=light;c.fillRect(-1.5,-1.5,3,3);c.restore()
 const beat=reduced?0:phase
 const waveField=angles.map(({x})=>{
  const u=Math.abs(x)*31,i=Math.floor(u)
  const power=mix(trace[i],trace[i+1],u-i)
  const a=6.9*x-beat*1.63,b=11.8*x-beat*2.7
  return {power,sa:Math.sin(a),ca:Math.cos(a),sb:Math.sin(b),cb:Math.cos(b)}
 })
 for(let j=0;j<strands;j++){
  const z=j/(strands-1),s=z-.5
  const p=phase*.79+z*2.96,b=z*4.2-phase*.64
  const sp=Math.sin(p),cp=Math.cos(p),sb=Math.sin(b),cb=Math.cos(b)
  const skew=.17*s,twist=.96+.052*Math.cos(phase+z*4)
  const sa=Math.sin(s*3.1),ca=Math.cos(s*3.1)
  const u=Math.sin(s*4.7),v=Math.cos(s*4.7)
  const k=f+.16*s*f*(1-f)
  c.beginPath()
  for(let i=0;i<steps;i++){
   const {x,q,s3,c3,s5,c5}=angles[i],field=waveField[i]
   const shape=.11*(s3*cp+c3*sp)+.046*(c5*cb-s5*sb)
   const r=radius*(1+.18*s+shape)
   const orbY=(q*twist+skew*x)
   const travel=field.sa*ca+field.ca*sa
   const detail=field.sb*v+field.cb*u
   const drive=field.power
   const displacement=wave*((.25+.41*drive)*travel+(.045+.18*drive)*detail)*q*q
   const thickness=wave*(.17+.27*s+.19*drive)*q
   const px=x*mix(r,w*(.472+.014*s),k)
   const py=mix(r*orbY,displacement+thickness,k)
   c.lineTo(px,py)
  }
  c.closePath()
  const shine=.5+.5*Math.cos(tau*(z*1.9-.045*phase))
  c.strokeStyle='rgba('+ink+','+((.075+.25*shine*shine)*(.42+.58*entry))+')'
  c.lineWidth=.76
  c.stroke()
 }
}


const word=$('#word'),toast=$('#toast')
let toastTimer
function saved(result){
 word.disabled=false
 if(result===1)tick(word)
 toast.textContent=result===1?'تم حفظ ملف Word':result===0?'أُلغي التصدير':'تعذّر الحفظ، اختر مجلداً آخر'
 toast.hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>toast.hidden=true,3200)
}
function exported(){
 const result=Phone.takeExport()
 if(result>-2)saved(result)
}
function exportWord(){
 let text=out.textContent.trim()
 if(!text)return
 word.disabled=true;Phone.word(text)
}
word.onclick=exportWord
function persist(){
 const value=out.textContent
 if(value!==previous){Phone.save(value);previous=value}
}
const editor=$('#editor'),rows=$('#rows'),search=$('input'),confirmBox=$('#confirm')
let entries=JSON.parse(Phone.library())
$('#manual').onclick=()=>{
 if(mode==='live'||mode==='ending')return
 page('edit')
 editor.focus({preventScroll:true})
 const end=editor.value.length
 editor.setSelectionRange(end,end)
 editor.scrollTop=editor.scrollHeight
}
function message(msg,ms=2400){
 toast.textContent=msg;toast.hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>toast.hidden=true,ms)
}
function ask(title,body,ok,{yes='تأكيد',no='إلغاء',other}={}){
 $('#confirm strong').textContent=title;$('#confirm p').textContent=body
 $('#accept').onclick=()=>{confirmBox.close();ok()}
 $('#cancel').onclick=()=>{confirmBox.close();other?.()}
 $('#accept').textContent=yes;$('#cancel').textContent=no
 present(confirmBox)
}
function page(id){
 endTransition()
 if(id!=='record'&&(mode==='live'||mode==='ending')){message('أوقف الاستماع أولاً');return}
 if(id!==document.body.dataset.page)editor.blur()
 if(id!==document.body.dataset.page)squash($('nav'))
 document.body.dataset.page=id
 for(const tab of document.querySelectorAll('nav button')){
 if(tab.dataset.tab===id)tab.setAttribute('aria-current','page')
 else tab.removeAttribute('aria-current')
 }
 if(id==='edit'&&editor.value!==out.textContent)editor.value=out.textContent
 if(id==='saved')list()
 editActions()
 wake()
 jump.hidden=id!=='record'||!document.body.classList.contains('live')||follow
}
for(const tab of document.querySelectorAll('nav button'))tab.onclick=()=>{if(tab.dataset.tab===document.body.dataset.page)return;editor.classList.add('manual');page(tab.dataset.tab)}
function editActions(){
 const empty=!out.textContent.trim()
 $('#archive').disabled=empty
 $('#archive').classList.toggle('kept',!empty&&receipt?.text!==out.textContent&&entries.some(item=>item.text===out.textContent))
 word.disabled=copyEdit.disabled=empty
}
function updateText(value){
 if(mode==='writing')$('#manual span').textContent=value?'متابعة الكتابة':'ابدأ الكتابة'
 out.textContent=value;persist();base=value;follow=true;editActions()
 document.body.classList.toggle('has',!!value)
 copy.disabled=!value;clearBtn.disabled=!value
}
editor.addEventListener('pointerdown',endTransition)
window.addEventListener('resize',endTransition)
editor.oninput=()=>updateText(editor.value)
// Android writes in the background. Success is announced only when it confirms the write.
let receipt
function saveEntries(note,text){
 receipt={id:Phone.librarySave(JSON.stringify(entries)),note,text}
}
function stored(id,ok){
 if(!receipt||id<receipt.id)return
 if(!ok){
  if(!receipt.failed)message('لم يكتمل الحفظ بعد. نعيد المحاولة تلقائياً.',5000)
  receipt.failed=true
  return
 }
 const {note}=receipt
 receipt=null
 editActions()
 message(note)
}
function storeEntry(){
 let text=out.textContent
 if(!text.trim()){message('لا يوجد نص لحفظه');return}
 if(!entries.some(item=>item.text===text)){
 entries.unshift({date:Date.now(),text});saveEntries('حُفظت نسخة في النصوص',text)
 }else if(receipt?.text!==text)message('هذا النص محفوظ في النصوص')
 editActions()
}
$('#archive').onclick=storeEntry
search.oninput=list
// Compare letters only: hamza seats, diacritics, tatweel and digit style should not hide a match.
function plain(value){
 return value.normalize('NFKD').replace(/[\p{M}\u0640]/gu,'').replace(/\u0671/g,'ا').replace(/ى/g,'ي').replace(/ة/g,'ه')
  .replace(/[٠-٩]/g,d=>d.charCodeAt(0)-0x660).toLowerCase()
}
const folded=new WeakMap()
function matches(item,query){
 if(!folded.has(item))folded.set(item,plain(item.text))
 return folded.get(item).includes(query)
}
function list(){
 rows.replaceChildren()
 const query=plain(search.value.trim())
 for(const item of entries){
 if(!matches(item,query))continue
 let row=document.createElement('div'),load=document.createElement('button'),remove=document.createElement('button')
 let title=document.createElement('strong'),meta=document.createElement('small')
 title.textContent=item.text.trim().slice(0,100);meta.textContent=new Date(item.date).toLocaleString('ar',{day:'numeric',month:'short',hour:'numeric',minute:'2-digit'})
 load.append(title,meta);remove.textContent='حذف'
 load.onclick=()=>{
 const open=()=>{updateText(item.text);clock.textContent='00:00';page('edit')}
 if(out.textContent.trim()&&out.textContent!==item.text)ask('فتح هذه النسخة؟','سنحفظ نسخة من النص الحالي قبل فتح النص المختار.',()=>{storeEntry();open()})
 else open()
 }
 const erase=()=>{entries=entries.filter(x=>x!==item);saveEntries('حُذفت النسخة');list()}
 remove.onclick=()=>ask('حذف النسخة المحفوظة؟','سيبقى نص الإملاء الحالي كما هو. للحذف مباشرة، اضغط مطوّلاً على «حذف».',erase)
 hold(remove,erase)
 row.append(load,remove);rows.append(row)
 }
 if(!rows.children.length)rows.textContent=search.value?'لا توجد نتائج':'اضغط «حفظ نسخة» من شاشة التحرير لإضافة نص هنا.'
}

previous=Phone.restore()
if(previous){
 base=previous
 out.textContent=previous
 document.body.classList.add('has')
 copy.disabled=false
 requestAnimationFrame(()=>{out.scrollTop=out.scrollHeight})
}
document.addEventListener('visibilitychange',()=>{if(document.hidden&&mode==='ready'){endTransition();persist()}})
page('record');syncNow()
if(previous&&mode!=='live'&&mode!=='ending'&&Phone.takeRecovery()){
 page('edit')
 editor.scrollTop=editor.scrollHeight
 message('استعدنا آخر مسوّدة محفوظة على الجهاز')
}
const storage=Phone.storageNotice()
if(storage)message(storage==='repaired'?'استعدنا نصوصك المحفوظة من نسختها الاحتياطية.':'تعذّرت قراءة بعض النصوص. احتفظنا ببياناتها ولم نحذفها.',6000)
exported()
$('#about small').textContent='SATR  ·  V1  ·  '+Phone.build()




const about=$('#about')
for(let n=0;n<12;n++){
 const line=document.createElementNS('http://www.w3.org/2000/svg','path')
 line.setAttribute('d','M-5 60 C65 '+(12+n*8)+' 92 '+(115-n*11)+' 170 60 S268 '+(110-10*n)+' 345 60')
 line.setAttribute('pathLength','1')
 line.style.animationDelay=(n*31)+'ms'
 $('#ripples').append(line)
}
$('#brand').onclick=()=>present(about)
$('#dismiss').onclick=()=>about.close()
for(const box of [about,confirmBox])box.onclick=e=>{
 const b=box.getBoundingClientRect()
 if(e.target===box&&(e.clientX<b.left||e.clientX>b.right||e.clientY<b.top||e.clientY>b.bottom))box.close()
}
$('#github').onclick=()=>Phone.github()
