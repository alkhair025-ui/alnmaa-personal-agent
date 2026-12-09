package com.alnmaa.agent;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Spoken title compatibility is for navigation to a unique visible row only.
 * Exact row and header identity are checked separately. No edit-distance
 * ranking, partial number matches, or inferred recipient from the model. */
final class V3SpokenChat {
 private static final Pattern OPEN=Pattern.compile("(?iu)^\\s*(?:(?:طيب|ممكن|لو سمحت|يلا|يعني|تمام)[،,]?\\s+)*(?:[اأإآ]فتح(?:لي| لي)?|(?:[اأإآ]دخ(?:ل|ال)|دخل)(?:لي| لي)?|فوت(?:لي| لي)?|روح(?:لي| لي)?|open|go to)\\s+(?:(?:على|علي|ع|ل|إلى|الى)\\s+)?(?:(?:المحادثة|المحادثه|محادثة|محادثه|الدردشة|دردشة|الشات|شات|chat(?: with)?)\\s+)?(.+?)\\s*[.!؟?،,]*$");
 private static final Pattern SELF=Pattern.compile("(?iu)\\s*\\((?:أنت|انت|you)\\)$");
 static String visibleQuestion(String raw){
  String input=NamaAddress.command(raw).trim();
  Matcher match=Pattern.compile("(?iu)^(?:محادثة|المحادثة|محادثه|الدردشة|دردشة|الشات)\\s+(.+?)\\s+(?:شايفها|شايفها قدامك|عم تشوفها|ظاهرة قدامك|ظاهره قدامك|موجودة|موجوده)[؟?.!]*$").matcher(input);
  if(!match.matches())return "";
  String name=match.group(1).trim();
  return requested("افتح محادثة "+name).equals(name)?name:"";
 }
 static boolean referenceOpen(String raw){
  String n=fold(NamaAddress.command(raw)).replaceAll("[.!؟?،,]+"," ").replaceAll("\\s+"," ").trim();
  return n.matches("^(?:(?:طيب|تمام|يلا|لو سمحت) )*(?:اضغط(?:لي| لي)? عليها|اضغط ع هي|افتحها|افتح المحادثه هاي|فوت عليها|ادخل عليها|ادخل عالمحادثه هاي|open it|tap it|click it)$");
 }
 static String requested(String raw){
  String input=NamaAddress.command(raw).trim();
  Matcher m=OPEN.matcher(input);
  if(!m.matches())return "";
  String name=m.group(1).trim();
  if(input.endsWith("?")||input.endsWith("؟"))return "";
  if(name.isEmpty()||name.length()>120||!name.codePoints().anyMatch(Character::isLetter))return "";
  // Do not reinterpret compound instructions or requests about opening a chat
  // as a single spoken name. Other supported compound plans keep strict evidence.
  String n=fold(name);
  if(n.matches(".*(?:^| )(?:وبعدين|بعدين|وبعدها|ثم|واكتب|اكتب|ابعث|ابعت|وارسل|ارسال|لا|بدون|كيف|شو|هل|المحادثه السابقه|نفس المحادثه|اخر محادثه|نفس الشات|previous chat|last chat|same chat)(?: |$).*"))return "";
  if(name.contains("?")||name.contains("؟")||name.contains("،")||name.contains(",")||name.contains("\"")||name.contains("«"))return "";
  return name;
 }
 private static String fold(String raw){
  return Normalizer.normalize(V3ChatIdentity.key(raw),Normalizer.Form.NFD)
   .replaceAll("\\p{M}+","").replace('ة','ه').replace('ى','ي').replace("ـ","").toLowerCase(Locale.ROOT);
 }
 private static String base(String raw){return SELF.matcher(V3ChatIdentity.key(raw)).replaceFirst("").toLowerCase(Locale.ROOT).trim();}
 private static boolean latin(String s){return s.matches("[a-z]+");}
 private static boolean arabic(String s){return s.matches("[\\u0621-\\u063a\\u0641-\\u064a]+");}
 private static String sound(String word){
  String x=word.toLowerCase(Locale.ROOT);
  if(latin(x)){
   x=x.replaceAll("ph","f").replace("sh","$").replace("ch","#").replace("th","%")
    .replaceAll("c(?=[eiy])","s").replace('c','k').replace('q','k')
    .replaceAll("[aeiouy]","").replace('v','f').replace('p','b');
  }else if(arabic(x)){
   StringBuilder b=new StringBuilder();
   for(int i=0;i<x.length();i++){
    char ch=x.charAt(i);
    b.append(switch(ch){
     case 'ا','و','ي','ء'->"";case 'ب'->"b";case 'ت'->"t";case 'ث'->"%";case 'ج'->"j";
     case 'ح','ه'->"h";case 'خ'->"x";case 'د','ض'->"d";case 'ذ','ظ'->"z";
     case 'ر'->"r";case 'ز'->"z";case 'س','ص'->"s";case 'ش'->"$";case 'ط'->"t";
     case 'ع'->"3";case 'غ'->"g";case 'ف'->"f";case 'ق','ك'->"k";
     case 'ل'->"l";case 'م'->"m";case 'ن'->"n";default->String.valueOf(ch);
    });
   }
   x=b.toString();
  }else return "";
  return x.replaceAll("(.)\\1+","$1");
 }
 private static boolean oneVowelVariant(String a,String b){
  if(a.length()<6||b.length()<6||Math.abs(a.length()-b.length())!=1)return false;
  String longer=a.length()>b.length()?a:b,shorter=a.length()>b.length()?b:a;
  if(sound(longer).length()<4||!sound(longer).equals(sound(shorter)))return false;
  for(int i=1;i<longer.length()-1;i++)if("اوي".indexOf(longer.charAt(i))>=0&&(longer.substring(0,i)+longer.substring(i+1)).equals(shorter))return true;
  return false;
 }
 static boolean compatible(String spoken,String title){
  if(V3ChatIdentity.exact(spoken,title))return true;
  String a=base(spoken),b=base(title);
  if(a.isEmpty()||b.isEmpty())return false;
  // Keep punctuation and every numeric group in the same position.
  if(a.equals(b))return true;
  String[] aa=a.split(" "),bb=b.split(" ");
  if(aa.length!=bb.length)return false;
  for(int i=0;i<aa.length;i++){
   String x=aa[i],y=bb[i];
   if(x.equals(y))continue;
   if((x.equals("رقم")&&y.equals("رقمي"))||(x.equals("رقمي")&&y.equals("رقم")))continue;
   if(arabic(x)&&arabic(y)&&oneVowelVariant(x,y))continue;
   if((latin(x)&&arabic(y))||(arabic(x)&&latin(y))){
    String sx=sound(x),sy=sound(y);
    if(sx.length()>=4&&sx.equals(sy))continue;
   }
   return false;
  }
  return true;
 }
}
