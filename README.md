<div align="center">

# سَطْر &nbsp; · &nbsp; SATR

**اكتب بالعربية. ارجع إلى آخر سطر. خذ نصّك معك.**

Arabic-first writing and local transcription for Android

[دليل البدء](#start) &nbsp; · &nbsp; [داخل المشروع](#inside) &nbsp; · &nbsp; [الاختبارات](#checks) &nbsp; · &nbsp; [English](#english)

![معاينة واجهة سطر من اليمين إلى اليسار، مكتبة النصوص والمحرّر الليلي ومساحة الكتابة](docs/screens.png)

**Android 8+** &nbsp; / &nbsp; **Java 17** &nbsp; / &nbsp; **RTL** &nbsp; / &nbsp; **V1**

</div>

## من المسوّدة إلى المستند

تبدأ الفكرة أحياناً بسطر واحد. افتح **سَطْر** واكتب، ثم ارجع لاحقاً لتجد المسوّدة حيث تركتها. احفظ نسخة عند كل مرحلة مهمّة، وابحث عنها في مكتبتك أو صدّرها إلى Word مع اتجاه النص العربي.

> [!IMPORTANT]
> **ماذا تحصل عليه عند بناء هذا المستودع؟** محرّر عربي ومكتبة نصوص يعملان محلياً. يتضمّن المصدر أيضاً مسار التقاط الصوت واستيراده، لكن مكوّن التعرّف على الكلام وملفاته غير مرفقة. لذلك يُخفي البناء الافتراضي أدوات الإملاء والاستيراد ولا يطلب إذن الميكروفون. لا ينزّل التطبيق مكوّنات إضافية عند التشغيل.

| الميزة | كيف تستخدمها |
| ---: | ---: |
| الكتابة | اختر **ابدأ الكتابة**. تتبع الواجهة المظهر الفاتح أو الداكن للنظام. |
| المسوّدة | تُحفَظ التغييرات تلقائياً على جهازك. اختر **متابعة الكتابة** للرجوع إليها. |
| الأرشفة | اضغط **حفظ نسخة** للاحتفاظ بالنص الحالي قبل تعديله. لن تتكرر النسخ المتطابقة. |
| البحث | افتح **النصوص** واكتب جزءاً من النص، ثم اختر النسخة المطلوبة. |
| التصدير | من **التحرير** اختر **تصدير Word** وحدّد مكان حفظ ملف `.docx`. |

الصورة أعلاه معاينة لواجهة البناء العام باستخدام نصوص تجريبية. يوضّح [دليل الصوت](docs/speech.md) كيف تصل النتائج الجزئية إلى الشاشة أثناء الكلام عند إضافة مكوّن محلي متوافق.

<a id="start"></a>
## شغّله على جهازك

ستحتاج إلى JDK 17 وAndroid SDK 35 وهاتف أو محاكي يعمل بنظام Android 8 أو أحدث مع Android System WebView حديث. عرّف `ANDROID_HOME` أو اضبط مسار SDK من Android Studio. يتطلّب تنزيل أدوات البناء والتبعيات اتصالاً في المرة الأولى.

```sh
git clone https://github.com/xent-labs/Satr.git
cd Satr
./gradlew assembleDebug
```

على Windows من PowerShell استخدم `.\gradlew.bat assembleDebug`. يمكنك أيضاً فتح المجلد مباشرة في Android Studio. لا تحتاج نسخة التطوير إلى Node.js.

**لتثبيت النسخة التجريبية** بعد تحديد جهاز واحد في ADB

```sh
adb install -r build/outputs/apk/debug/Satr-debug.apk
```

معرّف التطبيق العام هو `io.madar.local.community`. بياناته منفصلة عن أي تثبيت يحمل معرّفاً آخر.

<details>
<summary><strong>بناء نسخة الإصدار وفحصها</strong></summary>

يستخدم بناء الإصدار Node.js وnpm لتصغير JavaScript عبر Terser، وR8 لتقليص كود أندرويد. شغّل الأوامر التالية من جذر المشروع.

```sh
npm ci --ignore-scripts
./gradlew clean coreTests assembleDebug assembleRelease lintRelease
```

تجد الحزمة غير الموقّعة في `build/outputs/apk/release/Satr-release-unsigned.apk`. استخدم مفتاحك الخاص للتوقيع إذا كنت ستوزّع نسخة. أبقِ مفاتيح التوقيع خارج المستودع.

</details>

## بياناتك على جهازك

- لا يطلب البناء العام إذن الإنترنت أو الميكروفون. يفتح رابط GitHub من «حول» في تطبيق خارجي عند اختياره.
- يستخدم التطبيق Android Keystore وAES-GCM لحفظ المسوّدة والمكتبة في مساحة التطبيق الخاصة. الحفظ غير متزامن، وقد لا يكتمل آخر تعديل إذا أُوقفت العملية فجأة.
- يحتفظ التطبيق بنقطة استرداد مشفّرة للمسوّدة في ملف منفصل ويستخدمها إذا فُقد السجل الأساسي أو تعذّرت قراءته. يُحذف الملف عند حفظ المسوّدة الفارغة. يتطلّب الاسترداد بقاء مفتاح الجهاز سليماً، ولا يشمل المكتبة.
- تُحذف البيانات المحلية عند مسح بيانات التطبيق أو إزالته. **حفظ نسخة** يضيف النص إلى المكتبة نفسها. استخدم **تصدير Word** للاحتفاظ بنسخة مستقلة.
- بعد النسخ أو التصدير، تخضع الحافظة والمستند لإعدادات الجهاز ومكان الحفظ الذي اخترته.

<a id="inside"></a>
## داخل المشروع

| المسار | المسؤولية |
| --- | ---: |
| [MainActivity.java](src/main/java/io/madar/local/MainActivity.java) | واجهة Android، اختيار الملفات وربط المحرّر بوظائف الجهاز |
| [app.js](src/main/assets/app.js) · [style.css](src/main/assets/style.css) | إدارة المسوّدة والتبويبات وحركة الخيوط عبر Canvas |
| [PrivateNotes.java](src/main/java/io/madar/local/PrivateNotes.java) | تشفير البيانات المحلية وجدولة الكتابة على القرص |
| [WordFile.java](src/main/java/io/madar/local/WordFile.java) | توليد مستند DOCX بفقرات عربية من اليمين إلى اليسار |
| [DictationService.java](src/main/java/io/madar/local/DictationService.java) | إدارة جلسة الصوت والنتائج المؤقتة والنهائية في البناء الاختياري |
| [AudioImport.java](src/main/java/io/madar/local/AudioImport.java) · [PcmStream.java](src/main/java/io/madar/local/PcmStream.java) | فك الصوت وتحويله إلى قناة واحدة بتردّد 16 كيلوهرتز |
| [src/writing](src/writing) · [src/speech](src/speech) | فصل تنفيذ الميكروفون وأذوناته عن البناء الافتراضي |

<a id="checks"></a>
## الاختبارات والمساهمة

شغّل `./gradlew coreTests` لاختبار تحويل الصوت في 60 تركيبة من معدّلات العيّنات والقنوات والصيغ، والتحقق من اتجاه العربية وفواصل الأسطر والرموز الخاصة داخل مستند Word. تُولَّد بيانات الصوت للاختبار محلياً. هذه الاختبارات لا تقيس دقّة التعرّف على الكلام.

لتجربة التغييرات يدوياً، اكتب فقرتين بالعربية، واحفظ نسخة، ثم عدّل المسودة وأعد فتح التطبيق. تحقّق من أن النص المعدّل عاد وأن النسخة الأقدم ما زالت في المكتبة. صدّر المستند وافتحه في قارئ يدعم DOCX.

يتضمّن الاختبار أيضاً محاكاة أربع ساعات من إشعارات المعالجة واختبار مهلة التوقّف وحدّ إعادة الاتصال. المحاكاة لا تقيس الأداء الفعلي للميكروفون. تدعم الواجهة تدوير الشاشة وتضيق أدواتها عند تقليل ارتفاع النافذة.

**أولويات الصيانة** هي اختبار الاسترداد على أجهزة حقيقية ومراجعة دورة حياة WebView وخدمة الصوت. عند [الإبلاغ عن مشكلة](https://github.com/xent-labs/Satr/issues)، اذكر إصدار Android وWebView وخطوات إعادة المشكلة واستخدم نصاً تجريبياً يحفظ خصوصيتك.

<a id="english"></a>
## English

Satr is an Arabic-first Android writing app. The public build includes an RTL editor, encrypted local drafts, searchable snapshots, and DOCX export. It works offline and requests neither microphone nor internet access.

The optional speech pipeline supports streaming partial results and file input. The recognizer and its assets are **not distributed here**. See the [integration contract](docs/speech.md). Build the editor with JDK 17, Android SDK 35 and `./gradlew assembleDebug`. Run `./gradlew coreTests` for the JVM checks.

## الترخيص

كود التطبيق متاح وفق [GNU GPL v3](LICENSE). خط IBM Plex مرفق وفق [SIL Open Font License 1.1](OFL.txt). تبقى تراخيص أدوات البناء والمكوّنات الخارجية مستقلة. راجع شروط أي مكوّن تضيفه قبل إعادة التوزيع.
