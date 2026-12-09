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
  check(V3DialogueRelease.trialReply(true,"","مرحبا",false,false,false),"trial dialogue streams");
  check(!V3DialogueRelease.trialReply(false,"","مرحبا",false,false,false),"normal mode unchanged");
  check(!V3DialogueRelease.trialReply(true,"افتح واتساب","مرحبا",false,false,false),"current typed command");
  check(!V3DialogueRelease.trialReply(true,"","",false,false,false),"no current speech");
  check(!V3DialogueRelease.trialReply(true,"","افتح واتساب",false,true,false),"action-like request held");
  check(!V3DialogueRelease.trialReply(true,"","مرحبا",false,false,true),"unverified completion claim");
  check(!V3DialogueRelease.trialReply(true,"","مرحبا",true,false,false),"truncated speech held");
  check(V3DialogueRelease.generatedReply(true,false,"","مرحبا شلونك",true,false,false,false,true,true,false),"generated dialogue");
  check(V3DialogueRelease.generatedReply(true,false,"كيفك","",true,false,false,false,true,true,false),"typed dialogue");
  check(!V3DialogueRelease.generatedReply(false,false,"","مرحبا",true,false,false,false,true,true,false),"still generating");
  check(!V3DialogueRelease.generatedReply(true,true,"","مرحبا",true,false,false,false,true,true,false),"interrupted");
  check(!V3DialogueRelease.generatedReply(true,false,"","كيف",false,false,false,false,true,true,false),"partial");
  check(!V3DialogueRelease.generatedReply(true,false,"","مرحبا",true,true,false,false,true,true,false),"truncated");
  check(!V3DialogueRelease.generatedReply(true,false,"مرحبا","مرحبا",true,false,false,false,true,true,false),"mixed");
  check(!V3DialogueRelease.generatedReply(true,false,"","",true,false,false,false,true,true,false),"missing input");
  check(!V3DialogueRelease.generatedReply(true,false,"","افتح التطبيق",true,false,true,false,true,true,false),"action");
  check(!V3DialogueRelease.generatedReply(true,false,"","مرحبا",true,false,false,true,true,true,false),"pending action");
  check(!V3DialogueRelease.generatedReply(true,false,"","مرحبا",true,false,false,false,false,true,false),"no transcript");
  check(!V3DialogueRelease.generatedReply(true,false,"","مرحبا",true,false,false,false,true,false,false),"no audio");
  check(!V3DialogueRelease.generatedReply(true,false,"","مرحبا",true,false,false,false,true,true,true),"unverified claim");
  System.out.println("V3DialogueReleaseTest passed");
 }
}
