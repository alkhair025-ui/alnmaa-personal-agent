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
  System.out.println("V3SpokenChatTest passed");
 }
}
