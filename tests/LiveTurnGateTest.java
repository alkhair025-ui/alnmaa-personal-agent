package com.alnmaa.agent;
public final class LiveTurnGateTest {
 private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  LiveTurnGate gate=new LiveTurnGate();
  require(!gate.blocked(1,0,false),"initial mic open");
  gate.response(1000);
  require(!gate.blocked(1000,0,false),"tool or transcription alone is not playback");
  require(!gate.blocked(5000,0,false),"model thinking must not mute the mic");
  require(gate.blocked(5000,0,true),"queued audio still guards typed input and playback state");
  require(!gate.captureBlocked(5000,0),"startup buffering must not discard microphone PCM");
  gate.response(6000);
  require(!gate.timedOut(96000),"deadline relative to latest server progress");
  require(gate.timedOut(96001),"stalled reply detected");
  gate.complete(7000);
  require(!gate.timedOut(120000),"completed response cannot time out");
  require(gate.blocked(9000,0,true),"queued audio still protected");
  require(gate.blocked(10000,10300,false),"playing hardware protected");
  require(gate.blocked(10649,10300,false),"short echo tail protected");
  require(!gate.blocked(10650,10300,false),"mic opens after playback and tail");
  require(gate.captureBlocked(10000,10300),"capture rejects actual hardware playback");
  require(gate.captureBlocked(10649,10300),"capture retains echo tail");
  require(!gate.captureBlocked(10650,10300),"capture resumes immediately after echo tail");
  gate.response(12000);
  gate.complete(12500);
  require(!gate.blocked(12500,0,false),"text-only or silent completion never mutes");
  gate.response(14000);gate.completeQuiet(14001);
  require(!gate.blocked(14001,0,false),"silent tool does not mute");
  gate.reset();require(!gate.blocked(14002,0,false),"new audio generation clears gate");
  System.out.println("LiveTurnGate tests passed");
 }
}
