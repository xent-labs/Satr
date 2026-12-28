package io.madar.local;
import java.io.*;
import java.util.*;
import java.nio.*;
import java.nio.file.*;
public class PcmTest{
 public static void main(String[] args)throws Exception{
 byte[] ref=new byte[32000];new Random(17).nextBytes(ref);
 for(int hz:new int[]{8000,16000,22050,44100,48000,96000}){
  for(int channels:new int[]{1,2})for(int fmt:new int[]{2,3,4,21,22}){
   ByteArrayOutputStream o=new ByteArrayOutputStream();
   PcmStream ps=new PcmStream((b,n)->o.write(b,0,n));ps.format(hz,channels,fmt);
   for(int at=0;at<hz;){
    int n=Math.min(hz-at,391);
    ByteBuffer b=ByteBuffer.allocate(n*channels*4).order(ByteOrder.LITTLE_ENDIAN);
    for(int i=0;i<n*channels;i++){
     if(fmt==2)b.putShort((short)8192);
     if(fmt==3)b.put((byte)160);
     if(fmt==4)b.putFloat(.25f);
     if(fmt==21)b.put((byte)0).putShort((short)8192);
     if(fmt==22)b.putInt(8192<<16);
    }
    b.flip();ps.read(b);at+=n;
   }
   ps.finish();if(o.size()!=32000)throw new Error();
   for(byte v:o.toByteArray())if(v!=0&&v!=32)throw new Error();
  }
 }
 ByteArrayOutputStream out=new ByteArrayOutputStream();
 PcmStream ps=new PcmStream((b,n)->out.write(b,0,n));ps.format(48000,2,2);
 ByteBuffer in=ByteBuffer.wrap(ref).order(ByteOrder.LITTLE_ENDIAN);
 ByteBuffer data=ByteBuffer.allocate(ref.length*6).order(ByteOrder.LITTLE_ENDIAN);
 while(in.hasRemaining()){short v=in.getShort();for(int i=0;i<6;i++)data.putShort(v);}
 data.flip();ps.read(data);ps.finish();
 if(!Arrays.equals(out.toByteArray(),ref))throw new Error();

 System.out.println("PASS: 60 PCM combinations and exact stereo 48 kHz -> mono 16 kHz");
 }
}
