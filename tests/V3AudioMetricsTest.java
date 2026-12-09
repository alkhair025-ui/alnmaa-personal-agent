package com.alnmaa.agent;
public final class V3AudioMetricsTest {
 static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
 public static void main(String[] args){
  V3AudioMetrics m=new V3AudioMetrics();
  m.captured(1280,false,500);m.forwarded(1280);
  m.captured(1280,true,500,true,false);m.captured(640,true,100,false,true);
  m.bufferWait(120);m.bufferWait(0);
  String report=m.report();
  check(report.contains("capture_ms=100"),report);
  check(report.contains("forwarded_ms=40"),report);
  check(report.contains("blocked_ms=60"),report);
  check(report.contains("blocked_high_energy_ms=40"),report);
  check(report.contains("blocked_task_only_ms=40"),report);
  check(report.contains("blocked_playback_only_ms=20"),report);
  m.captured(320,true,100,true,true);m.captured(320,true,100,false,false);
  check(m.report().contains("blocked_task_and_playback_ms=10"),m.report());
  check(m.report().contains("blocked_transition_ms=10"),m.report());
  check(report.contains("playback_buffer_wait_ms=120"),report);
  check(report.contains("playback_buffer_starts=2"),report);
  m.reset();check(m.report().contains("capture_ms=0"),"reset");
  V3AudioMetrics.StreamPause p=new V3AudioMetrics.StreamPause();
  p.blocked(1000);check(!p.shouldEnd(3000,false),"no audio to flush");
  p.forwarded(3000);check(!p.shouldEnd(4500,false),"no observed local pause");
  p.blocked(3040);check(!p.shouldEnd(3999,false),"short pause");
  check(!p.shouldEnd(4000,true),"never during pending tool");
  check(p.shouldEnd(4000,false),"flush paused stream once");
  p.ended();p.blocked(4040);check(!p.shouldEnd(9000,false),"no duplicate end");
  p.forwarded(9100);p.blocked(9140);check(p.shouldEnd(10100,false),"new pause after resume");
  p.forwarded(10140);check(!p.shouldEnd(11000,false),"normal resumed stream");
  m.pauseEnded();m.pauseSkipped();check(m.report().contains("audio_stream_pause_ends=1"),m.report());
  check(m.report().contains("audio_stream_pause_skipped_tool_busy=1"),m.report());
  m.replyHeld(200,true);m.replyHeld(350,true);m.replyHeld(80,false);
  check(m.report().contains("dialogue_hold_released_count=2"),m.report());
  check(m.report().contains("dialogue_hold_release_wait_ms=550"),m.report());
  check(m.report().contains("dialogue_hold_release_max_ms=350"),m.report());
  check(m.report().contains("dialogue_hold_discarded_count=1"),m.report());
  check(m.report().contains("dialogue_hold_discard_wait_ms=80"),m.report());
  m.generationCompleted();m.generationReleased();m.generationToTurn(420);m.generationToTurn(-1);m.generationToTurn(900);
  check(m.report().contains("generation_complete_events=1"),m.report());
  check(m.report().contains("dialogue_generation_releases=1"),m.report());
  check(m.report().contains("generation_to_turn_count=2"),m.report());
  check(m.report().contains("generation_to_turn_total_ms=1320"),m.report());
  check(m.report().contains("generation_to_turn_max_ms=900"),m.report());
  m.reset();check(m.report().contains("generation_complete_events=0")&&m.report().contains("dialogue_generation_releases=0"),"generation reset");
  check(m.report().contains("audio_stream_pause_ends=0"),m.report());
  check(m.report().contains("dialogue_hold_released_count=0"),m.report());
  V3AudioMetrics.Jitter j=new V3AudioMetrics.Jitter();
  check(j.targetMs()==240,"initial");
  j.observe(0,0);j.observe(1,100);check(j.targetMs()==320,"underrun");
  for(int i=2;i<12;i++)j.observe(i,100*i);
  check(j.targetMs()==600,"bounded increase");
  j.observe(11,22000);check(j.targetMs()==560,"stable decreases");
  for(int i=1;i<=20;i++)j.observe(11,22000+20000L*i);
  check(j.targetMs()==240,"bounded decrease");
  j.observe(0,500000);check(j.targetMs()==240,"counter reset");
  System.out.println("V3AudioMetricsTest passed");
 }
}
