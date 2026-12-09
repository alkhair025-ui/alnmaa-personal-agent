package com.alnmaa.agent;

/** Session-local audio counters; no captured PCM or transcript retained.
 * At 16 kHz mono PCM16, 32 bytes = one millisecond of captured audio.
 * High energy during a block may be echo/noise, not identified speech. */
final class V3AudioMetrics {
 private long replyReleaseCount,replyReleaseWaitMs,replyReleaseMaxMs,replyDiscardCount,replyDiscardWaitMs;
 private long generationEvents,generationReleases,generationToTurnCount,generationToTurnMs,generationToTurnMaxMs;
 private long inputFinalMarkers,inputPartialMarkers,inputUnmarked,lateInputs,completedNavigationFallbacks;
 private long blockedBytes,blockedEnergyBytes,capturedBytes,forwardedBytes,bufferWaitMs,bufferStarts,taskOnlyBytes,playbackOnlyBytes,bothBytes,transitionBytes,pauseEnds,pauseSkips;
 synchronized void reset(){blockedBytes=blockedEnergyBytes=capturedBytes=forwardedBytes=bufferWaitMs=bufferStarts=taskOnlyBytes=playbackOnlyBytes=bothBytes=transitionBytes=pauseEnds=pauseSkips=0;replyReleaseCount=replyReleaseWaitMs=replyReleaseMaxMs=replyDiscardCount=replyDiscardWaitMs=0;generationEvents=generationReleases=generationToTurnCount=generationToTurnMs=generationToTurnMaxMs=0;inputFinalMarkers=inputPartialMarkers=inputUnmarked=lateInputs=completedNavigationFallbacks=0;}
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
 synchronized void pauseEnded(){pauseEnds++;}
 synchronized void pauseSkipped(){pauseSkips++;}
 synchronized void bufferWait(long ms){bufferStarts++;bufferWaitMs+=Math.max(0,ms);}
 synchronized void replyHeld(long ms,boolean released){
  ms=Math.max(0,ms);
  if(released){replyReleaseCount++;replyReleaseWaitMs+=ms;replyReleaseMaxMs=Math.max(replyReleaseMaxMs,ms);}
  else {replyDiscardCount++;replyDiscardWaitMs+=ms;}
 }
 synchronized void inputMarker(boolean present,boolean finished){
  if(!present)inputUnmarked++;else if(finished)inputFinalMarkers++;else inputPartialMarkers++;
 }
 synchronized void lateInput(){lateInputs++;}
 synchronized void completedNavigation(){completedNavigationFallbacks++;}
 synchronized void generationCompleted(){generationEvents++;}
 synchronized void generationReleased(){generationReleases++;}
 synchronized void generationToTurn(long ms){
  if(ms<0)return;generationToTurnCount++;generationToTurnMs+=ms;generationToTurnMaxMs=Math.max(generationToTurnMaxMs,ms);
 }
 synchronized String report(){return "capture_ms="+capturedBytes/32+" | forwarded_ms="+forwardedBytes/32+" | blocked_ms="+blockedBytes/32+
  " | blocked_high_energy_ms="+blockedEnergyBytes/32+" | blocked_task_only_ms="+taskOnlyBytes/32+" | blocked_playback_only_ms="+playbackOnlyBytes/32+" | blocked_task_and_playback_ms="+bothBytes/32+" | blocked_transition_ms="+transitionBytes/32+" | playback_buffer_wait_ms="+bufferWaitMs+" | playback_buffer_starts="+bufferStarts+
  " | audio_stream_pause_ends="+pauseEnds+" | audio_stream_pause_skipped_tool_busy="+pauseSkips+" | dialogue_hold_released_count="+replyReleaseCount+" | dialogue_hold_release_wait_ms="+replyReleaseWaitMs+" | dialogue_hold_release_max_ms="+replyReleaseMaxMs+" | dialogue_hold_discarded_count="+replyDiscardCount+" | dialogue_hold_discard_wait_ms="+replyDiscardWaitMs+" | generation_complete_events="+generationEvents+" | dialogue_generation_releases="+generationReleases+
  " | generation_to_turn_count="+generationToTurnCount+" | generation_to_turn_total_ms="+generationToTurnMs+
  " | generation_to_turn_max_ms="+generationToTurnMaxMs+
  " | input_final_markers="+inputFinalMarkers+" | input_partial_markers="+inputPartialMarkers+" | input_unmarked_events="+inputUnmarked+
  " | late_text_after_close="+lateInputs+" | completed_navigation_fallbacks="+completedNavigationFallbacks+
  " | high energy may be echo/noise, not identified speech";}
 /** Tracks actual locally gated streaming pauses; no PCM retained. */
 static final class StreamPause {
  static final long MIN_PAUSE_MS=1000;
  private long lastForwarded=-1;
  private boolean paused;
  void forwarded(long now){lastForwarded=now;paused=false;}
  void blocked(long now){if(lastForwarded>=0&&now>=lastForwarded)paused=true;}
  boolean longPause(long now){return paused&&lastForwarded>=0&&now-lastForwarded>=MIN_PAUSE_MS;}
  boolean shouldEnd(long now,boolean toolBusy){return !toolBusy&&longPause(now);}
  void ended(){lastForwarded=-1;paused=false;}
 }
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
