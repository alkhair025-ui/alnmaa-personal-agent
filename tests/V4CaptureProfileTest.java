package com.alnmaa.agent;
public final class V4CaptureProfileTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  V4CaptureProfile normal=V4CaptureProfile.select(false,false,false);
  check(normal==V4CaptureProfile.STANDARD&&!normal.processed()&&!normal.overlapOptIn(),"unchanged default");
  V4CaptureProfile enhanced=V4CaptureProfile.select(false,false,true);
  check(enhanced==V4CaptureProfile.ENHANCED_COMMANDS&&enhanced.processed()&&!enhanced.overlapOptIn()&&!enhanced.conversationOnly(),"normal action policy retained");
  check(enhanced.acceptProcessing(true,false)&&enhanced.acceptProcessing(false,true)&&enhanced.acceptProcessing(true,true),"available effects independently useful");
  check(!enhanced.acceptProcessing(false,false)&&enhanced.source(false,false).isEmpty(),"no effect -> ordinary capture fallback");
  check("VOICE_COMMUNICATION_AEC_NS".equals(enhanced.source(true,true)),"diagnose actual enabled effects");
  check("VOICE_COMMUNICATION_NS".equals(enhanced.source(false,true)),"noise-only");
  V4CaptureProfile trial=V4CaptureProfile.select(true,true,true);
  check(trial==V4CaptureProfile.SPEAKER_TRIAL&&trial.conversationOnly()&&trial.overlapOptIn(),"original speaker trial has priority");
  check(!trial.acceptProcessing(false,true)&&trial.acceptProcessing(true,false),"speaker trial still needs AEC");
  V4CaptureProfile headset=V4CaptureProfile.select(false,true,true);
  check(headset==V4CaptureProfile.HEADSET&&headset.overlapOptIn()&&!headset.processed(),"headset priority and original policy");
  V3BargeIn gate=new V3BargeIn();
  gate.start(enhanced.overlapOptIn(),enhanced.conversationOnly());
  check(gate.captureDecision(true,true,false,false,5,5)==V3BargeIn.Capture.BLOCK,"AEC/NS never unlock overlap in command profile");
  check(gate.captureDecision(false,false,false,false,-1,-1)==V3BargeIn.Capture.FORWARD&&gate.permitsVoiceAction(),"clean normal commands unchanged");
  gate.start(trial.overlapOptIn(),trial.conversationOnly());
  check(!gate.permitsVoiceAction(),"speaker trial remains conversation only");
  System.out.println("V4CaptureProfileTest passed");
 }
}
