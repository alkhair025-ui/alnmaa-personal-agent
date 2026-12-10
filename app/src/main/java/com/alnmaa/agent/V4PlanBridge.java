package com.alnmaa.agent;

import com.alnmaa.agent.v3.V3TaskPlan;
import com.alnmaa.agent.v3.V3LegacyPlan;

/** Correct a singleton semantic plan that chose the WhatsApp-only path.
 * Route only to existing, locally authorized navigation operations. Never
 * add a step, infer a recipient, expand app permissions, or retry a dispatch. */
final class V4PlanBridge {
 enum Route { NONE, BACK, TELEGRAM_SAVED }
 static Route choose(V3TaskPlan plan,V4RequestInput input,String foreground){
  if(plan==null||plan.steps().size()!=1||input==null||!input.ready()||
     foreground==null||foreground.isEmpty()||V3LegacyPlan.whatsapp(foreground))return Route.NONE;
  String raw=NamaAddress.command(input.text).trim();
  if(raw.isEmpty()||raw.matches("(?s).*[؟?؛;،,\\p{Cntrl}].*"))return Route.NONE;
  V3TaskPlan.Step step=plan.steps().get(0);
  if("back".equals(step.action())&&step.value().isEmpty()&&LiveDirectNavigation.back(raw)&&
     !"اطلع".equals(LiveDirectNavigation.clean(raw)))return Route.BACK;
  if("open_chat".equals(step.action())&&("org.telegram.messenger".equals(foreground)||
      "org.telegram.messenger.web".equals(foreground))&&saved(step.value())&&
      saved(V3SpokenChat.requested(raw)))return Route.TELEGRAM_SAVED;
  return Route.NONE;
 }
 private static boolean saved(String raw){
  return LiveNavigationPolicy.savedMessagesLabel(LiveCommandIntent.norm(raw));
 }
 /** 'Home page' means a page in the app unless the user explicitly names
  * the phone/launcher or asks to exit. Do not dispatch GLOBAL_ACTION_HOME
  * for a page request merely because a model chose the home tool. */
 static boolean pageNotPhoneHome(String raw){
  String n=LiveCommandIntent.norm(NamaAddress.command(raw));
  String homePage=LiveCommandIntent.norm("الصفحة الرئيسية");
  String indefiniteHomePage=LiveCommandIntent.norm("صفحة رئيسية");
  if(!n.matches(".*(?:^| )(?:"+homePage+"|"+indefiniteHomePage+"|home page|home tab)(?: |$).*"))return false;
  if(n.matches(".*(?:^| )(?:اطلع من|اخرج من|سكر التطبيق|اغلق التطبيق|exit app|leave app|exit the app|leave the app)(?: |$).*"))return false;
  if(n.matches(".*(?:^| )(?:للهاتف|للموبايل|للجهاز|شاشه الهاتف|شاشه الموبايل|شاشه الجهاز|phone home page|device home page)(?: |$).*"))return false;
  return true;
 }
 private V4PlanBridge(){}
}
