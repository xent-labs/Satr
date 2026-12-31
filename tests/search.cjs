// Runs the shipped search normaliser without a browser.
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert')
const app=fs.readFileSync(path.join(__dirname,'../src/main/assets/app.js'),'utf8')
const source=app.match(/function plain\(value\)\{[\s\S]*?\n\}/)
assert(source,'plain() not found')
const plain=new Function(source[0]+';return plain')()
for(const [query,text] of [['افكار','أفكار لمقال'],['الاصدار','خطة الإصدار'],['اخر','آخر الكلام'],['مدرسه','المدرسة'],
 ['مستشفي','مستشفى المدينة'],['سطر','سَطْر'],['سطر','ســطر'],['مسوول','مسؤول'],['2026','عام ٢٠٢٦'],['word','تصدير Word']])
 assert(plain(text).includes(plain(query)),query+' should match '+text)
assert(!plain('كتاب').includes(plain('كاتب')),'different words must stay different')
console.log('PASS: Arabic search ignores hamza, diacritics, tatweel and digit style')
