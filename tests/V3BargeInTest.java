package com.alnmaa.agent;
public final class V3BargeInTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  V3BargeIn g=new V3BargeIn();
  g.start(false);check(!g.canOverlap(true,false,true),"opt in");
  g.start(true);check(!g.canOverlap(false,false,true),"unknown route blocked");
  check(!g.canOverlap(true,true,true),"running task protected");
  check(!g.canOverlap(true,false,false),"no playback");
  check(g.canOverlap(true,false,true),"verified headset");
  g.overlappingCapture();check(!g.permitsVoiceAction(),"overlap never authorizes action");
  g.serverInterrupted();g.completed(true,true);check(!g.permitsVoiceAction(),"old interruption completion");
  g.completed(false,false);check(!g.permitsVoiceAction(),"no new input");
  g.completed(false,true);check(g.permitsVoiceAction(),"subsequent fresh turn may proceed");
  g.start(false);check(g.permitsVoiceAction(),"new session clears quarantine");
  System.out.println("V3BargeInTest passed");
 }
}
