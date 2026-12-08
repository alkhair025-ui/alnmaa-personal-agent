package com.alnmaa.agent;
public final class LiveInputEvidenceTest {
 private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  LiveInputEvidence evidence=new LiveInputEvidence();
  check(!evidence.ready(false,false,""),"no input");
  evidence.observe("افتح",true,false);
  check(!evidence.ready(false,false,"افتح"),"legacy partial");
  evidence.observe("افتح واتساب ثم روح للتحديثات",false,false);
  check(evidence.ready(false,false,"افتح واتساب ثم روح للتحديثات"),"documented inputTranscription without finished");
  check(!evidence.ready(false,true,"افتح"),"truncated");
  evidence.reset();
  check(!evidence.ready(false,false,"old transcript"),"previous turn");
  check(evidence.ready(true,false,"typed command"),"typed request");
  check(!evidence.ready(true,false,""),"empty request");
  System.out.println("LiveInputEvidenceTest passed");
 }
}
