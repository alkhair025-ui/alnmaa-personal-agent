package com.alnmaa.agent;

/** Half duplex response gate. All timestamps are elapsed realtime, not wall time.
 * Keep the microphone closed across pauses between network audio chunks.
 * Reopen only after the model finishes AND queued/hardware audio and the echo tail drain.
 */
final class LiveTurnGate {
 static final long ECHO_TAIL_MS=850;
 private boolean responding;
 private long holdUntil,lastProgress;
 synchronized void response(long now){
  responding=true;lastProgress=now;holdUntil=Math.max(holdUntil,now+ECHO_TAIL_MS);
 }
 synchronized void complete(long now){
  responding=false;lastProgress=now;holdUntil=Math.max(holdUntil,now+ECHO_TAIL_MS);
 }
 synchronized void completeQuiet(long now){responding=false;lastProgress=now;holdUntil=0;}
 synchronized boolean blocked(long now,long estimatedPlaybackEnd,boolean pendingAudio){
  return responding||pendingAudio||now<Math.max(holdUntil,estimatedPlaybackEnd>0?estimatedPlaybackEnd+ECHO_TAIL_MS:0);
 }
 synchronized boolean timedOut(long now){
  return responding&&now-lastProgress>90000;
 }
 synchronized void reset(){responding=false;holdUntil=0;lastProgress=0;}
}
