package com.alnmaa.agent;

/** An opt-in experimental conversation interruption policy.
 * Overlapping input is never authorization for a phone action. */
final class V3BargeIn {
 private boolean enabled,quarantined,interrupted;
 synchronized void start(boolean enabled){this.enabled=enabled;quarantined=interrupted=false;}
 synchronized boolean canOverlap(boolean confirmedHeadset,boolean taskPending,boolean actualPlayback){
  return enabled&&confirmedHeadset&&!taskPending&&actualPlayback;
 }
 synchronized void overlappingCapture(){if(enabled)quarantined=true;}
 synchronized void serverInterrupted(){if(enabled){quarantined=true;interrupted=true;}}
 synchronized boolean permitsVoiceAction(){return !quarantined;}
 synchronized void completed(boolean interruptedInMessage,boolean newInputPresent){
  if(interruptedInMessage)return;
  if(interrupted&&!newInputPresent)return;
  quarantined=false;interrupted=false;
 }
 synchronized String report(){return "headset_barge_in="+enabled+" | overlap_action_guard="+quarantined;}
}
