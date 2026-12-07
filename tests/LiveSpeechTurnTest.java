package com.alnmaa.agent;

import java.util.ArrayList;
import java.util.List;

public final class LiveSpeechTurnTest {
 private static final byte[] SILENT=frame(0),LOUD=frame(1500);
 private static byte[] frame(int value){
  byte[] pcm=new byte[1280]; // 40 ms at 16 kHz PCM16 mono
  for(int i=0;i<pcm.length;i+=2){pcm[i]=(byte)value;pcm[i+1]=(byte)(value>>8);}
  return pcm;
 }
 private static void check(boolean pass,String label){if(!pass)throw new AssertionError(label);}
 private static final class Trace implements LiveSpeechTurn.Sink{
  final List<String> events=new ArrayList<>();
  boolean open,failAudio;
  int frames,starts,ends;
  public boolean start(){check(!open,"nested start");open=true;starts++;events.add("start");return true;}
  public boolean audio(byte[] pcm){check(open,"audio outside activity");check(pcm.length==1280,"PCM frame size");if(failAudio)return false;frames++;events.add("audio");return true;}
  public boolean end(){check(open,"end without start");open=false;ends++;events.add("end");return true;}
 }
 private static void feed(LiveSpeechTurn v,Trace t,byte[] pcm,boolean blocked,int count){
  for(int i=0;i<count;i++)check(v.accept(pcm,pcm.length,blocked,t),"frame accepted");
 }
 public static void main(String[] args){
  LiveSpeechTurn v=new LiveSpeechTurn();Trace t=new Trace();
  feed(v,t,SILENT,false,100);
  check(t.events.isEmpty(),"idle silence never reaches server");
  feed(v,t,LOUD,false,2);
  check(t.starts==0,"brief noise does not start a turn");
  feed(v,t,SILENT,false,1);
  feed(v,t,LOUD,false,3);
  check(t.starts==1&&v.isActive()&&t.frames==8,"speech starts once with bounded pre-roll");
  feed(v,t,SILENT,false,15);
  check(t.ends==0,"brief pause keeps same turn");
  feed(v,t,LOUD,false,4);
  feed(v,t,SILENT,false,29);
  check(t.ends==0,"silence below boundary");
  feed(v,t,SILENT,false,1);
  check(t.ends==1&&!v.isActive(),"one explicit end after 1200 ms silence");
  int before=t.frames;
  feed(v,t,LOUD,true,150);
  check(t.starts==1&&t.frames==before&&t.ends==1,"assistant audio and echo never sent");
  feed(v,t,LOUD,false,2);
  check(t.starts==1,"blocked samples never contribute to new turn");
  feed(v,t,LOUD,false,1);
  check(t.starts==2&&t.frames==before+3,"fresh speech only, without leaked pre-roll");
  feed(v,t,LOUD,true,1);
  check(t.ends==2&&!v.isActive(),"unexpected response ends in-flight input");
  feed(v,t,LOUD,true,20);
  check(t.ends==2,"blocked frames do not repeat end");
  feed(v,t,LOUD,false,3);
  feed(v,t,LOUD,false,1125);
  check(t.ends==3,"long continuous speech has bounded turn length");
  v=new LiveSpeechTurn();t=new Trace();
  feed(v,t,LOUD,false,2);t.failAudio=true;
  check(!v.accept(LOUD,LOUD.length,false,t)&&!v.isActive(),"send failure resets detector, requires reconnect");
  System.out.println("LiveSpeechTurn tests passed");
 }
}
