package com.alnmaa.agent;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.text.Normalizer;
import java.util.*;

/** Local launcher inventory. No list of installed apps is sent to a server. */
final class AppDirectory {
 static final class Entry {
  final ResolveInfo activity; final String label, pkg;
  Entry(ResolveInfo r,PackageManager pm){activity=r;label=r.loadLabel(pm).toString();pkg=r.activityInfo.packageName;}
 }
 static final class Match {
  final List<Entry> entries; final boolean exact;
  Match(List<Entry> e,boolean x){entries=e;exact=x;}
 }
 static String norm(String raw){return AppNameMatcher.norm(raw);}
 static String knownPackage(String query){
  String n=norm(query);
  if(n.startsWith("ال")&&n.length()>4)n=n.substring(2);
  if(Arrays.asList("whatsapp","whatsappmessenger","واتساب","وتساب","واتس","وتس","الواتس","الوتس","الواتساب","الوتساب","واتسابمسنجر").contains(n))return "com.whatsapp";
  if(Arrays.asList("whatsappbusiness","واتساببزنس","واتساببيزنس","وتساببزنس","وتساببيزنس","واتسبيزنس","واتساباعمال","واتساعمال","واتساعمال","واتسابالاعمال","واتسالاعمال","واتسابللاعمال","واتسللاعمال","وتسابالاعمال","whatsappللاعمال","whatsappالاعمال","الواتسابللاعمال").contains(n))return "com.whatsapp.w4b";
  if(Arrays.asList("telegram","تلغرام","تيليغرام","تليغرام","تيلغرام","تليجرام").contains(n))return "org.telegram.messenger";
  if(Arrays.asList("youtube","يوتيوب","اليوتيوب").contains(n))return "com.google.android.youtube";
  if(Arrays.asList("chrome","googlechrome","كروم","غوغلكروم","جوجلكروم").contains(n))return "com.android.chrome";
  if(Arrays.asList("facebook","فيسبوك").contains(n))return "com.facebook.katana";
  if(Arrays.asList("messenger","ماسنجر","مسنجر").contains(n))return "com.facebook.orca";
  if(Arrays.asList("instagram","انستغرام","انستقرام","انستجرام","انستا").contains(n))return "com.instagram.android";
  if(Arrays.asList("tiktok","تيكتوك","تكتوك").contains(n))return "com.zhiliaoapp.musically";
  if(Arrays.asList("chatgpt","شاتجيبيتي","تشاتجيبيتي","شاتجبت","تشاتجبت").contains(n))return "com.openai.chatgpt";
  if(Arrays.asList("gemini","جيميني","جيمني","جمني").contains(n))return "com.google.android.apps.bard";
  if(Arrays.asList("gmail","جيميل","جيميلغوغل").contains(n))return "com.google.android.gm";
  if(Arrays.asList("googlemaps","غوغلمابس","جوجلمابس","خرائطغوغل","خرائطجوجل").contains(n))return "com.google.android.apps.maps";
  if(Arrays.asList("googledrive","غوغلدرايف","جوجلدرايف").contains(n))return "com.google.android.apps.docs";
  if(Arrays.asList("outlook","اوتلوك").contains(n))return "com.microsoft.office.outlook";
  if(Arrays.asList("canva","كانفا").contains(n))return "com.canva.editor";
  if(Arrays.asList("spotify","سبوتيفاي","سبوتفاي").contains(n))return "com.spotify.music";
  if(Arrays.asList("netflix","نتفليكس","نيتفليكس").contains(n))return "com.netflix.mediaclient";
  if(Arrays.asList("snapchat","سنابشات","سناب").contains(n))return "com.snapchat.android";
  if(Arrays.asList("linkedin","لينكدان").contains(n))return "com.linkedin.android";
  if(Arrays.asList("capcut","كابكت","كابكات").contains(n))return "com.lemon.lvoverseas";
  if(Arrays.asList("zoom","زووم","زوم").contains(n))return "us.zoom.videomeetings";
  return "";
 }

