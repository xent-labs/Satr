<div align="center">

<img src="docs/wordmark.png" width="300" alt="شعار سَطْر في الوضعين الفاتح والداكن"/>

# سَطْر · SATR

**ركّز بالاجتماع. وسَطْر بيكتب.**

تفريغ عربي لحظي على أندرويد، يعمل على هاتفك دون إنترنت.

## [⬇ تحميل سَطْر V1 للأندرويد · APK](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1.apk)

[صفحة الإصدار](https://github.com/xent-labs/Satr/releases/latest) &nbsp; · &nbsp; [دليل الاستخدام](#start) &nbsp; · &nbsp; [للمطوّرين](#developers) &nbsp; · &nbsp; [English](#english)

<img src="docs/satr.png" width="650" alt="سَطْر بالمظهر الفاتح قبل الإملاء والداكن أثناء ظهور النص"/>

**Android 8+** &nbsp; / &nbsp; **العربية** &nbsp; / &nbsp; **بدون حساب**

</div>

<a id="start"></a>
## من الكلام إلى النص

1. **حمّل** [Satr-V1.apk](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1.apk) وافتحه على هاتفك لتثبيته. الملف يشمل كل ما تحتاجه للتفريغ.
2. **اختر الشامية أو الفصحى** واضغط «بدء الإملاء». اسمح بالميكروفون عند الطلب.
3. **ابدأ الحديث** وشاهد الكلمات أثناء كلامك. الكلمات المسطّرة مؤقتة وقد تتغيّر مع اكتمال الجملة.
4. **اضغط إيقاف** لفتح النص في المحرّر بعد اكتمال التفريغ. يمكنك تعديل النص ونسخه أو حفظ نسخة وتصدير مستند Word.

| ما تريد فعله | كيف يساعدك سَطْر |
| ---: | ---: |
| متابعة الاجتماع والشاشة مقفلة | ابدأ الإملاء قبل قفل الشاشة واسمح بالإشعارات لتتمكن من الإيقاف من الإشعار. |
| تفريغ تسجيل موجود | اختر «استيراد ملف» وحدّد تسجيلاً محفوظاً على الجهاز. يعتمد دعم الصيغ على الهاتف. |
| إضافة ملاحظاتك | اختر «كتابة يدوية» أو افتح «التحرير» للعودة إلى المسوّدة. |
| الرجوع إلى نص قديم | اختر «حفظ نسخة» في المحرّر، ثم ابحث عنها في تبويب «النصوص». |
| مشاركة النص | اختر «تصدير Word» وحدّد مكان حفظ ملف DOCX باتجاه عربي. |

## الخصوصية والحفظ

تجري معالجة الكلام على الهاتف. لا يطلب التطبيق إذن الإنترنت، ولا يحفظ تسجيل الميكروفون كملف صوتي. يفتح رابط GitHub في متصفح خارجي عند اختياره.

تُحفظ المسوّدة والمكتبة محلياً باستخدام Android Keystore وAES-GCM. يحتفظ التطبيق بنقطة استرداد مشفّرة للمسوّدة. إذا انقطعت الجلسة، يُفتح آخر نص محفوظ دون إعادة تشغيل الميكروفون. قد يضيع ما لم تكتمل معالجته أو كتابته على القرص.

**صدّر النصوص المهمّة قبل حذف التطبيق أو مسح بياناته.** النسخ داخل المكتبة تُحذف مع بيانات التطبيق. تخضع الحافظة والمستندات المصدّرة لإعدادات الجهاز ومكان الحفظ.

## متطلبات التشغيل

أندرويد 8 أو أحدث مع Android System WebView حديث يدعم WebAssembly SIMD. تختلف سرعة التفريغ ودقّته حسب الجهاز والضجيج واللهجة. راجع الأسماء والأرقام قبل مشاركة النص. قد تؤثر قيود النظام على استمرار الجلسات الطويلة في الخلفية.

<a id="developers"></a>
## للمطوّرين

**[المصدر الكامل المطابق للإصدار مع ملفات الصوت والتراخيص](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1-Source.zip)**

لإعادة بناء التطبيق الكامل فك ضغط الحزمة أعلاه، ثم نفّذ الأوامر التالية من المجلد الذي يحتوي على `gradlew`. يتطلب البناء JDK 17 وAndroid SDK 35 وNode.js مع npm.

```sh
npm ci --ignore-scripts
./gradlew -PwithSpeech=true assembleRelease
```

استخدم `.\gradlew.bat` على Windows. وقّع حزمة الإصدار الناتجة بمفتاحك. ملفات Git العادية مخصّصة للتطوير وتبني المحرّر فقط عبر `./gradlew assembleDebug`. مكوّنات التفريغ مرفقة في حزمة المصدر الكاملة ضمن Releases.

[مسار الصوت](docs/speech.md) · [الواجهة](src/main/assets/app.js) · [الحفظ](src/main/java/io/madar/local/PrivateNotes.java) · [تصدير Word](src/main/java/io/madar/local/WordFile.java) · [الإبلاغ عن مشكلة](https://github.com/xent-labs/Satr/issues)

<a id="english"></a>
## English

[Download Satr V1 for Android](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1.apk). Install the APK and start dictating in Levantine or Modern Standard Arabic. Live transcription, audio file import, encrypted drafts and Word export work on device without an account or a separate download.

For a full build, use the matching source archive in [Releases](https://github.com/xent-labs/Satr/releases/latest). A plain Git checkout builds the writing interface only.

## الترخيص

كود التطبيق متاح وفق [GNU GPL v3](LICENSE). خط IBM Plex مرفق وفق [SIL Open Font License 1.1](OFL.txt). تتضمّن حزمة المصدر الكاملة إشعارات المكوّنات الخارجية وتراخيصها وتعليمات البناء.

