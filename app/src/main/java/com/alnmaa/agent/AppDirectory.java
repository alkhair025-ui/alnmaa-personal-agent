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
 static String norm(String raw){
  if(raw==null)return "";
  return Normalizer.normalize(raw,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
   .replaceAll("[\\p{M}\\u0640]","").replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي')
   .replaceAll("[^\\p{L}\\p{N}]","");
 }
 static String knownPackage(String query){
  String n=norm(query);
  if(Arrays.asList("whatsapp","whatsappmessenger","واتساب","وتساب","واتس","وتس","الواتس","الوتس","الواتساب","الوتساب","واتسابمسنجر").contains(n))return "com.whatsapp";
  if(Arrays.asList("whatsappbusiness","واتساببزنس","وتساببزنس","واتسبيزنس","واتساباعمال","واتسابالاعمال").contains(n))return "com.whatsapp.w4b";
  if(Arrays.asList("telegram","تلغرام","تيليغرام","تليغرام","تيلغرام","تليجرام").contains(n))return "org.telegram.messenger";
  if(Arrays.asList("youtube","يوتيوب","اليوتيوب").contains(n))return "com.google.android.youtube";
  if(Arrays.asList("chrome","googlechrome","كروم","غوغلكروم","جوجلكروم").contains(n))return "com.android.chrome";
  return "";
 }
 static int distance(String a,String b){
  int[] row=new int[b.length()+1];
  for(int j=0;j<=b.length();j++)row[j]=j;
  for(int i=1;i<=a.length();i++){
   int previous=row[0];row[0]=i;
   for(int j=1;j<=b.length();j++){int old=row[j];row[j]=Math.min(Math.min(row[j]+1,row[j-1]+1),previous+(a.charAt(i-1)==b.charAt(j-1)?0:1));previous=old;}
  }
  return row[b.length()];
 }
 static Match find(Context c,String query,String knownPackage){
  String wanted=norm(query);
  if(wanted.isEmpty()||wanted.length()>100)return new Match(Collections.emptyList(),false);
  PackageManager pm=c.getPackageManager();
  Map<String,Entry> apps=new LinkedHashMap<>();
  for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   if(r.activityInfo==null||r.activityInfo.packageName.equals(c.getPackageName()))continue;
   apps.putIfAbsent(r.activityInfo.packageName,new Entry(r,pm));
  }
  List<Entry> exact=new ArrayList<>();
  for(Entry e:apps.values()){
   if(e.pkg.equals(knownPackage)||wanted.equals(norm(e.label)))exact.add(e);
  }
  if(!exact.isEmpty())return new Match(exact,true);
  // Non-exact matches are suggestions only. Never launch one without a user tap.
  if(wanted.length()<3)return new Match(Collections.emptyList(),false);
  Map<Entry,Integer> scores=new HashMap<>();
  for(Entry e:apps.values()){
   String label=norm(e.label);
   if(label.length()<3||label.length()>100)continue;
   int d=distance(wanted,label);
   if(d<= (wanted.length()>=7?2:1))scores.put(e,d);
   else if(wanted.length()>=4&&(label.startsWith(wanted)||wanted.startsWith(label))&&Math.abs(label.length()-wanted.length())<=5)scores.put(e,3);
   else{
    // Package words sometimes supply the English name for localized labels.
    for(String word:e.pkg.split("\\."))if(word.length()>=4&&norm(word).equals(wanted)&&!Arrays.asList("android","google","samsung","mobile","app","apps").contains(word))scores.put(e,2);
   }
  }
  List<Entry> suggestions=new ArrayList<>(scores.keySet());
  suggestions.sort(Comparator.comparingInt((Entry e)->scores.get(e)).thenComparing(e->e.label));
  if(suggestions.size()>5)suggestions=new ArrayList<>(suggestions.subList(0,5));
  return new Match(suggestions,false);
 }
}
