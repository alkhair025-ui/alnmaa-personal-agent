package com.alnmaa.agent;

import android.Manifest;
import android.app.KeyguardManager;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import java.util.*;

/** Bounded local intents during an explicit live session; never sends a message. */
final class LivePhoneActions {
 private LivePhoneActions(){}
 private static boolean canLaunch(Context c){
  KeyguardManager k=c.getSystemService(KeyguardManager.class);
  RoleManager r=Build.VERSION.SDK_INT>=29?c.getSystemService(RoleManager.class):null;
  return k!=null&&!k.isKeyguardLocked()&&r!=null&&r.isRoleHeld(RoleManager.ROLE_ASSISTANT);
 }
 static String timer(Context c,String raw){
  if(!raw.matches("[0-9]{1,5}"))return "invalid_timer_duration";
  int seconds=Integer.parseInt(raw);
  if(seconds<1||seconds>86400)return "invalid_timer_duration";
  if(!canLaunch(c))return "review_required";
  try{
   Intent i=new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,seconds)
     .putExtra(AlarmClock.EXTRA_SKIP_UI,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   c.startActivity(i);
   return "timer_requested_not_verified";
  }catch(RuntimeException e){return "review_required";}
 }
 private static String international(String raw){
  if(raw==null)return "";
  StringBuilder b=new StringBuilder();
  for(int i=0;i<raw.length();i++){
   char ch=raw.charAt(i);int d=Character.digit(ch,10);
   if(d>=0)b.append((char)('0'+d));else if(ch=='+'||ch==' '||ch=='('||ch==')'||ch=='-')b.append(ch);
   else return "";
  }
  String n=b.toString().replaceAll("[ ()-]","");
  if(n.startsWith("00"))n="+"+n.substring(2);
  return n.matches("\\+[1-9][0-9]{6,14}")?n:"";
 }
 static String whatsapp(Context c,String recipient,String text,String app){
  if(recipient.isEmpty()||recipient.length()>120||text.trim().isEmpty()||text.length()>400)return "invalid_draft";
  if(!canLaunch(c))return "review_required";
  List<String> packages=new ArrayList<>();
  Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo info:c.getPackageManager().queryIntentActivities(launcher,0)){
   if(info.activityInfo==null)continue;
   String pkg=info.activityInfo.packageName;
   if(("com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg))&&!packages.contains(pkg))packages.add(pkg);
  }
  String pkg;
  if("business".equals(app))pkg="com.whatsapp.w4b";
  else if("personal".equals(app))pkg="com.whatsapp";
  else if("unspecified".equals(app)&&packages.size()==1)pkg=packages.get(0);
  else return "review_required";
  if(!packages.contains(pkg))return "review_required";
  String number=international(recipient);
  if(number.isEmpty()){
   if(c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return "review_required";
   String wanted=AppNameMatcher.norm(recipient);
   if(wanted.length()<2||!recipient.matches(".*\\p{L}.*"))return "review_required";
   Set<String> matches=new HashSet<>();boolean unresolved=false;
   String[] columns={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER};
   try(Cursor cursor=c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,columns,null,null,null)){
    if(cursor==null)return "review_required";
    while(cursor.moveToNext()){
     if(!wanted.equals(AppNameMatcher.norm(cursor.getString(0))))continue;
     String n=international(cursor.getString(1));
     if(n.isEmpty())unresolved=true;else matches.add(n);
     if(matches.size()>1)return "review_required";
    }
   }catch(RuntimeException e){return "review_required";}
   if(unresolved||matches.size()!=1)return "review_required";
   number=matches.iterator().next();
  }
  if(!canLaunch(c))return "review_required";
  try{
   Uri link=Uri.parse("https://wa.me/").buildUpon().appendPath(number.substring(1)).appendQueryParameter("text",text).build();
   c.startActivity(new Intent(Intent.ACTION_VIEW,link).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   return "draft_launch_requested_not_sent";
  }catch(RuntimeException e){return "review_required";}
 }
}
