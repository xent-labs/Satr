package io.madar.local;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Downmix interleaved decoder output, keeping resampling phase across buffers. */
final class PcmStream {
    interface Sink { void send(byte[] data,int length)throws IOException; }
    private final Sink sink;
    private final byte[] block=new byte[3200];
    private int used,rate,channels,format,weight;
    private double sum;
    long samples;
    PcmStream(Sink sink){this.sink=sink;}
    void format(int hz,int count,int encoding)throws IOException{
        if(hz<4000||hz>384000||count<1||count>32)throw new IOException();
        if(rate!=hz){weight=0;sum=0;}
        rate=hz;channels=count;format=encoding;
    }
    void read(ByteBuffer input)throws IOException{
        input.order(ByteOrder.LITTLE_ENDIAN);
        int size;
        switch(format){
            case 2:size=2;break;
            case 3:size=1;break;
            case 21:size=3;break;
            case 22:case 4:size=4;break;
            default:throw new IOException();
        }
        if(channels<=0||input.remaining()%(size*channels)!=0)throw new IOException();
        while(input.hasRemaining()){
            double sample=0;
            for(int j=0;j<channels;j++){
                switch(format){
                    case 2:sample+=input.getShort();break;
                    case 3:sample+=((input.get()&255)-128)*256;break;
                    case 4:sample+=input.getFloat()*32768.;break;
                    case 21:sample+=((input.get()&255)|((input.get()&255)<<8)|(input.get()<<16))/256.;break;
                    case 22:sample+=input.getInt()/65536.;break;
                }
            }
            sample/=channels;
            int remain=16000;
            while(remain>0){
                int n=Math.min(rate-weight,remain);
                sum+=n*sample;weight+=n;remain-=n;
                if(weight==rate){emit(sum/weight);weight=0;sum=0;}
            }
        }
    }
    private void emit(double value)throws IOException{
        int v=(int)Math.max(-32768,Math.min(32767,Math.round(value)));
        block[used++]=(byte)v;block[used++]=(byte)(v>>8);samples++;
        if(used==block.length){sink.send(block,used);used=0;}
    }
    void finish()throws IOException{
        if(weight>0)emit(sum/weight);
        if(used>0)sink.send(block,used);
        if(samples==0)throw new IOException();
    }
}
