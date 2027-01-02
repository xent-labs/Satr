// Runs the shipped save-confirmation code against a slow and a failing disk.
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert')
const app=fs.readFileSync(path.join(__dirname,'../src/main/assets/app.js'),'utf8').replace(/\r/g,'')
const source=app.match(/let receipt\nfunction saveEntries[\s\S]*?\n\}\nfunction stored[\s\S]*?\n\}/)
assert(source,'save confirmation not found')
const shown=[];let ticket=0
const {saveEntries,stored}=new Function('Phone','entries','message','editActions',source[0]+';return {saveEntries,stored}')(
 {librarySave:()=>++ticket},[],text=>shown.push(text),()=>{})
saveEntries('first','a')
assert.deepEqual(shown,[],'nothing is announced before the write')
stored(1,true);assert.deepEqual(shown,['first'])
stored(1,true);assert.equal(shown.length,1,'a confirmation is announced once')
saveEntries('second','b');saveEntries('third','c')
stored(2,true);assert.equal(shown.length,1,'an older write does not confirm a newer change')
stored(3,false);stored(3,false);assert.equal(shown.length,2,'a failure is reported once')
assert.notEqual(shown[1],'third')
stored(3,true);assert.equal(shown[2],'third','the retry is confirmed when it succeeds')
console.log('PASS: saving is announced only after the write is confirmed')
