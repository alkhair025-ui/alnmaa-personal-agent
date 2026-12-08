package com.alnmaa.agent;
public final class LiveSemanticRoutingTest {
 private static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
 public static void main(String[] args){
  for(LiveFastCommand.Kind k:LiveFastCommand.Kind.values()){
   boolean guarded=k==LiveFastCommand.Kind.DELETE_MESSAGE||k.name().startsWith("ATTACH_");
   check(LiveSemanticRouting.localGuarded(k)==guarded,"routing "+k);
  }
  check(!LiveSemanticRouting.localGuarded(LiveFastCommand.Kind.TAB),"tab routed to Gemini");
  check(!LiveSemanticRouting.localGuarded(LiveFastCommand.Kind.APP),"app routed to Gemini");
  check(LiveCommandIntent.currentSend("ابعتها"),"explicit send stays guarded");
  for(String tab:new String[]{"chats","updates","calls","tools"})check(LiveSemanticRouting.canonicalTab(tab),"tab "+tab);
  for(String bad:new String[]{"","send","delete","Calls","unknown"})check(!LiveSemanticRouting.canonicalTab(bad),"reject "+bad);
  check(LiveSemanticRouting.semanticNavigationTool("live_navigate"),"semantic navigation");
  check(!LiveSemanticRouting.semanticNavigationTool("prepare_whatsapp_draft"),"draft preparation guarded");
  check(!LiveSemanticRouting.semanticNavigationTool("stop_session"),"session stop guarded");
  check(!LiveSemanticRouting.semanticNavigationTool("set_media_volume"),"non navigation guarded");
  System.out.println("LiveSemanticRoutingTest passed");
 }
}
