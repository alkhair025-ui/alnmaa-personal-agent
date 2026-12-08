package com.alnmaa.agent;
public final class V3BargeInTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  V3BargeIn g=new V3BargeIn();
  g.start(false);check(!g.canOverlap(true,false,true),"opt in");
  check(g.captureDecision(true,false,false,false,5,5)==V3BargeIn.Capture.BLOCK,"stable mode still blocks");
  check(g.captureDecision(false,false,false,false,-1,-1)==V3BargeIn.Capture.FORWARD,"normal unguarded capture");
  g.start(true);check(!g.canOverlap(false,false,true),"unknown route blocked");
  check(!g.canOverlap(true,true,true),"running task protected");
  check(!g.canOverlap(true,false,false),"no playback");
  check(g.canOverlap(true,false,true),"verified headset");
  check(g.captureDecision(true,true,false,false,5,5)==V3BargeIn.Capture.OVERLAP,"same verified route");
  check(g.captureDecision(true,false,false,false,5,5)==V3BargeIn.Capture.OVERLAP,"playback ends mid-read on unchanged private route");
  check(g.captureDecision(false,true,false,false,5,5)==V3BargeIn.Capture.OVERLAP,"playback starts mid-read on unchanged private route");
  check(g.captureDecision(true,false,false,false,5,-1)==V3BargeIn.Capture.BLOCK,"unplug or uncertain route");
  check(g.captureDecision(true,true,false,false,5,6)==V3BargeIn.Capture.BLOCK,"changed route");
  check(g.captureDecision(false,true,false,false,-1,5)==V3BargeIn.Capture.BLOCK,"unknown start route");
  check(g.captureDecision(true,true,true,false,5,5)==V3BargeIn.Capture.BLOCK,"task ends mid-read");
  check(g.captureDecision(false,false,false,true,5,5)==V3BargeIn.Capture.BLOCK,"task begins mid-read");
  g.overlappingCapture();check(!g.permitsVoiceAction(),"overlap never authorizes action");
  g.serverInterrupted();g.completed(true,true);check(!g.permitsVoiceAction(),"old interruption completion");
  g.completed(false,false);check(!g.permitsVoiceAction(),"no new input");
  g.completed(false,true);check(g.permitsVoiceAction(),"subsequent fresh turn may proceed");
  g.start(false);check(g.permitsVoiceAction(),"new session clears quarantine");
  System.out.println("V3BargeInTest passed");
 }
}
