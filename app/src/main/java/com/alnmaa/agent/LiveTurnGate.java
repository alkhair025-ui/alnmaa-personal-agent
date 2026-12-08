package com.alnmaa.agent;

/** Separate server response progress from local audible playback. The microphone
 * stays open during model thinking, silent tools and held (not playing) audio.
 * Protect the speaker echo window using the actual local playback estimate. */
final class LiveTurnGate {
 static final long ECHO_TAIL_MS=350;
 private boolean responding;
 private long lastProgress;
 synchronized void response(long now){responding=true;lastProgress=now;}
 synchronized void complete(long now){responding=false;lastProgress=now;}
 synchronized void completeQuiet(long now){complete(now);}
 synchronized boolean blocked(long now,long estimatedPlaybackEnd,boolean pendingAudio){
  return pendingAudio||(estimatedPlaybackEnd>0&&now<estimatedPlaybackEnd+ECHO_TAIL_MS);
 }
 synchronized boolean timedOut(long now){return responding&&now-lastProgress>90000;}
 synchronized void reset(){responding=false;lastProgress=0;}
}
