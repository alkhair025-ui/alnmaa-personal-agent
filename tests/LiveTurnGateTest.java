package com.alnmaa.agent;

public final class LiveTurnGateTest {
 private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  LiveTurnGate gate=new LiveTurnGate();
  require(!gate.blocked(1,0,false),"initial microphone open");
  gate.response(1000);
  require(gate.blocked(1000,0,false),"response begins before playback");
  require(gate.blocked(5000,0,false),"silence between audio chunks must not open mic");
  gate.response(6000);
  require(!gate.timedOut(96000),"deadline is relative to most recent progress");
  require(gate.timedOut(96001),"stalled response detected");
  gate.complete(7000);
  require(!gate.timedOut(120000),"completed response cannot time out");
  require(gate.blocked(9000,0,true),"pending audio keeps gate closed");
  require(gate.blocked(10000,10300,false),"hardware audio keeps gate closed");
  require(gate.blocked(11149,10300,false),"echo tail keeps gate closed");
  require(!gate.blocked(11150,10300,false),"microphone opens after drain and echo tail");
  gate.response(12000);
  gate.complete(12500);
  require(gate.blocked(13349,0,false),"completion tail without playback");
  require(!gate.blocked(13350,0,false),"completion tail expires");
  gate.response(14000);
  gate.completeQuiet(14001);
  require(!gate.blocked(14001,0,false),"silent action has no synthetic echo tail");
  gate.response(14002);
  gate.reset();
  require(!gate.blocked(14001,0,false),"new audio generation clears old gate");
  System.out.println("LiveTurnGate tests passed");
 }
}
