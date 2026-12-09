package com.alnmaa.agent;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Offline Arabic/Latin matching, independent of Android. */
final class AppNameMatcher {
 static final int NONE=1000;
 static String norm(String raw){
  return raw==null?"":Normalizer.normalize(raw,Normalizer.Form.NFKD).toLowerCase(Locale.ROOT)
   .replaceAll("[\\p{M}\\u0640]","").replace('ة','ه').replace('ى','ي').replace('ؤ','و').replace('ئ','ي')
   .replaceAll("[^\\p{L}\\p{N}]","");
 }
 static String sound(String raw){
  String s=norm(raw);StringBuilder b=new StringBuilder();
  for(int i=0;i<s.length();i++){
   char c=s.charAt(i),n=i+1<s.length()?s.charAt(i+1):0;String x="";
   if((c=='s'&&n=='h')||(c=='c'&&n=='h')||(c=='ت'&&n=='ش')){x="X";i++;}
   else if(c=='p'&&n=='h'){x="f";i++;}
   else if(c=='g'&&n=='h'){x="g";i++;}
   else if((c=='c'&&n=='k')||(c=='q'&&n=='u')||(c=='k'&&n=='h')){x="k";i++;}
   else if(c=='t'&&n=='h'){x="t";i++;}
   else switch(c){
    case 'a':case 'e':case 'i':case 'o':case 'u':case 'y':case 'w':case 'ا':case 'و':case 'ي':case 'ع':case 'ء':break;
    case 'ب':case 'پ':case 'p':case 'b':x="b";break;
    case 'ف':case 'ڤ':case 'f':case 'v':x="f";break;
    case 'ج':case 'غ':case 'گ':case 'g':case 'j':x="g";break;
    case 'ش':case 'چ':x="X";break;
    case 'ت':case 'ط':case 'ث':case 't':x="t";break;
    case 'د':case 'ض':case 'd':x="d";break;
    case 'س':case 'ص':case 's':x="s";break;
    case 'ز':case 'ذ':case 'ظ':case 'z':x="z";break;
    case 'ق':case 'ك':case 'خ':case 'ک':case 'k':case 'q':x="k";break;
    case 'c':x=n!=0&&"eiy".indexOf(n)>=0?"s":"k";break;
    case 'x':x="ks";break;
    case 'ح':case 'ه':case 'h':x="h";break;
    case 'ر':case 'r':x="r";break;
    case 'ل':case 'l':x="l";break;
    case 'م':case 'm':x="m";break;
    case 'ن':case 'n':x="n";break;
    default:if(c>='0'&&c<='9')x=String.valueOf(c);
   }
   for(int j=0;j<x.length();j++)if(b.length()==0||b.charAt(b.length()-1)!=x.charAt(j))b.append(x.charAt(j));
  }
  return b.toString();
 }
 static int distance(String a,String b){
  int[] row=new int[b.length()+1];for(int j=0;j<=b.length();j++)row[j]=j;
  for(int i=1;i<=a.length();i++){
   int prev=row[0];row[0]=i;
   for(int j=1;j<=b.length();j++){int was=row[j];row[j]=Math.min(Math.min(row[j]+1,row[j-1]+1),prev+(a.charAt(i-1)==b.charAt(j-1)?0:1));prev=was;}
  }
  return row[b.length()];
 }
 static int score(String raw,String target){
  String a=norm(raw),b=norm(target);
  if(a.isEmpty()||b.isEmpty()||a.length()>120||b.length()>120)return NONE;
  if(a.equals(b))return 0;
  if(a.length()<3||b.length()<3)return NONE;
  boolean cross=(a.matches(".*\\p{IsArabic}.*")&&b.matches(".*\\p{IsLatin}.*"))||(b.matches(".*\\p{IsArabic}.*")&&a.matches(".*\\p{IsLatin}.*"));
  if(cross){
   String x=sound(a),y=sound(b);int min=Math.min(x.length(),y.length());
   if(min>=3&&x.equals(y))return min>=4?1:3;
   if(min>=4&&distance(x,y)==1)return 4;
  }else{
   int min=Math.min(a.length(),b.length()),d=distance(a,b);
   if(min>=4&&d==1)return 2;
   if(min>=7&&d<=2)return 3;
   if(min>=4&&(a.startsWith(b)||b.startsWith(a))&&Math.abs(a.length()-b.length())<=8)return 5;
  }
  return NONE;
 }
 /** Explicit typed launch; never interpret questions or compounds as a local launch. */
 static String typedOpen(String raw){
  if(raw==null||raw.contains("?")||raw.contains("؟"))return "";
  String text=NamaAddress.actionClause(raw).trim();
  text=text.replaceAll("[\\p{M}\\u0640]","").replace('أ','ا').replace('إ','ا').replace('آ','ا')
   .replaceFirst("^(?:(?:لو سمحت|طيب|يلا|please)[،,]?(?:\\s+|$))+","")
   .replaceFirst("^فتاح(?=\\s)","افتح");
  return simpleOpen(text);
 }
 /** A model-proposed app launch must have a positive app-opening clause
  * in this request. A page name or remembered foreground app is not one.
  * Compound V3 plans may only open an app explicitly named first. */
 static String requestedLaunch(String raw,boolean compound){
  if(raw==null||raw.length()>1200||raw.matches("(?s).*[؟?\"«»“”\\p{Cntrl}].*"))return "";
  String text=NamaAddress.command(raw).trim();
  if(compound){
   String[] parts=text.split("(?i)\\s+(?:وبعدين|بعدين|وبعدها|بعدها|ثم|and then|then|and|و(?=(?:افتح|ادخل|روح|فوت|اكتب|ضيف|ابعت|ارسل|ارجع|اطلع|اضغط)))\\s*",2);
   if(parts.length!=2)return "";
   text=parts[0].trim();
  }
  return typedOpen(text);
 }
 /** Ordered non-messaging plans launch last; require a separate final
  * affirmative clause instead of accepting an app name mentioned anywhere. */
 static String orderedLaunch(String raw){
  if(raw==null||raw.length()>1200||raw.matches("(?s).*[؟?\"«»“”\\p{Cntrl}].*"))return "";
  String[] clauses=NamaAddress.command(raw).trim().split("(?i)\\s+(?:وبعدين|بعدين|وبعدها|بعدها|ثم|and then|then|and|و(?=افتح|شغل))\\s*");
  if(clauses.length<2)return "";
  for(int i=0;i<clauses.length-1;i++)if(!typedOpen(clauses[i].trim()).isEmpty())return "";
  return typedOpen(clauses[clauses.length-1].trim());
 }
 static boolean literalLaunchMatch(String query,String knownPackage,String label,String installedPackage){
  String n=norm(query);
  if(n.length()<2||installedPackage==null||installedPackage.isEmpty())return false;
  return knownPackage!=null&&!knownPackage.isEmpty()?knownPackage.equals(installedPackage):n.equals(norm(label));
 }
 static String simpleOpen(String raw){
  if(raw==null||raw.length()>160)return "";
  String s=raw.trim().replaceAll("[\\p{M}\\u0640]","").replace('أ','ا').replace('إ','ا').replace('آ','ا')
   .replaceAll("[؟?!،.]+$","").replaceAll("\\s+"," ");
  if(s.matches("(?is).*(?:[؛;،,]|\\s+(?:وبعدين|بعدين|وبعدها|بعدها|ثم|وبعد|وافتح|وشغل|وابعت|وارسل|واتصل|وابحث|and|then|after that)(?:\\s|$)|\\s+و\\s+(?:افتح|شغل|ابعت|ارسل|اتصل|ابحث|جهز)(?:\\s|$)).*"))return "";
  Matcher m=Pattern.compile("^(?:افتحلي|افتح لي|افتح|شغلي|شغل لي|شغل|open|launch)\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(s);
  if(!m.matches())return "";
  String q=m.group(1).replaceFirst("(?i)^(?:تطبيق|برنامج|app)\\s+","").replaceFirst("(?i)\\s+(?:لو سمحت|من فضلك|please)$","").trim();
  return norm(q).length()<2||q.length()>100?"":q;
 }
}
