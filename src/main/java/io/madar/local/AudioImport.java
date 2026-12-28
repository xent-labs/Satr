package io.madar.local;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

final class AudioImport {
    private static void setFormat(PcmStream pcm,MediaFormat f)throws IOException{
        pcm.format(f.getInteger(MediaFormat.KEY_SAMPLE_RATE),f.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
            f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT);
    }
    static void decode(Context c,Uri uri,BooleanSupplier active,PcmStream.Sink sink,LongConsumer duration)throws IOException{
        MediaExtractor extractor=new MediaExtractor();
        MediaCodec decoder=null;
        PcmStream pcm=new PcmStream(sink);
        try{
            extractor.setDataSource(c,uri,null);
            MediaFormat format=null;String mime=null;
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat f=extractor.getTrackFormat(i);
                String type=f.getString(MediaFormat.KEY_MIME);
                if(type!=null&&type.startsWith("audio/")){
                    extractor.selectTrack(i);format=f;mime=type;break;
                }
            }
            if(format==null)throw new IOException();
            if(format.containsKey(MediaFormat.KEY_DURATION))duration.accept(format.getLong(MediaFormat.KEY_DURATION));
            if("audio/raw".equals(mime)){
                setFormat(pcm,format);
                ByteBuffer data=ByteBuffer.allocateDirect(1024*1024);
                while(active.getAsBoolean()){
                    data.clear();
                    int n=extractor.readSampleData(data,0);
                    if(n<0)break;
                    data.position(0);data.limit(n);pcm.read(data);
                    if(!extractor.advance())break;
                }
            }else{
                decoder=MediaCodec.createDecoderByType(mime);
                decoder.configure(format,null,null,0);
                decoder.start();
                MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
                boolean inputDone=false,configured=false;
                int retries=0;
                while(active.getAsBoolean()){
                    if(!inputDone){
                        int slot=decoder.dequeueInputBuffer(5000);
                        if(slot>=0){
                            ByteBuffer buf=decoder.getInputBuffer(slot);
                            if(buf==null)throw new IOException();
                            buf.clear();
                            int n=extractor.readSampleData(buf,0);
                            if(n<0){
                                decoder.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                inputDone=true;
                            }else{
                                decoder.queueInputBuffer(slot,0,n,extractor.getSampleTime(),0);
                                extractor.advance();
                            }
                            retries=0;
                        }
                    }
                    int i=decoder.dequeueOutputBuffer(info,10000);
                    if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                        setFormat(pcm,decoder.getOutputFormat());configured=true;
                    }else if(i>=0){
                        retries=0;
                        try{
                            if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                                if(!configured){setFormat(pcm,decoder.getOutputFormat());configured=true;}
                                ByteBuffer buf=decoder.getOutputBuffer(i);
                                if(buf==null)throw new IOException();
                                buf.position(info.offset);buf.limit(info.offset+info.size);
                                pcm.read(buf);
                            }
                        }finally{decoder.releaseOutputBuffer(i,false);}
                        if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
                    }else if(++retries>1200)throw new IOException();
                }
            }
            if(active.getAsBoolean())pcm.finish();
        }finally{
            if(decoder!=null)decoder.release();
            extractor.release();
        }
    }
}
