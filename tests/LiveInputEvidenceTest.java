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
  evidence.reset();evidence.observe("اطلع من التطبيق",false,false);
  check(evidence.completedNavigation(true,false,true,false,false,"اطلع من التطبيق",2000,1500,1200),"completed stable unmarked navigation");
  check(!evidence.completedNavigation(false,false,true,false,false,"اطلع من التطبيق",2000,1500,1200),"no provider completion");
  check(!evidence.completedNavigation(true,true,true,false,false,"اطلع من التطبيق",2000,1500,1200),"interrupted turn");
  check(!evidence.completedNavigation(true,false,true,false,false,"اطلع من التطبيق",2000,1800,1200),"recent text");
  check(!evidence.completedNavigation(true,false,true,false,false,"اطلع من التطبيق",2000,1500,1700),"new voice after transcript");
  check(!evidence.completedNavigation(true,false,true,false,false,"اطلع من التطبيق",2000,1500,1400),"insufficient quiet");
  check(!evidence.completedNavigation(true,false,false,false,false,"اطلع من التطبيق",2000,1500,1200),"voice quarantine");
  check(!evidence.completedNavigation(true,false,true,true,false,"اطلع من التطبيق",2000,1500,1200),"typed overlap");
  check(!evidence.completedNavigation(true,false,true,false,true,"اطلع من التطبيق",2000,1500,1200),"truncated input");
  evidence.observe("ارجع",true,false);
  check(!evidence.completedNavigation(true,false,true,false,false,"ارجع",2000,1500,1200),"explicit unfinished marker");
  evidence.reset();evidence.observe("ارجع",true,true);evidence.lateText();
  check(evidence.conflicted()&&!evidence.ready(true,false,"ارجع افتح تطبيق"),"late text cannot authorize closed turn");
  evidence.reset();check(!evidence.conflicted()&&!evidence.ready(false,false,"old text"),"new turn clears conflict not evidence");
  System.out.println("LiveInputEvidenceTest passed");
 }
}
