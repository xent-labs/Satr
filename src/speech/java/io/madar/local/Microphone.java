package io.madar.local;

import android.content.Context;
import android.media.*;

final class Microphone {
    static AudioRecord open(Context context) {
            int mono=AudioFormat.CHANNEL_IN_MONO,fmt=AudioFormat.ENCODING_PCM_16BIT;
            if(context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)throw new SecurityException();
            return new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,mono,fmt,
                    Math.max(16000,2*AudioRecord.getMinBufferSize(16000,mono,fmt)));
    }
}
