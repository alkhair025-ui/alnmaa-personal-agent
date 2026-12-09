package com.alnmaa.agent;

/** Separate server response progress from local audible playback. The microphone
 * stays open during model thinking, silent tools and held (not playing) audio.
 * Protect the speaker echo window using the actual local playback estimate. */
final class LiveTurnGate {
 static final long ECHO_TAIL_MS=350;
 private boolean responding;
 private long lastProgress;
 // Odd generation owns the microphone for a remote typed turn. Never reset
 // the counter to zero: a read spanning a begin/end must still be discarded.
 private long inputGeneration;
 synchronized void response(long now){responding=true;lastProgress=now;}
 synchronized void complete(long now){responding=false;lastProgress=now;}
 synchronized void completeQuiet(long now){complete(now);}
 synchronized boolean blocked(long now,long estimatedPlaybackEnd,boolean pendingAudio){
  return pendingAudio||(estimatedPlaybackEnd>0&&now<estimatedPlaybackEnd+ECHO_TAIL_MS);
 }
 /** Unplayed queued PCM cannot create acoustic echo. The caller serializes
  * the playback-end snapshot with hardware writes and checks both sides of
  * each microphone read. Keep the actual playback estimate and echo tail. */
 synchronized boolean captureBlocked(long now,long estimatedPlaybackEnd){
  return blocked(now,estimatedPlaybackEnd,false);
 }
 synchronized boolean timedOut(long now){return responding&&now-lastProgress>90000;}
 synchronized boolean canAcceptTyped(boolean spokenTurnPending,boolean toolPending){
  return !responding&&!typedInputActive()&&!spokenTurnPending&&!toolPending;
 }
 synchronized boolean beginTyped(){
  if(typedInputActive())return false;
  ++inputGeneration;return true;
 }
 synchronized boolean typedInputActive(){return (inputGeneration&1L)!=0;}
 synchronized long inputGeneration(){return inputGeneration;}
 synchronized boolean typedCaptureBlocked(long before){
  return before!=inputGeneration||typedInputActive();
 }
 synchronized void releaseTyped(){if(typedInputActive())++inputGeneration;}
 synchronized void reset(){responding=false;lastProgress=0;releaseTyped();}
}
