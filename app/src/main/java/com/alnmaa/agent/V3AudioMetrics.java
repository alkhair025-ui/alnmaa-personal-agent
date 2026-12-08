package com.alnmaa.agent;

/** Session-local audio counters; no captured PCM or transcript retained.
 * At 16 kHz mono PCM16, 32 bytes = one millisecond of captured audio.
 * High energy during a block may be echo/noise, not identified speech. */
final class V3AudioMetrics {
 private long blockedBytes,blockedEnergyBytes,capturedBytes,forwardedBytes,bufferWaitMs,bufferStarts,taskOnlyBytes,playbackOnlyBytes,bothBytes,transitionBytes;
 synchronized void reset(){blockedBytes=blockedEnergyBytes=capturedBytes=forwardedBytes=bufferWaitMs=bufferStarts=taskOnlyBytes=playbackOnlyBytes=bothBytes=transitionBytes=0;}
 synchronized void captured(int bytes,boolean blocked,int rms){captured(bytes,blocked,rms,false,false);}
 synchronized void captured(int bytes,boolean blocked,int rms,boolean task,boolean playback){
  if(bytes<=0||(bytes&1)!=0)return;
  capturedBytes+=bytes;
  if(blocked){
   blockedBytes+=bytes;if(rms>=280)blockedEnergyBytes+=bytes;
   if(task&&playback)bothBytes+=bytes;else if(task)taskOnlyBytes+=bytes;else if(playback)playbackOnlyBytes+=bytes;else transitionBytes+=bytes;
  }
 }
 synchronized void forwarded(int bytes){if(bytes>0&&(bytes&1)==0)forwardedBytes+=bytes;}
 synchronized void bufferWait(long ms){bufferStarts++;bufferWaitMs+=Math.max(0,ms);}
 synchronized String report(){return "capture_ms="+capturedBytes/32+" | forwarded_ms="+forwardedBytes/32+" | blocked_ms="+blockedBytes/32+
  " | blocked_high_energy_ms="+blockedEnergyBytes/32+" | blocked_task_only_ms="+taskOnlyBytes/32+" | blocked_playback_only_ms="+playbackOnlyBytes/32+" | blocked_task_and_playback_ms="+bothBytes/32+" | blocked_transition_ms="+transitionBytes/32+" | playback_buffer_wait_ms="+bufferWaitMs+" | playback_buffer_starts="+bufferStarts+
  " | high energy may be echo/noise, not identified speech";}
 static final class Jitter {
  static final int MIN_MS=240,MAX_MS=600;
  private int target=MIN_MS,lastUnderruns=-1;
  private long stableSince=-1;
  int targetMs(){return target;}
  void observe(int underruns,long now){
   if(underruns<0)return;
   if(lastUnderruns<0||underruns<lastUnderruns){lastUnderruns=underruns;stableSince=now;return;}
   if(underruns>lastUnderruns){target=Math.min(MAX_MS,target+80);stableSince=now;}
   else if(stableSince>=0&&now-stableSince>=20000){target=Math.max(MIN_MS,target-40);stableSince=now;}
   lastUnderruns=underruns;
  }
 }
}
