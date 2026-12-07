package com.alnmaa.agent;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract;
import java.util.*;

/** Resolve contacts locally. Approximate matches are suggestions, never automatic recipients. */
final class LiveContactLookup {
 static final int MAX_ROWS=20000, MAX_CHOICES=12;
 static final class Entry {
  final String name,number,displayNumber;
  final int score;
  Entry(String name,String number,String displayNumber,int score){
   this.name=name;this.number=number;this.displayNumber=displayNumber;this.score=score;
  }
 }
 static final class Result {
  final String status;
  final List<Entry> entries;
  Result(String status,List<Entry> entries){this.status=status;this.entries=entries;}
  String exactNumber(){return "exact".equals(status)&&entries.size()==1?entries.get(0).number:"";}
 }
 private static Result empty(String status){return new Result(status,Collections.emptyList());}
 static String international(String raw){
  if(raw==null)return "";
  StringBuilder b=new StringBuilder();
  for(int i=0;i<raw.length();i++){
   char c=raw.charAt(i);int d=Character.digit(c,10);
   if(d>=0)b.append((char)('0'+d));
   else if(c=='+'||c==' '||c=='('||c==')'||c=='-')b.append(c);
   else return "";
  }
  String n=b.toString().replaceAll("[ ()-]","");
  if(n.startsWith("00"))n="+"+n.substring(2);
  return n.matches("\\+[1-9][0-9]{6,14}")?n:"";
 }
 static int score(String wanted,String name){
  int score=AppNameMatcher.score(wanted,name);
  if(score==0)return 0;
  for(String token:name.split("\\s+")){
   int partial=AppNameMatcher.score(wanted,token);
   if(partial<=3)score=Math.min(score,Math.max(2,partial+1));
  }
  // For a spoken first and last name, allow saved middle names or a reversed
  // display order. These matches remain suggestions for local selection.
  String[] parts=wanted.trim().split("\\s+");
  if(score!=0&&parts.length>=2&&parts.length<=4){
   String[] tokens=name.trim().split("\\s+");
   boolean[] used=new boolean[tokens.length];
   for(String part:parts){
    int best=-1,bestScore=AppNameMatcher.NONE;
    for(int i=0;i<tokens.length;i++){
     if(used[i])continue;
     int candidate=AppNameMatcher.score(part,tokens[i]);
     if(candidate<bestScore){best=i;bestScore=candidate;}
    }
    if(best<0||bestScore>3)return score;
    used[best]=true;
   }
   return Math.min(score,4);
  }
  return score;
 }
 static Result search(Context c,String recipient){
  if(recipient==null||recipient.trim().isEmpty()||recipient.length()>120)return empty("invalid_contact");
  String number=international(recipient);
  if(!number.isEmpty())return new Result("exact",Collections.singletonList(new Entry(recipient,number,number,0)));
  if(c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return empty("contact_permission_required");
  if(AppNameMatcher.norm(recipient).length()<2||!recipient.matches(".*\\p{L}.*"))return empty("contact_international_number_required");
  Map<String,Entry> exact=new LinkedHashMap<>(),similar=new LinkedHashMap<>();
  boolean unresolvedExact=false;
  String[] cols={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
    ContactsContract.CommonDataKinds.Phone.NUMBER,ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER};
  try(Cursor cursor=c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,cols,null,null,null)){
   if(cursor==null)return empty("contacts_unavailable");
   int read=0;
   while(cursor.moveToNext()){
    if(++read>MAX_ROWS)return empty("contact_search_incomplete");
    String name=cursor.getString(0),raw=cursor.getString(1),normalized=cursor.getString(2);
    if(name==null||name.length()>160)continue;
    int score=score(recipient,name);
    if(score>=AppNameMatcher.NONE)continue;
    // Prefer the explicitly saved international value; do not guess a country.
    String intl=international(raw);
    if(intl.isEmpty())intl=international(normalized);
    if(score==0&&intl.isEmpty())unresolvedExact=true;
    if(intl.isEmpty())continue;
    Map<String,Entry> dest=score==0?exact:similar;
    Entry previous=dest.get(intl);
    if(previous==null||score<previous.score)
     dest.put(intl,new Entry(name,intl,raw==null?intl:raw,score));
   }
  }catch(RuntimeException e){return empty("contacts_unavailable");}
  if(exact.size()==1&&!unresolvedExact)return new Result("exact",new ArrayList<>(exact.values()));
  List<Entry> list=new ArrayList<>(exact.isEmpty()?similar.values():exact.values());
  list.sort(Comparator.comparingInt((Entry e)->e.score).thenComparing(e->e.name,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.number));
  if(list.size()>MAX_CHOICES)list=new ArrayList<>(list.subList(0,MAX_CHOICES));
  if(!list.isEmpty())return new Result("contact_choices_available",list);
  return empty(unresolvedExact?"contact_international_number_required":"contact_not_found");
 }
}
