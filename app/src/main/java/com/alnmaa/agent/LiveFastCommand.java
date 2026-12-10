package com.alnmaa.agent;
import java.util.*;
import java.util.regex.*;

/** High confidence literal commands. Never fuzzy-match a file or recipient.
 * Unknown or compound phrasing stays with the existing conversation planner. */
final class LiveFastCommand {
 enum Kind { APP, CHAT, TAB, BACK, HOME, CLICK, DELETE_MESSAGE, WRITE, APPEND, ATTACH_OPEN, ATTACH_KIND, ATTACH_SELECT, ATTACH_SEND, ATTACH_CANCEL }
 final Kind kind;final String value;
 private LiveFastCommand(Kind k,String v){kind=k;value=v;}
 private static final String P="(?:(?:لو سمحت|ممكن|طيب|يلا)\\s+)*";
 private static final String OPEN="(?:افتح(?:لي| لي)?|[إا]دخل(?:لي| لي)?|فوت(?:لي| لي)?|روح(?:لي| لي)?(?: على| لعند)?)";
 private static final Pattern APP=Pattern.compile("^"+P+OPEN+"\\s+(?:(?:تطبيق|برنامج)\\s+)?(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL);
 private static final Pattern CHAT=Pattern.compile("^"+P+OPEN+"\\s+(?:على\\s+)?(?:محادثة|محادثه|دردشة|دردشه|شات|chat)\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL);
 private static final Pattern WRITE=Pattern.compile("^"+P+"(?:[اأ]كتب(?:لي|له|لها| لي| له| لها)?|حط(?:لي| له)?|جهز(?:لي| لي)?\\s+(?:مسودة|مسوده)(?:\\s+رسالة)?|write|type)\\s*[:：]?\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL);
 private static final Pattern APPEND=Pattern.compile("^"+P+"(?:ضيف(?:لي| لي| عليها)?|[اأ]ضف(?:لي| لي| عليها)?|زيد(?:لي| لي| عليها)?|كمّ?ل(?:لي| لي)?(?:\\s+عليها(?=\\s|[:：]|$))?+|append)\\s*[:：]?\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL);
 private static final Pattern PICK=Pattern.compile("^"+P+"(?:حدد|حدّد|اختار|اختر|انتقي|select|choose)\\s+(?:(?:الملف|ملف|الصورة|صورة|الصوره|الفيديو|فيديو|file|image|video)\\s+)?(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL);
 private static final Pattern SEND_FILE=Pattern.compile("^"+P+"(?:[اأإآ]?بعت|[اأإآ]?بعث|[اأإآ]رسل|send)\\s+(?:ملف|الملف|صورة|الصورة|الصوره|فيديو|الفيديو|مرفق|file|image|video|attachment)(?:\\s+(.+))?$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL);
 private static final Set<String> ATTACH=words("افتح المرفقات","افتح مرفقات","افتح ايقونه المرفقات","افتح ايكونه المرفقات","افتح زر المرفقات","اضغط علي المرفقات","اضغط علي زر المرفقات","اضغط ايقونه المرفقات","اضغط علي ايقونه المرفقات","اكبس علي المرفقات","اكبس المرفقات","افتح المشبك","افتح زر المشبك","افتح علامه المشبك","open attachments","attach");
 private static final Set<String> IMAGES=words("صور","الصوره","الصور","معرض الصور","المعرض","الاستوديو","استديو","جاليري","غاليري","gallery","photos","image","images");
 private static final Set<String> FILES=words("ملف","الملف","ملفات","الملفات","مستند","المستند","مستندات","المستندات","وثيقه","document","documents","file","files");
 private static Set<String> words(String... s){return new HashSet<>(Arrays.asList(s));}
 static String commandNorm(String raw){
  return LiveCommandIntent.norm(raw).replaceFirst("^(?:لو سمحت |ممكن |طيب |يلا )+","").trim();
 }
 private static boolean single(String value){
  return value!=null&&!value.trim().isEmpty()&&value.length()<=160&&
   !LiveCommandIntent.norm(value).matches(".*(?:^| )(?:وبعدين|بعدين|ومن ثم|ثم|وبعدها|بعدها|and then)(?: |$).*");
 }
 private static LiveFastCommand command(Kind kind,String value){return new LiveFastCommand(kind,value);}
 static LiveFastCommand parse(String raw){
  if(raw==null||raw.trim().isEmpty()||raw.length()>1200)return null;
  raw=raw.trim();String n=commandNorm(raw);
  if(ATTACH.contains(n))return command(Kind.ATTACH_OPEN,"");
  if(LiveDirectNavigation.home(raw))return command(Kind.HOME,"");
  if(LiveDirectNavigation.back(raw))return command(Kind.BACK,"");
  String tab=LiveDirectNavigation.tab(raw);if(!tab.isEmpty())return command(Kind.TAB,tab);
  String deletion=LiveDirectNavigation.deleteText(raw);if(deletion!=null)return command(Kind.DELETE_MESSAGE,deletion);
  if(words("الغي المرفق","الغ المرفق","الغي اختيار المرفق","الغاء المرفق","cancel attachment").contains(n))return command(Kind.ATTACH_CANCEL,"");
  if(words("ارجع","رجوع","اطلع من المحادثه","ارجع للمحادثات","ارجع لقائمه المحادثات","go back","back").contains(n))return command(Kind.BACK,"");
  Matcher sf=SEND_FILE.matcher(raw);
  if(sf.matches()){
   String val=sf.group(1)==null?"":sf.group(1).trim();
   if(val.isEmpty()||single(val))return command(Kind.ATTACH_SEND,val);
   return null;
  }
  String choice=n.replaceFirst("^(?:افتح|اختار|اختر|حدد|اضغط علي|اكبس علي|روح علي|فوت علي) ","");
  if(IMAGES.contains(choice))return command(Kind.ATTACH_KIND,"image");
  if(FILES.contains(choice))return command(Kind.ATTACH_KIND,"file");
  Matcher m=PICK.matcher(raw);
  if(m.matches()&&single(m.group(1)))return command(Kind.ATTACH_SELECT,m.group(1).trim());
  m=CHAT.matcher(raw);
  if(m.matches()&&single(m.group(1)))return command(Kind.CHAT,m.group(1).trim().replaceFirst("^(?:مع|تبع)\\s+",""));
  Matcher dialect=Pattern.compile("^"+P+"(?:روح|فوت|ادخل|إدخل)\\s+(?:ع|ل)(?:لى)?\\s*(?:ال)?(?:محادثة|محادثه|دردشة|دردشه|شات)\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(raw);
  if(dialect.matches()&&single(dialect.group(1)))return command(Kind.CHAT,dialect.group(1).trim().replaceFirst("^(?:مع|تبع)\\s+",""));
  String button=LiveDirectNavigation.clickLabel(raw);
  if(button!=null&&!LiveDirectNavigation.sendButton(raw))return command(Kind.CLICK,button);
  m=APPEND.matcher(raw);
  if(m.matches())return command(Kind.APPEND,m.group(1).trim());
  m=WRITE.matcher(raw);
  if(m.matches()){
   String text=m.group(1).trim();
   // Do not write an instruction about sending or a recipient as literal text.
   String w=LiveCommandIntent.norm(text);
   if(w.matches(".*(?:^| )(?:وبعدين|وبعدها|ثم) (?:ابعت|ارسل|ابعث|اضغط).*")||
      w.startsWith("رساله ل")||w.startsWith("رساله الى "))return null;
   text=text.replaceFirst("^(?:الرسالة التالية|الرساله التاليه|الرسالة|الرساله|رسالة|رساله|نصها)\\s*[:：]\\s*","");
   return command(Kind.WRITE,text);
  }
  m=APP.matcher(raw);
  if(m.matches()&&single(m.group(1)))return command(Kind.APP,m.group(1).trim());
  if(n.startsWith("open ")&&single(raw.substring(5)))return command(Kind.APP,raw.substring(5).trim());
  return null;
 }
 static boolean attachment(Kind kind){return kind==Kind.ATTACH_OPEN||kind==Kind.ATTACH_KIND||kind==Kind.ATTACH_SELECT||kind==Kind.ATTACH_SEND||kind==Kind.ATTACH_CANCEL;}
 static boolean informative(String raw){
  String n=commandNorm(NamaAddress.command(raw));
  return n.matches("^(?:شو|ايش|ليش|كيف|وين|متى|كم|قديش|شقد|هل|ما هو|ما هي|ماذا|اشرح|فسر|احكيلي عن|خبرني عن|what|why|how|where|when|who|explain|tell me about)(?: .*|$)")
   &&!n.matches(".*(?:تم التنفيذ|تم الارسال|ارسلت|بعت الرساله|فتحت|نفذت)(?: .*|$)");
 }
 static boolean completionClaim(String raw){
  String n=LiveCommandIntent.norm(raw);
  return n.matches("^(?:تمام |حاضر |اكيد |نعم |لقد |اي |ايه )*(?:تم(?:ت)? (?:العمليه|التنفيذ|تنفيذ|فتح|ارسال|كتابه|الكتابه|اختيار|الاختيار|الارسال|الضغط|تجهيز|الخروج|الرجوع|الانتقال|اغلاق)|(?:نفذت|فتحت|ارسلت|بعتلك|بعتت|ضغطت|جهزت|كتبت|ارسلته|انرسلت|انرسل|تم بنجاح|done|successfully|i sent|i opened|i clicked|i closed the app|i left the app|i went back)|(?:طلعت|خرجت|رجعت|انتقلت|عدت) (?:من |الي |الى |علي |على )?(?:التطبيق|البرنامج|المحادثه|الدردشه|الشاشه|الصفحه|التبويب|الشات)(?: .*|$))(?: .*|$)");
 }
}
