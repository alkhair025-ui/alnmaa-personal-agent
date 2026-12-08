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
  g.start(true,true);
  check(!g.permitsVoiceAction(),"speaker echo trial blocks spoken actions for the entire session");
  check(g.captureDecision(true,true,false,false,8,8)==V3BargeIn.Capture.OVERLAP,"verified speaker trial overlap");
  check(g.captureDecision(true,true,false,false,8,-1)==V3BargeIn.Capture.BLOCK,"AEC disabled or route lost");
  g.completed(false,true);check(!g.permitsVoiceAction(),"turn completion cannot authorize speaker trial action");
  g.start(false,false);check(g.permitsVoiceAction(),"new normal session restores guarded actions");
  System.out.println("V3BargeInTest passed");
 }
}
