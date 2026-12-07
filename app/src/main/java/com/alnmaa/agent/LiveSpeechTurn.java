package com.alnmaa.agent;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Local, bounded PCM16 turn detection for explicit Live activity boundaries.
 * No audio leaves this class until speech is detected. A response/echo block
 * discards pre-roll instead of feeding zeros or previously captured samples.
 * Energy detection is a conservative heuristic, not speaker identification.
 */
final class LiveSpeechTurn {
 interface Sink {
  boolean start();
  boolean audio(byte[] pcm);
  boolean end();
 }
 private static final int BYTES_PER_MS=32;
 private static final int PREFIX_BYTES=320*BYTES_PER_MS;
 private static final int START_BYTES=120*BYTES_PER_MS;
 private static final int SILENCE_BYTES=1200*BYTES_PER_MS;
 private static final int MAX_TURN_BYTES=45000*BYTES_PER_MS;
 private final ArrayDeque<byte[]> prefix=new ArrayDeque<>();
 private int prefixBytes,loudBytes,quietBytes,turnBytes;
 private double noise=80;
 private boolean active;
 boolean isActive(){return active;}
 private static double rms(byte[] pcm,int length){
  double sum=0;int count=length/2;
  for(int i=0;i<length-1;i+=2){
   int sample=(short)((pcm[i]&255)|(pcm[i+1]<<8));
   sum+=(double)sample*sample;
  }
  return count==0?0:Math.sqrt(sum/count);
 }
 private void clearPrefix(){prefix.clear();prefixBytes=0;loudBytes=0;}
 void reset(){active=false;quietBytes=0;turnBytes=0;clearPrefix();}
 boolean accept(byte[] pcm,int length,boolean blocked,Sink sink){
  if(blocked){
   // A server response or text request unexpectedly overtaking input is not
   // permission to replay the partial utterance. Explicitly end it once.
   boolean wasActive=active;reset();return !wasActive||sink.end();
  }
  if(length<=0||length>pcm.length||(length&1)!=0)return true;
  double level=rms(pcm,length);
  boolean voiced=level>=Math.max(280,Math.min(1800,noise*3.2));
  byte[] frame=Arrays.copyOf(pcm,length);
  if(!active){
   if(!voiced)noise=0.98*noise+0.02*Math.min(500,level);
   prefix.addLast(frame);prefixBytes+=length;
   while(prefixBytes>PREFIX_BYTES&&prefix.size()>1)prefixBytes-=prefix.removeFirst().length;
   loudBytes=voiced?loudBytes+length:0;
   if(loudBytes<START_BYTES)return true;
   if(!sink.start()){reset();return false;}
   active=true;turnBytes=0;quietBytes=0;
   for(byte[] buffered:prefix){if(!sink.audio(buffered)){reset();return false;}turnBytes+=buffered.length;}
   clearPrefix();return true;
  }
  if(!sink.audio(frame)){reset();return false;}
  turnBytes+=length;quietBytes=voiced?0:quietBytes+length;
  if(quietBytes>=SILENCE_BYTES||turnBytes>=MAX_TURN_BYTES){
   reset();return sink.end();
  }
  return true;
 }
}
