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
  System.out.println("V3LegacyPlanTest passed");
 }
}
