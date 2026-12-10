package com.alnmaa.agent;
public final class LiveFastCommandTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void parse(String raw,LiveFastCommand.Kind kind,String value){
  LiveFastCommand c=LiveFastCommand.parse(raw);check(c!=null&&c.kind==kind&&value.equals(c.value));
 }
 public static void main(String[] args){
  parse("افتحلي واتساب الأعمال",LiveFastCommand.Kind.APP,"واتساب الأعمال");
  parse("فوت على محادثة أحمد",LiveFastCommand.Kind.CHAT,"أحمد");
  parse("فوت عالدردشة تبع فريق العمل",LiveFastCommand.Kind.CHAT,"فريق العمل");
  parse("روح عالمحادثة مع أحمد",LiveFastCommand.Kind.CHAT,"أحمد");
  parse("ادخل على دردشة محمد",LiveFastCommand.Kind.CHAT,"محمد");
  parse("اكتبلي مرحبا، شلونك؟",LiveFastCommand.Kind.WRITE,"مرحبا، شلونك؟");
  parse("كمل عليها بكرا",LiveFastCommand.Kind.APPEND,"بكرا");
  parse("كمّل عليها: بكرا بعد الظهر",LiveFastCommand.Kind.APPEND,"بكرا بعد الظهر");
  parse("كمل: عليها ملاحظات",LiveFastCommand.Kind.APPEND,"عليها ملاحظات");
  check(LiveFastCommand.parse("كمل عليها")==null);
  parse("ضيف عليها يعطيك العافية",LiveFastCommand.Kind.APPEND,"يعطيك العافية");
  parse("اضغط على زر المرفقات",LiveFastCommand.Kind.ATTACH_OPEN,"");
  parse("اختار المعرض",LiveFastCommand.Kind.ATTACH_KIND,"image");
  parse("اختر المستندات",LiveFastCommand.Kind.ATTACH_KIND,"file");
  parse("حدد ملف report.pdf",LiveFastCommand.Kind.ATTACH_SELECT,"report.pdf");
  parse("ابعت الصورة",LiveFastCommand.Kind.ATTACH_SEND,"");
  parse("ابعت ملف report.pdf",LiveFastCommand.Kind.ATTACH_SEND,"report.pdf");
  check(LiveFastCommand.parse("لا تفتح واتساب")==null);
  check(LiveFastCommand.parse("افتح واتساب وبعدين افتح المحادثة")==null);
  check(LiveFastCommand.parse("كيف أفتح المرفقات")==null);
  check(LiveFastCommand.parse("شو أخبارك")==null);
  check(LiveFastCommand.completionClaim("تمام، تم التنفيذ بنجاح"));
  check(!LiveFastCommand.completionClaim("هذه معلومة عامة"));
  check(LiveFastCommand.informative("شو الوقت"));
  check(!LiveFastCommand.informative("هل أرسلت"));
  check(LiveAttachmentPolicy.matchesName("Report.pdf","report.pdf"));
  check(LiveAttachmentPolicy.matchesName("report","report.pdf"));
  check(!LiveAttachmentPolicy.matchesName("rep","report.pdf"));
  check(!LiveAttachmentPolicy.matchesName("report.pdf","report2.pdf"));
  check(!LiveAttachmentPolicy.validName("../report.pdf"));
  check(!LiveAttachmentPolicy.pickerPackage("com.example.other"));
  check(LiveAttachmentPolicy.headerMatches("أحمد","أحمد"));
  check(!LiveAttachmentPolicy.headerMatches("أحمد","محمد"));
  check(LiveAttachmentPolicy.live("session","session",100,200));
  check(!LiveAttachmentPolicy.live("session","session",200,200));
  parse("روح للتحديثات",LiveFastCommand.Kind.TAB,"updates");
  parse("روح عالمكالمات",LiveFastCommand.Kind.TAB,"calls");
  parse("فوت عالدردشات",LiveFastCommand.Kind.TAB,"chats");
  parse("افتح الأدوات",LiveFastCommand.Kind.TAB,"tools");
  parse("اطلع من المحادثة",LiveFastCommand.Kind.BACK,"");
  parse("اطلع من التطبيق",LiveFastCommand.Kind.HOME,"");
  parse("فوت ع محادثة رقم سوري ١٩٨٠",LiveFastCommand.Kind.CHAT,"رقم سوري ١٩٨٠");
  parse("افتح محادثة مع أحمد",LiveFastCommand.Kind.CHAT,"أحمد");
  parse("اكبس على زر بحث",LiveFastCommand.Kind.CLICK,"بحث");
  parse("احذف رسالة: مرحبا شلونك؟",LiveFastCommand.Kind.DELETE_MESSAGE,"مرحبا شلونك؟");
  check(LiveCommandIntent.currentSend("اضغط نص على زر الإرسال"));
  check(LiveCommandIntent.currentSend("اكبس على زر الارسال"));
  check(!LiveCommandIntent.currentSend("لا تضغط زر الإرسال"));
  check(LiveDirectNavigation.deleteText("احذف الرسالة الأخيرة")==null);
  check(LiveDirectNavigation.tab("روح للمكالمات وبعدين التحديثات").isEmpty());
  check(LiveDirectNavigation.tab("اكتبلي التحديثات").isEmpty());
  System.out.println("Fast command, direct navigation and attachment policy tests passed");
 }
}
