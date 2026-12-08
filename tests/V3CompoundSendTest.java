package com.alnmaa.agent;
import java.util.List;
import com.alnmaa.agent.v3.V3TaskPlan;
public final class V3CompoundSendTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static V3TaskPlan.Step s(String a,String v){return new V3TaskPlan.Step(a,v);}
 static V3TaskPlan plan(V3TaskPlan.Step... steps){return new V3TaskPlan(List.of(steps));}
 public static void main(String[] args){
  var write=s("write","مرحبا شلونك");var send=s("send_current","");var calls=s("tab","calls");
  var simple=plan(write,send);var ordered=plan(write,send,calls);
  check(V3CompoundSend.allowed("يعني اكتب \"مرحبا شلونك\" وابعثها. انتقل للمكالمات طيب.",ordered),"actual reported utterance");
  check(V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها",simple),"unquoted dictated text");
  check(V3CompoundSend.allowed("يا نما، اكتب مرحبا شلونك وابعثها وبعدين روح للمكالمات",ordered),"optional name in ordered task");
  check(!V3CompoundSend.allowed("يا نما، لا تكتب مرحبا شلونك وابعثها",simple),"address preserves negation");
  check(V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها وبعدين روح للمكالمات",ordered),"contracted Arabic preposition");
  check(V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها وروح عالمكالمات",ordered),"Syrian preposition");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها وروح عالتحديثات",ordered),"contracted wrong tab rejected");
  check(V3CompoundSend.allowed("طيب اكتب مرحبا شلونك وبعدين ابعتها",simple),"natural phrasing");
  check(V3CompoundSend.allowed("افتح المحادثة رقمي سيريتل وبعدين اكتب \"مرحبا شلونك\" وابعثها",plan(s("open_chat","رقمي سيريتل"),write,send)),"explicit named chat");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها",plan(s("open_chat","رقمي سيريتل"),write,send)),"invented chat");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها. انتقل للمكالمات طيب.",simple),"omitted navigation");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها",ordered),"invented navigation");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها. انتقل للتحديثات",ordered),"wrong navigation");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك ولا تبعتها",simple),"negated send");
  check(!V3CompoundSend.allowed("لا تكتب مرحبا شلونك وابعثها",simple),"negated write");
  check(!V3CompoundSend.allowed("إذا قلتلك اكتب مرحبا شلونك وابعثها",simple),"hypothetical");
  check(!V3CompoundSend.allowed("اكتب \"مرحبا شلونك وابعثها\"",simple),"send phrase in dictation");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها. لا تبعتها",simple),"later cancellation");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها",plan(write,send,send)),"no duplicate send");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها",plan(send,write)),"wrong order");
  check(!V3CompoundSend.allowed("اكتب مرحبا شلونك وابعثها",plan(s("append","مرحبا شلونك"),send)),"existing draft not automatically sent");
  check(!V3CompoundSend.allowed("اضغط على زر الإرسال",plan(send)),"standalone uses existing dedicated tool");
  System.out.println("V3CompoundSendTest passed");
 }
}
