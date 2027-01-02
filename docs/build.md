# بناء سَطْر

[العودة إلى صفحة التطبيق](../README.md) · [واجهة معالجة الصوت](speech.md)

## اختيار الحزمة

- **للتثبيت على هاتفك** حمّل [ملف APK الجاهز](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1.apk).
- **لبناء التطبيق مع التفريغ** فكّ ضغط [Satr-V1-Source.zip](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1-Source.zip). تتضمّن الحزمة مجلد `local-speech/` ومصادر المكوّنات المرفقة وإشعاراتها. اقرأ `BUILD.md` داخلها.
- **للعمل على الكتابة والتحرير** استخدم نسخة Git العادية. لا تحتاج إلى ملفات التفريغ.

## إعداد البيئة

استخدم JDK 17 وAndroid SDK 35 وNode.js مع npm. اضبط `ANDROID_HOME` على مسار Android SDK. نفّذ الأوامر من المجلد الذي يحتوي على `gradlew`. في Windows استبدل `./gradlew` بـ `.\gradlew.bat`.

### التطبيق الكامل

من مجلد حزمة المصدر الكاملة، ثبّت أدوات البناء ثم أنشئ نسخة الإصدار.

```sh
npm ci --ignore-scripts
./gradlew -PwithSpeech=true assembleRelease
```

ستجد الملف غير الموقّع في `build/outputs/apk/release/`. استخدم `zipalign` ثم `apksigner` لتوقيعه بمفتاحك. للتجربة المحلية يمكنك بناء نسخة تصحيح موقّعة تلقائياً بالأمر التالي.

```sh
./gradlew -PwithSpeech=true assembleDebug
```

يجب أن يتطابق توقيع التطبيق مع توقيع النسخة المثبّتة لتحديثها. صدّر نصوصك قبل إزالة أي نسخة.

### نسخة الكتابة والتحرير

من نسخة Git العادية، نفّذ الأمر التالي دون تفعيل خيار التفريغ.

```sh
./gradlew assembleDebug
```

### نسخة بمعرّف خاص

لتثبيت نسختك بجانب النسخة المنشورة، أو لتحديث نسخة شخصية سابقة من الكود نفسه، مرّر معرّف التطبيق ثم وقّع الملف بمفتاح تلك النسخة.

```sh
./gradlew -PwithSpeech=true -PappId=com.example.satr assembleRelease
```

### الاختبارات

```sh
./gradlew coreTests
npm test
```

تغطي الاختبارات تحويل الصوت وتصدير مستندات Word ومراقبة تقدّم الجلسة والبحث العربي وتأكيد الحفظ. لا تقيس دقة التفريغ. راجع [اختبارات الدمج على الهاتف](speech.md) للتحقق من مسار الصوت.

## خريطة المصدر

| المكوّن | الملف |
| --- | --- |
| الواجهة والإملاء | [app.js](../src/main/assets/app.js) |
| معالجة جلسات الخلفية | [DictationService.java](../src/main/java/io/madar/local/DictationService.java) |
| استيراد الصوت | [AudioImport.java](../src/main/java/io/madar/local/AudioImport.java) |
| حفظ النصوص | [PrivateNotes.java](../src/main/java/io/madar/local/PrivateNotes.java) |
| تصدير المستندات | [WordFile.java](../src/main/java/io/madar/local/WordFile.java) |

قبل إعادة التوزيع، راجع [ترخيص التطبيق](../LICENSE) و[ترخيص الخط](../OFL.txt) وإشعارات المكوّنات في `local-speech/NOTICE.txt` داخل حزمة المصدر الكاملة.
