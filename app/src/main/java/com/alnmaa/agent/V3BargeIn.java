package com.alnmaa.agent;

/** An opt-in experimental conversation interruption policy.
 * Overlapping input is never authorization for a phone action. */
final class V3BargeIn {
 enum Capture { FORWARD, BLOCK, OVERLAP }
 private boolean enabled,quarantined,interrupted;
 synchronized void start(boolean enabled){this.enabled=enabled;quarantined=interrupted=false;}
 synchronized boolean canOverlap(boolean confirmedHeadset,boolean taskPending,boolean actualPlayback){
  return enabled&&confirmedHeadset&&!taskPending&&actualPlayback;
 }
 /** Check both ends of each read. Unknown or changed routes and active tasks fail closed.
  * Overlap includes the echo tail, including a read spanning playback end. */
 synchronized Capture captureDecision(boolean playbackBefore,boolean playbackAfter,boolean taskBefore,boolean taskAfter,int routeBefore,int routeAfter){
  if(taskBefore||taskAfter)return Capture.BLOCK;
  if(!playbackBefore&&!playbackAfter)return Capture.FORWARD;
  return enabled&&routeBefore>0&&routeBefore==routeAfter?Capture.OVERLAP:Capture.BLOCK;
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