 private static final String ALIASES="local_app_aliases_v1";
 static void remember(Context c,String query,Entry entry){
  String key=norm(query);if(key.length()<2||key.length()>100)return;
  android.content.SharedPreferences p=c.getSharedPreferences(ALIASES,Context.MODE_PRIVATE);
  if(!p.contains(key)&&p.getAll().size()>=128)return;
  p.edit().putString(key,entry.pkg).apply();
 }
 static void clearAliases(Context c){c.getSharedPreferences(ALIASES,Context.MODE_PRIVATE).edit().clear().apply();}
 static List<Entry> list(Context c){
  PackageManager pm=c.getPackageManager();Map<String,Entry> apps=new LinkedHashMap<>();
  for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   if(r.activityInfo==null||r.activityInfo.packageName.equals(c.getPackageName()))continue;
   apps.putIfAbsent(r.activityInfo.packageName,new Entry(r,pm));
  }
  List<Entry> entries=new ArrayList<>(apps.values());
  entries.sort(Comparator.comparing((Entry e)->e.label,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.pkg));
  return entries;
 }
 /** No learned alias or phonetic/fuzzy fallback for the explicit typed fast path. */
 static Match findLiteral(Context c,String query){
  String known=knownPackage(query);
  List<Entry> matches=new ArrayList<>();
  for(Entry e:list(c))if(AppNameMatcher.literalLaunchMatch(query,known,e.label,e.pkg))matches.add(e);
  return new Match(matches,matches.size()==1);
 }
 /** Resolve the request independently of the model suggestion. Do not
  * use learned or approximate matches for an automatically executed launch. */
 static Entry groundedLaunch(Context c,String query,String proposed){
  if(query==null||query.isEmpty()||proposed==null||proposed.isEmpty())return null;
  Match requested=findLiteral(c,query);
  if(!requested.exact||requested.entries.size()!=1)return null;
  Entry entry=requested.entries.get(0);
  return AppNameMatcher.literalLaunchMatch(proposed,knownPackage(proposed),entry.label,entry.pkg)?entry:null;
 }
 static Match find(Context c,String query,String knownPackage){
  String wanted=norm(query);
  if(wanted.length()<2||wanted.length()>100)return new Match(Collections.emptyList(),false);
  List<Entry> apps=list(c);
  String learned=c.getSharedPreferences(ALIASES,Context.MODE_PRIVATE).getString(wanted,"");
  if(!learned.isEmpty())for(Entry e:apps)if(e.pkg.equals(learned))return new Match(Collections.singletonList(e),true);
  List<Entry> exact=new ArrayList<>();
  for(Entry e:apps)if(e.pkg.equals(knownPackage)||wanted.equals(norm(e.label)))exact.add(e);
  if(!exact.isEmpty())return new Match(exact,true);
  Map<Entry,Integer> scores=new HashMap<>();
  for(Entry e:apps){
   int score=AppNameMatcher.score(query,e.label);
   for(String word:e.pkg.split("\\.")){
    if(word.length()<4||Arrays.asList("android","google","samsung","mobile","app","apps","client","messenger").contains(word))continue;
    int value=AppNameMatcher.score(query,word);
    if(value<=5)score=Math.min(score,Math.max(3,value+2));
   }
   if(score<AppNameMatcher.NONE)scores.put(e,score);
  }
  List<Entry> matches=new ArrayList<>(scores.keySet());
  matches.sort(Comparator.comparingInt((Entry e)->scores.get(e)).thenComparing(e->e.label).thenComparing(e->e.pkg));
  // Only a unique strong cross-script match without close competitors may launch.
  if(!matches.isEmpty()&&scores.get(matches.get(0))==1&&(matches.size()==1||scores.get(matches.get(1))>=4))
   return new Match(Collections.singletonList(matches.get(0)),true);
  if(matches.size()>5)matches=new ArrayList<>(matches.subList(0,5));
  return new Match(matches,false);
 }
}
