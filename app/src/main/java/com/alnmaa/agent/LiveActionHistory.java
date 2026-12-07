package com.alnmaa.agent;

import java.util.*;

/** Session-only action receipts. Never stores arguments, contacts, message text or audio. */
final class LiveActionHistory {
 static final int MAX_CALLS=256,MAX_RECENT=8;
 static final class Receipt {
  final String name;
  final String result;
  Receipt(String name,String result){this.name=name;this.result=result;}
 }
 private final Map<String,Receipt> calls=new LinkedHashMap<>();
 private final ArrayDeque<Receipt> recent=new ArrayDeque<>();
 synchronized Receipt find(String id){return calls.get(id);}
 synchronized boolean reserve(String id,String name){
  if(calls.containsKey(id)||calls.size()>=MAX_CALLS)return false;
  calls.put(id,new Receipt(name,"outcome_unknown_do_not_retry"));return true;
 }
 synchronized void finish(String id,String result){
  Receipt before=calls.get(id);
  if(before==null)return;
  Receipt receipt=new Receipt(before.name,result);
  calls.put(id,receipt);
  if(!actionLabel(receipt.name).isEmpty()){
   recent.addLast(receipt);
   while(recent.size()>MAX_RECENT)recent.removeFirst();
  }
 }
 synchronized void clear(){calls.clear();recent.clear();}
 synchronized String summarize(){
  if(recent.isEmpty())return "no_action_receipts_in_current_session";
  StringBuilder b=new StringBuilder();
  for(Receipt r:recent){if(b.length()>0)b.append('\n');b.append(r.name).append(": ").append(r.result);}
  return b.toString();
 }
 synchronized String latestLabel(){
  Receipt r=recent.peekLast();
  return r==null?"لا يوجد إجراء سابق في الجلسة":actionLabel(r.name)+" — "+resultLabel(r.result);
 }
 private static String actionLabel(String name){
  switch(name){
   case "open_app":return "فتح تطبيق";
   case "run_ordered_steps":return "مهمة متعددة الخطوات";
   case "start_timer":return "مؤقت";
   case "web_search":return "بحث على الإنترنت";
   case "map_search":return "بحث في الخرائط";
   case "show_alarms":return "عرض المنبهات";
   case "set_alarm":return "ضبط منبه";
   case "open_contacts":return "فتح جهات الاتصال";
   case "open_contact":return "فتح جهة اتصال";
   case "dial_contact":return "تجهيز الاتصال";
   case "compose_sms":return "مسودة SMS";
   case "prepare_whatsapp_draft":return "مسودة واتساب";
   case "request_phone_task":return "اقتراح مهمة";
   case "set_media_volume":return "تعديل صوت الوسائط";
   case "get_media_volume":return "قراءة صوت الوسائط";
   case "get_battery_status":return "قراءة البطارية";
   case "open_settings":return "فتح الإعدادات";
   case "propose_screen_button":return "اختيار زر للتنفيذ";
   default:return "";
  }
 }
 private static String resultLabel(String result){
  if(result.startsWith("sequence_verified:"))return "اكتملت الخطوات المحلية وتم التحقق منها";
  if(result.startsWith("sequence_final_launch_unverified:"))return "اكتملت الخطوات المحلية؛ فتح التطبيق أو المؤقت غير مؤكد";
  if(result.startsWith("sequence_stopped_at:"))return "توقفت المهمة عند الخطوة "+result.split(":",3)[1]+"؛ راجع النتيجة";
  if(result.equals("sequence_invalid_not_executed"))return "الخطة غير صالحة؛ لم تُنفذ أي خطوة";
  if(result.matches("volume_verified_percent:[0-9]{1,3}"))return "تم التحقق من مستوى الصوت: "+result.substring(result.indexOf(':')+1)+"%";
  if(result.matches("volume_limited_percent:[0-9]{1,3}"))return "المستوى المتاح: "+result.substring(result.indexOf(':')+1)+"%";
  if(result.matches("media_volume_percent:[0-9]{1,3}"))return "مستوى الصوت: "+result.substring(result.indexOf(':')+1)+"%";
  if(result.matches("battery_percent:[0-9]{1,3};charging:(true|false)"))return "البطارية: "+result.substring(result.indexOf(':')+1,result.indexOf(';'))+"%"+(result.endsWith("true")?" — قيد الشحن":"");
  if(result.equals("button_review_visible_not_clicked"))return "بانتظار تأكيد الضغط";
  if(result.equals("screen_lab_consent_required"))return "اختر التطبيق وأذن بالتنقل أولاً";
  if(result.equals("button_not_found"))return "لم يُعثر على زر مطابق";
  if(result.equals("selected_app_not_visible"))return "التطبيق المختار غير ظاهر";
  if(result.equals("draft_launch_requested_not_sent"))return "طُلب فتح المسودة؛ لم تُرسل";
  if(result.equals("contact_permission_required"))return "فعّل إذن جهات الاتصال من إعدادات المساعد";
  if(result.equals("contact_review_required"))return "يلزم تحديد اسم جهة الاتصال المحفوظ أو الاختيار بين الأسماء المتشابهة";
  if(result.equals("whatsapp_app_review_required"))return "حدد واتساب الشخصي أو واتساب الأعمال";
  if(result.equals("contact_card_launch_requested_not_verified"))return "طُلب فتح بطاقة جهة الاتصال؛ النتيجة غير مؤكدة";
  if(result.equals("contact_chat_launch_requested_not_verified"))return "طُلب فتح محادثة واتساب؛ لم تُرسل رسالة";
  if(result.equals("dialer_requested_not_called"))return "طُلب فتح الاتصال؛ لم يُجرَ الاتصال";
  if(result.endsWith("_not_verified"))return "طُلب التنفيذ؛ لم يتحقق النظام من النتيجة";
  if(result.equals("queued_for_user_review_not_executed"))return "اقتُرحت للمراجعة؛ لم تُنفذ";
  if(result.contains("review")||result.contains("ambiguous"))return "يلزم توضيح أو مراجعة";
  if(result.startsWith("not_executed"))return "لم يُنفذ الإجراء";
  if(result.equals("phone_locked"))return "الهاتف مقفل";
  if(result.equals("outcome_unknown_do_not_retry"))return "النتيجة غير مؤكدة؛ لا تعِد التنفيذ";
  return "تعذر التنفيذ أو لم يُدعم الطلب";
 }
}
