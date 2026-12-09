package com.alnmaa.agent;
public final class V3SpokenChatTest {
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 public static void main(String[] args){
  check(V3SpokenChat.requested("افتح لي محادثة ميديكال.").equals("ميديكال"),"report phrase");
  check(V3SpokenChat.requested("ادخل على محادثة رقم سوري 1980.").equals("رقم سوري 1980"),"full digits");
  check(V3SpokenChat.requested("افتح لي رقم سيريتيل.").equals("رقم سيريتيل"),"spoken contact");
  check(V3SpokenChat.requested("يا نما، افتح محادثة Medical").equals("Medical"),"optional address");
  check(V3SpokenChat.compatible("ميديكال","Medical"),"cross script");
  check(V3SpokenChat.compatible("رقم سيريتيل","رقمي سيريتيل"),"possessive number");
  check(V3SpokenChat.compatible("رقم سيريتيل","رقمي سيريتل"),"one vowel");
  check(V3SpokenChat.compatible("رقم سوري 1980","رقم سوري 1980 (أنت)"),"display suffix");
  check(!V3SpokenChat.compatible("رقم سوري 1980","رقم سوري 1981 (أنت)"),"different digits");
  check(!V3SpokenChat.compatible("رقم سوري 1980","رقم سوري"),"do not omit digits");
  check(!V3SpokenChat.compatible("980","رقم سوري 1980"),"fragment");
  check(!V3SpokenChat.compatible("ميديكال","Medical 2"),"additional digits");
  check(!V3SpokenChat.compatible("سامر","سمر"),"short similar names");
  check(!V3SpokenChat.compatible("أحمد","احمد"),"hamza not dropped for identity");
  check(!V3SpokenChat.compatible("هبة","هبه"),"letter identity unchanged");
  check(!V3SpokenChat.compatible("أحمد","سامر"),"different names");
  check(V3SpokenChat.requested("كيف افتح محادثة ميديكال؟").isEmpty(),"question");
  check(V3SpokenChat.requested("لا تفتح محادثة ميديكال").isEmpty(),"negation");
  check(V3SpokenChat.requested("ميديكال").isEmpty(),"bare name not command");
  check(V3SpokenChat.requested("افتح محادثة ميديكال وبعدين اكتب مرحبا").isEmpty(),"compound");
  check(V3SpokenChat.requested("ادخال على رقم سوري 1980.").equals("رقم سوري 1980"),"reported transcription");
  check(V3SpokenChat.visibleQuestion("محادثة رقمي سيريتل شايفها؟").equals("رقمي سيريتل"),"reported visibility question");
  check(V3SpokenChat.referenceOpen("اضغط عليها."),"follow-up reference");
  check(!V3SpokenChat.referenceOpen("لا تضغط عليها"),"negation");
  check(V3SpokenChat.requested("افتح محادثة سامر؟").isEmpty(),"question not a command");
  V3ChatReference ref=new V3ChatReference();
  ref.remember("com.whatsapp.w4b","رقمي سيريتل",100);
  check(ref.resolve("اضغط عليها","com.whatsapp.w4b",200).equals("رقمي سيريتل"),"grounded follow-up");
  check(ref.resolve("اضغط عليها","com.whatsapp",200).isEmpty(),"account separation");
  check(ref.resolve("اضغط عليها","com.whatsapp.w4b",30101).isEmpty(),"expires");
  ref.clear();check(ref.resolve("اضغط عليها","com.whatsapp.w4b",200).isEmpty(),"no stale target");
  check(V3SpokenChat.requested("دخل على رقمي سيريتيل.").equals("رقمي سيريتيل"),"colloquial open verb from device report");
  check(V3SpokenChat.requested("طيب، ادخل على رقم سريتيل 1980.").equals("رقم سريتيل 1980"),"polite prefix punctuation");
  check(V3SpokenChat.requested("طيب، ادخل على محادثة Medical.").equals("Medical"),"prefix generalizes to other names");
  check(V3SpokenChat.requested("طيب، لا تدخل على رقم سريتيل 1980.").isEmpty(),"negation remains rejected");
  check(V3SpokenChat.requested("طيب، دخل على رقم سريتيل 1980؟").isEmpty(),"question remains rejected");
  check(V3SpokenChat.requested("طيب، ادخل على رقم سريتيل 1980 وبعدين اكتب مرحبا.").isEmpty(),"no compound downgrade");
  check(!V3SpokenChat.compatible("رقم سيريتيل 1980","رقم سوري 1980"),"model substitution not authorization");
  System.out.println("V3SpokenChatTest passed");
 }
}
