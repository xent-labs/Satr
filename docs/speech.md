# Connecting a local speech runtime

The default Android build runs in writing mode. This document describes the optional interface for developers who already have a compatible local recognizer. The project does not fetch one.

## Build boundary

Place your own entry point in `local-speech/runtime.html` at the repository root. This directory is ignored by Git. It is packaged only when explicitly enabled.

```sh
./gradlew -PwithSpeech=true assembleDebug
```

The flag selects the microphone implementation and adds the speech manifest. A missing entry point fails the build. A working implementation must support the messages below. A blank HTML page cannot transcribe audio.

Use only code you trust. The entry point runs in a dedicated WebView with a native bridge. Network loads are blocked. Serve flat, uniquely named files under the internal origin. The local handler accepts HTML, JS, WASM and gzip-compressed `.pack` files. It decompresses the last type before returning data. Keep filenames distinct from the main UI assets.

## Message contract

The native service calls two JavaScript globals in the runtime page. Define both before signalling readiness.

| Direction | Call | Meaning |
| --- | --- | --- |
| Runtime → Android | `Host.ready()` | Initialisation completed. The service waits up to 60 seconds. |
| Android → runtime | `worker.postMessage({lang})` | Begin a fresh session. The language is `ar-Levantine` or `ar`. |
| Android → runtime | `feed(base64)` | Decode signed little-endian PCM16 at 16 kHz, mono. A typical 100 ms packet holds 3,200 bytes. |
| Runtime → Android | `Host.ack()` | Acknowledge each accepted packet once. At most eight packets can be outstanding. |
| Runtime → Android | `Host.words(fixed, pending)` | Send the cumulative committed text and the provisional suffix for this session. Preserve spaces between the two strings. |
| Android → runtime | `worker.postMessage({stop:true})` | Drain queued audio, then flush the last recognition result. |
| Runtime → Android | `Host.done()` | Signal completion after the final words have been delivered. |
| Runtime → Android | `Host.error()` | Report a fatal error. Stop emitting results for this session. |

Keep recognition work off the UI thread. The service prepends any existing draft, so a runtime must send only the current session’s text. It may keep the recognizer warm between sessions. Reset session state on every language message.

## Verification checklist

1. Build without the flag. Check that the editor opens, speech controls are hidden and no microphone permission is requested.
2. With a compatible runtime, deny microphone access once and check that writing still works.
3. Enable airplane mode, begin dictation, speak two short sentences and verify that provisional text appears before stopping.
4. Repeat with the screen locked. Stop from the notification, then reopen the editor and verify the last phrase.
5. Import a local recording and verify that the microphone stays idle. Test cancellation, silence, short final packets and unsupported formats.

These are integration checks to run on your device. The included JVM tests cover PCM conversion and DOCX generation independently of recognition.

Keep private assets, recordings, keys and generated packages out of commits. Review the licensing and redistribution terms of every external component before distributing a combined build.

## Interrupted sessions

After stop, the drain watchdog tracks the last acknowledgement or transcript update. A 45-second gap without progress ends the session. A full input queue or a 45-second wait for a free slot can also interrupt processing. The queue is finite, so slow devices can still fall behind.

On an invalidated audio recorder, the service can reopen the microphone twice per 60-second retry window. The UI warns that words may be missing. On Android 10 and later the app also reports when the system silences the microphone, for example during a call. When a session fails after producing words, the app opens the saved text in the editor and says that the session was interrupted. If the shared WebView renderer dies, the screen is rebuilt and the engine stays off until the user retries.

After an interrupted process, the app opens the latest saved nonempty draft in the editor. It never restarts recording automatically. No unprocessed audio is recovered.
