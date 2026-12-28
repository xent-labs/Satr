# Satr · Live Arabic transcription for Android

[Download the APK](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1.apk) · [Release notes](https://github.com/xent-labs/Satr/releases/latest) · [العربية](../README.md)

Satr transcribes Levantine and Modern Standard Arabic as you speak. The APK includes everything needed for offline transcription. You need Android 8 or later and a recent Android System WebView with WebAssembly SIMD support.

1. Choose Levantine Arabic (الشامية) or Modern Standard Arabic (الفصحى).
2. Tap **بدء الإملاء** and allow microphone access. Underlined words may change as you speak. You can lock the screen and stop dictation from the notification.
3. Tap **إيقاف الإملاء** to finish. Review the text, save a copy with **حفظ نسخة**, or choose **تصدير Word** to export a right-to-left DOCX.

To transcribe an existing recording, select **استيراد ملف**. Supported formats depend on your device.

## Privacy and recovery

Satr has no internet permission. It does not save microphone audio as a recording. Drafts and saved notes are encrypted locally. If a session is interrupted, Satr restores the last saved text. Unprocessed words may be lost. Export important notes before clearing app data or uninstalling.

## Building from source

For the full app, download the [matching source archive](https://github.com/xent-labs/Satr/releases/latest/download/Satr-V1-Source.zip) and follow its included `BUILD.md`. A plain Git checkout builds the writing interface only. See the [speech integration guide](speech.md), [GPL-3.0 license](../LICENSE) and [font license](../OFL.txt).
