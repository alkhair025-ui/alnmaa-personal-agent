package com.alnmaa.agent;
public final class V3TypedLaunchTest {
 private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  check(AppNameMatcher.typedOpen("فتاح واتساب للأعمال").equals("واتساب للاعمال"),"reported typed command");
  check(AppNameMatcher.typedOpen("فتاح واتساب للاعمال").equals("واتساب للاعمال"),"same typed command without hamza");
  check(AppNameMatcher.typedOpen("افتح واتساب أعمال.").equals("واتساب اعمال"),"reported voice command");
  check(AppNameMatcher.typedOpen("افتح تليجرام.").equals("تليجرام"),"reported Telegram voice command");
  check(AppNameMatcher.typedOpen("يا نما، افتح لي واتساب بزنس").equals("واتساب بزنس"),"optional address");
  check(AppNameMatcher.typedOpen("طيب افتح Telegram").equals("Telegram"),"mixed script");
  check(AppNameMatcher.typedOpen("كيف افتح واتساب؟").isEmpty(),"question");
  check(AppNameMatcher.typedOpen("لا تفتح واتساب").isEmpty(),"negative");
  check(AppNameMatcher.typedOpen("افتح واتساب وبعدين اكتب رسالة").isEmpty(),"compound");
  check(AppNameMatcher.typedOpen("لا انت افتحه").isEmpty(),"no named app");
  check(AppNameMatcher.literalLaunchMatch("واتساب للأعمال","com.whatsapp.w4b","WhatsApp Business","com.whatsapp.w4b"),"known variant");
  check(!AppNameMatcher.literalLaunchMatch("واتساب للأعمال","com.whatsapp.w4b","WhatsApp","com.whatsapp"),"never switch account");
  check(AppNameMatcher.literalLaunchMatch("Telegram","","Telegram","org.telegram.messenger"),"literal installed label");
  check(!AppNameMatcher.literalLaunchMatch("واتساب لأمل","","WhatsApp","com.whatsapp"),"recipient-qualified request not app label");
  check(!AppNameMatcher.literalLaunchMatch("Telegam","","Telegram","org.telegram.messenger"),"no fuzzy launch");
  System.out.println("V3TypedLaunchTest passed");
 }
}
