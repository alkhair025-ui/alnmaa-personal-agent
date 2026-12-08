package com.alnmaa.agent.v3;
public final class V3LegacyPlanTest {
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 static void step(String tool,String a,String b,boolean business,boolean chat,String action,String value){
  V3TaskPlan p=V3LegacyPlan.map(tool,a,b,true,business,chat);
  check(p!=null&&p.steps().size()==1,"missing "+tool);
  check(p.steps().get(0).equals(new V3TaskPlan.Step(action,value)),"wrong action "+tool);
 }
 static void absent(String tool,String a,String b,boolean business,boolean chat){
  check(V3LegacyPlan.map(tool,a,b,true,business,chat)==null,"unexpected route "+tool);
 }
 public static void main(String[] args){
  step("open_app","Telegram",null,false,false,"open_app","Telegram");
  step("open_contact","سامر الاختبار","whatsapp_unspecified",true,false,"open_chat","سامر الاختبار");
  step("open_contact","سامر الاختبار","whatsapp_business",true,true,"open_chat","سامر الاختبار");
  step("live_navigate","tab","updates",true,false,"tab","updates");
  step("live_navigate","back","",true,true,"back","");
  step("live_write_draft","مرحبا كيفك",null,true,true,"write","مرحبا كيفك");
  absent("open_contact","سامر","whatsapp_personal",true,false);
  absent("open_contact","سامر","whatsapp_unspecified",false,false);
  absent("live_navigate","back","",true,false);
  absent("live_navigate","back","empty",true,true);
  absent("live_navigate","tab","unknown",true,true);
  absent("live_write_draft","hello",null,true,false);
  absent("live_navigate","click","Send",true,true);
  absent("stop_session","",null,true,true);
  absent("request_phone_task","open chat",null,true,true);
  check(V3LegacyPlan.map("open_app","Telegram",null,false,true,true)==null,"disabled scope");
  String personal=V3LegacyPlan.PERSONAL,business=V3LegacyPlan.BUSINESS;
  check(V3LegacyPlan.mapForPackage("open_contact","سامر","whatsapp_personal",true,personal,false)!=null,"personal exact navigation");
  check(V3LegacyPlan.mapForPackage("open_contact","سامر","whatsapp_unspecified",true,personal,true)!=null,"use current account");
  check(V3LegacyPlan.mapForPackage("open_contact","سامر","whatsapp_business",true,personal,false)==null,"do not cross to business");
  check(V3LegacyPlan.mapForPackage("open_contact","سامر","whatsapp_personal",true,business,false)==null,"do not cross to personal");
  check(V3LegacyPlan.mapForPackage("live_navigate","tab","calls",true,personal,true)!=null,"personal calls");
  check(V3LegacyPlan.mapForPackage("live_navigate","back","",true,personal,true)!=null,"personal back");
  check(V3LegacyPlan.mapForPackage("live_navigate","tab","tools",true,personal,false)==null,"business-only tools");
  check(V3LegacyPlan.mapForPackage("live_write_draft","hello",null,true,personal,true)==null,"personal draft not enabled in V3");
  check(!V3LegacyPlan.stepAllowed(personal,new V3TaskPlan.Step("send_current",""),true),"personal send blocked");
  check(!V3LegacyPlan.stepAllowed(business,new V3TaskPlan.Step("send_current",""),false),"compound authorization required");
  check(V3LegacyPlan.stepAllowed(business,new V3TaskPlan.Step("send_current",""),true),"business authorized send unchanged");
  check(!V3LegacyPlan.stepAllowed("org.telegram.messenger",new V3TaskPlan.Step("open_chat","Test"),false),"unverified third-party chat adapter");
  System.out.println("V3LegacyPlanTest passed");
 }
}
