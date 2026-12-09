package com.alnmaa.agent;

import java.util.Arrays;

/** Optional deterministic acceleration for unambiguous, complete navigation
 * requests. Not an intent router: all other language remains with the model.
 * No screen text, recipient, draft, guessed click or external side effect. */
final class V4FastNavigation {
 final String operation,value;
 private V4FastNavigation(String operation,String value){this.operation=operation;this.value=value;}
 static V4FastNavigation parse(V4RequestInput input,boolean closed,boolean live){
  if(input==null||!input.ready()||!closed||!live)return null;
  if(input.text.indexOf('?')>=0||input.text.indexOf('؟')>=0)return null;
  String raw=NamaAddress.actionClause(input.text).trim();
  if(raw.isEmpty()||raw.length()>120||raw.matches("(?s).*[؟?؛;،,\\p{Cntrl}].*"))return null;
  String n=LiveDirectNavigation.clean(raw);
  if(LiveDirectNavigation.home(raw))return new V4FastNavigation("home","");
  if(LiveDirectNavigation.back(raw)&&!"اطلع".equals(n))return new V4FastNavigation("back","");
  if(Arrays.asList("ارجع للمحادثات","ارجع لقائمه المحادثات","ارجع للدردشات").contains(n))
   return new V4FastNavigation("tab","chats");
  String tab=LiveDirectNavigation.tab(raw);
  // A bare noun could be a conversational topic. Require a navigation verb.
  if(!tab.isEmpty()&&n.matches("^(?:افتح(?:لي)?|روح(?:لي)?|فوت(?:لي)?|ادخل(?:لي)?|انتقل|حول(?:ني)?|اضغط|اكبس|اختار|اختر|رجعني|وديني) .+$"))
   return new V4FastNavigation("tab",tab);
  if(Arrays.asList("مرر لتحت","مرر للاسفل","مرر للاسفل شوي","مرر لاسفل","مرر تحت","انزل لتحت","انزل للاسفل","انزل شوي","سكرول لتحت","scroll down").contains(n))
   return new V4FastNavigation("scroll","down");
  if(Arrays.asList("مرر لفوق","مرر للاعلى","مرر للاعلى شوي","مرر لاعلى","مرر فوق","اطلع لفوق","اطلع للاعلى","اطلع شوي لفوق","سكرول لفوق","scroll up").contains(n))
   return new V4FastNavigation("scroll","up");
  return null;
 }
 boolean eligible(String foreground){
  if(foreground==null||foreground.isEmpty())return false;
  return !"tab".equals(operation)||V4TabPilot.supported(foreground,value);
 }
}
