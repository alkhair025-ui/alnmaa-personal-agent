package com.alnmaa.agent;
public final class V3DialogueReleaseTest {
 private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  check(V3DialogueRelease.completedReply("مرحبا","",false),"typed greeting in voice mode");
  check(V3DialogueRelease.completedReply("تمام كمل حديثك","",false),"typed conversational follow-up");
  check(V3DialogueRelease.completedReply("","كيفك",false),"spoken conversation");
  check(!V3DialogueRelease.completedReply(""," ",false),"no current user input");
  check(!V3DialogueRelease.completedReply("افتح واتساب","",true),"unverified claim must not play");
  check(!V3DialogueRelease.completedReply("","افتح واتساب",true),"spoken unverified claim must not play");
  check(V3DialogueRelease.closedQuestion("كيفك",true,false,true),"closed question can stream without action authorization");
  check(!V3DialogueRelease.closedQuestion("كيف",false,false,true),"partial question remains held");
  check(!V3DialogueRelease.closedQuestion("كيفك",true,true,true),"truncated question remains held");
  check(!V3DialogueRelease.closedQuestion("افتح واتساب",true,false,false),"non-question remains on execution path");
  System.out.println("V3DialogueReleaseTest passed");
 }
}
