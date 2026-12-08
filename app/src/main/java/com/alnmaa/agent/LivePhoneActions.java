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
import java.time.*;

/** Bounded local intents during an explicit live session; never sends a message. */
final class LivePhoneActions {
 private LivePhoneActions(){}
 private static boolean canLaunch(Context c){
  KeyguardManager k=c.getSystemService(KeyguardManager.class);
  RoleManager r=Build.VERSION.SDK_INT>=29?c.getSystemService(RoleManager.class):null;
  return k!=null&&!k.isKeyguardLocked()&&(LiveVoiceActivity.chatVisible()||(r!=null&&r.isRoleHeld(RoleManager.ROLE_ASSISTANT)));
 }
 static String mediaVolume(Context c){
  android.media.AudioManager audio=c.getSystemService(android.media.AudioManager.class);
  if(audio==null)return "volume_unavailable";
  try{
   int max=audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
   int current=audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
   return max>0?"media_volume_percent:"+Math.round(100f*current/max):"volume_unavailable";
  }catch(RuntimeException ex){return "volume_unavailable";}
 }
 static String setMediaVolume(Context c,String raw){
  if(raw==null||!raw.matches("[0-9]{1,3}"))return "invalid_volume";
  int percent=Integer.parseInt(raw);
  if(percent>100)return "invalid_volume";
  android.media.AudioManager audio=c.getSystemService(android.media.AudioManager.class);
  if(audio==null)return "volume_unavailable";
  try{
   if(audio.isVolumeFixed())return "volume_fixed";
   int max=audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
   if(max<=0)return "volume_unavailable";
   int wanted=Math.round(max*percent/100f);
   audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC,wanted,android.media.AudioManager.FLAG_SHOW_UI);
   int actual=audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
   int actualPercent=Math.round(100f*actual/max);
   return (actual==wanted?"volume_verified_percent:":"volume_limited_percent:")+actualPercent;
  }catch(RuntimeException ex){return "volume_change_unavailable";}
 }
 static String battery(Context c){
  android.os.BatteryManager b=c.getSystemService(android.os.BatteryManager.class);
  if(b==null)return "battery_unavailable";
  try{
   int level=b.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
   if(level<0||level>100)return "battery_unavailable";
   return "battery_percent:"+level+";charging:"+b.isCharging();
  }catch(RuntimeException ex){return "battery_unavailable";}
 }
 static String settings(Context c,String page){
  String action;
  switch(page){
   case "wifi":action=android.provider.Settings.ACTION_WIFI_SETTINGS;break;
   case "bluetooth":action=android.provider.Settings.ACTION_BLUETOOTH_SETTINGS;break;
   case "display":action=android.provider.Settings.ACTION_DISPLAY_SETTINGS;break;
   case "sound":action=android.provider.Settings.ACTION_SOUND_SETTINGS;break;
   case "battery":action=android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS;break;
   case "general":action=android.provider.Settings.ACTION_SETTINGS;break;
   default:return "unsupported_settings_page";
  }
  return launch(c,new Intent(action),"settings_open_requested_not_verified");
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
 static String search(Context c,String query,boolean map){
  if(query.trim().isEmpty()||query.length()>500)return "invalid_search";
  Uri uri=map?Uri.parse("geo:0,0?q="+Uri.encode(query)):
   Uri.parse("https://www.google.com/search").buildUpon().appendQueryParameter("q",query).build();
  return launch(c,new Intent(Intent.ACTION_VIEW,uri),"search_launch_requested_not_verified");
 }
 static String alarms(Context c){
  return launch(c,new Intent(AlarmClock.ACTION_SHOW_ALARMS),"alarms_launch_requested_not_verified");
 }
 static String alarm(Context c,String time,String date){
  try{
   if(!time.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")||!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))return "invalid_alarm_time";
   LocalTime at=LocalTime.parse(time);
   LocalDate requested=LocalDate.parse(date);
   LocalDateTime now=LocalDateTime.now(),next=now.toLocalDate().atTime(at);
   if(!next.isAfter(now))next=next.plusDays(1);
   if(!requested.equals(next.toLocalDate()))return "only_next_occurrence_supported";
   Intent i=new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,at.getHour())
    .putExtra(AlarmClock.EXTRA_MINUTES,at.getMinute()).putExtra(AlarmClock.EXTRA_SKIP_UI,true);
   return launch(c,i,"alarm_requested_not_verified");
  }catch(DateTimeException e){return "invalid_alarm_time";}
 }
 private static String launch(Context c,Intent intent,String result){
  if(!canLaunch(c))return "review_required";
  try{c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return result;}
  catch(RuntimeException e){return "review_required";}
 }
 /** Local contact lookup: only a unique normalized exact match may open automatically.
  *  No contact identifiers, telephone numbers or other directory contents are returned to AI.
  */
 /** Official Telegram deep link for Saved Messages, restricted to installed official client. */
 static String telegramSaved(Context c){
  if(!canLaunch(c))return "review_required";
  List<String> installed=new ArrayList<>();
  Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo info:c.getPackageManager().queryIntentActivities(launcher,0)){
   if(info.activityInfo==null)continue;
   String pkg=info.activityInfo.packageName;
   if(("org.telegram.messenger".equals(pkg)||"org.telegram.messenger.web".equals(pkg))&&!installed.contains(pkg))installed.add(pkg);
  }
  if(installed.size()!=1)return installed.isEmpty()?"telegram_unavailable":"telegram_app_review_required";
  return launch(c,new Intent(Intent.ACTION_VIEW,Uri.parse("tg://settings/saved-messages")).setPackage(installed.get(0)),"telegram_saved_launch_requested_not_verified");
 }
 static String openContacts(Context c){
  return launch(c,new Intent(Intent.ACTION_VIEW,ContactsContract.Contacts.CONTENT_URI),"contacts_launch_requested_not_verified");
 }
 static String openContact(Context c,String recipient,String destination){
  if(recipient==null||recipient.trim().isEmpty()||recipient.length()>120)return "invalid_contact";
  if(!Arrays.asList("contacts","whatsapp_personal","whatsapp_business","whatsapp_unspecified").contains(destination))return "invalid_contact_destination";
  if(!canLaunch(c))return "review_required";
  if(!"contacts".equals(destination)){
   String app=destination.substring("whatsapp_".length());
   String pkg=whatsappPackage(c,app);
   if(pkg.isEmpty())return "whatsapp_app_review_required";
   String number=resolveNumber(c,recipient,true);
   if(number.isEmpty())return c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED?"contact_permission_required":"contact_review_required";
   Uri link=Uri.parse("https://wa.me/").buildUpon().appendPath(number.substring(1)).build();
   return launch(c,new Intent(Intent.ACTION_VIEW,link).setPackage(pkg),"contact_chat_launch_requested_not_verified");
  }
  if(c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return "contact_permission_required";
  String wanted=AppNameMatcher.norm(recipient);
  if(wanted.length()<2||!recipient.matches(".*\\p{L}.*"))return "contact_review_required";
  Uri match=null;
  String[] columns={ContactsContract.Contacts._ID,ContactsContract.Contacts.LOOKUP_KEY,ContactsContract.Contacts.DISPLAY_NAME_PRIMARY};
  try(Cursor cursor=c.getContentResolver().query(ContactsContract.Contacts.CONTENT_URI,columns,null,null,null)){
   if(cursor==null)return "contacts_unavailable";
   while(cursor.moveToNext()){
    if(!wanted.equals(AppNameMatcher.norm(cursor.getString(2))))continue;
    Uri candidate=ContactsContract.Contacts.getLookupUri(cursor.getLong(0),cursor.getString(1));
    if(candidate==null)return "contact_review_required";
    if(match!=null&&!match.equals(candidate))return "contact_review_required";
    match=candidate;
   }
  }catch(RuntimeException ex){return "contacts_unavailable";}
  return match==null?"contact_review_required":launch(c,new Intent(Intent.ACTION_VIEW,match),"contact_card_launch_requested_not_verified");
 }
 static String dial(Context c,String recipient){
  if(!canLaunch(c))return "review_required";
  String number=resolveNumber(c,recipient,false);
  if(number.isEmpty())return "contact_review_required";
  return launch(c,new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number,null)),"dialer_requested_not_called");
 }
 static String sms(Context c,String recipient,String text){
  if(text.trim().isEmpty()||text.length()>1000)return "invalid_draft";
  if(!canLaunch(c))return "review_required";
  String number=resolveNumber(c,recipient,false);
  if(number.isEmpty())return "contact_review_required";
  Intent intent=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",number,null)).putExtra("sms_body",text);
  return launch(c,intent,"draft_launch_requested_not_sent");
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
 private static String phoneNumber(String raw,boolean requireInternational){
  String intl=international(raw);
  if(!intl.isEmpty()||requireInternational||raw==null)return intl;
  StringBuilder b=new StringBuilder();
  for(int i=0;i<raw.length();i++){
   char ch=raw.charAt(i);int d=Character.digit(ch,10);
   if(d>=0)b.append((char)('0'+d));else if(ch!=' '&&ch!='('&&ch!=')'&&ch!='-')return "";
  }
  String n=b.toString();
  return n.matches("[0-9]{7,15}")&&!n.startsWith("00")?n:"";
 }
 private static String resolveNumber(Context c,String recipient,boolean requireInternational){
  if(recipient==null||recipient.trim().isEmpty()||recipient.length()>120)return "";
  String direct=phoneNumber(recipient,requireInternational);
  if(!direct.isEmpty())return direct;
  if(c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return "";
  String wanted=requireInternational?V3ChatIdentity.key(recipient):AppNameMatcher.norm(recipient);
  if(wanted.length()<2||!recipient.matches(".*\\p{L}.*"))return "";
  Set<String> matches=new HashSet<>();boolean unresolved=false;
  String[] columns={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER,ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER};
  try(Cursor cursor=c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,columns,null,null,null)){
   if(cursor==null)return "";
   while(cursor.moveToNext()){
    if(!wanted.equals(requireInternational?V3ChatIdentity.key(cursor.getString(0)):AppNameMatcher.norm(cursor.getString(0))))continue;
    String n=phoneNumber(cursor.getString(1),requireInternational);
    if(n.isEmpty()&&requireInternational)n=international(cursor.getString(2));
    if(n.isEmpty())unresolved=true;else matches.add(n);
    if(matches.size()>1)return "";
   }
  }catch(RuntimeException e){return "";}
  return !unresolved&&matches.size()==1?matches.iterator().next():"";
 }
 private static String whatsappPackage(Context c,String app){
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
  else return "";
  return packages.contains(pkg)?pkg:"";
 }
 static String whatsapp(Context c,String recipient,String text,String app){
  if(recipient==null||recipient.trim().isEmpty()||recipient.length()>120||text==null||text.trim().isEmpty()||text.length()>1000||!Arrays.asList("personal","business","unspecified").contains(app))return "invalid_draft";
  if(!canLaunch(c))return "review_required";
  String pkg=whatsappPackage(c,app);
  if(pkg.isEmpty())return "whatsapp_app_review_required";
  String number=resolveNumber(c,recipient,true);
  if(number.isEmpty())return c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED?"contact_permission_required":"contact_review_required";
  if(!canLaunch(c))return "review_required";
  try{
   Uri link=Uri.parse("https://wa.me/").buildUpon().appendPath(number.substring(1)).appendQueryParameter("text",text).build();
   c.startActivity(new Intent(Intent.ACTION_VIEW,link).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   return "draft_launch_requested_not_sent";
  }catch(RuntimeException e){return "review_required";}
 }
}
