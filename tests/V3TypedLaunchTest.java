package com.alnmaa.agent;
public final class V3TypedLaunchTest {
 private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  check(AppNameMatcher.typedOpen("فتاح واتساب للأعمال").equals("واتساب للاعمال"),"reported typed command");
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
  check(AppNameMatcher.requestedLaunch("طيب، افتح الفيسبوك.",false).equals("الفيسبوك"),"spoken polite punctuation");
  check(AppNameMatcher.requestedLaunch("ادخل على الملف الشخصي.",false).isEmpty(),"page request is not app launch");
  check(AppNameMatcher.requestedLaunch("تحميل واتساب للأعمال",false).isEmpty(),"download is not launch");
  check(AppNameMatcher.requestedLaunch("اطلع من التطبيق",false).isEmpty(),"exit is not launch");
  check(AppNameMatcher.requestedLaunch("اكتب افتح فيسبوك",false).isEmpty(),"dictation cannot launch");
  check(AppNameMatcher.requestedLaunch("افتح فيسبوك. افتح تلغرام.",false).equals("فيسبوك. افتح تلغرام"),"combined speech is not an exact installed app query");
  check(!AppNameMatcher.literalLaunchMatch("فيسبوك. افتح تلغرام","","Telegram","org.telegram.messenger"),"combined speech does not resolve to Telegram");
  check(AppNameMatcher.requestedLaunch("افتح واتساب وبعدين اكتب مرحبا",true).equals("واتساب"),"explicit first launch");
  check(AppNameMatcher.requestedLaunch("اكتب مرحبا وبعدين افتح واتساب",true).isEmpty(),"V3 cannot reorder launch");
  check(AppNameMatcher.orderedLaunch("اضبط الصوت ثم افتح Telegram").equals("Telegram"),"explicit last launch");
  check(AppNameMatcher.orderedLaunch("افتح فيسبوك ثم افتح Telegram").isEmpty(),"two app launches are ambiguous in ordered plan");
  check(AppNameMatcher.orderedLaunch("اضبط الصوت ثم لا تفتح Telegram").isEmpty(),"negated launch");
  check(AppNameMatcher.typedOpen("أهلاً. افتح تلغرام.").equals("تلغرام"),"leading greeting only");
  check(AppNameMatcher.typedOpen("يا نما؟ افتح تلغرام").isEmpty(),"question not launch");
  check(AppNameMatcher.typedOpen("أهلاً. لا تفتح تلغرام").isEmpty(),"negative remains negative");
  System.out.println("V3TypedLaunchTest passed");
 }
}
