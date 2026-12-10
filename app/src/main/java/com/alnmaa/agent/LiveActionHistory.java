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
 interface Journal {void event(String id,String name,String result);}
 private Journal journal;
 synchronized void setJournal(Journal next){journal=next;}
 synchronized Receipt find(String id){return calls.get(id);}
 synchronized boolean reserve(String id,String name){
  if(calls.containsKey(id)||calls.size()>=MAX_CALLS)return false;
  calls.put(id,new Receipt(name,"outcome_unknown_do_not_retry"));
  if(journal!=null)journal.event(id,name,"reserved_not_yet_verified");return true;
 }
 synchronized void finish(String id,String result){
  Receipt before=calls.get(id);
  if(before==null)return;
  Receipt receipt=new Receipt(before.name,result);
  calls.put(id,receipt);
  if(journal!=null)journal.event(id,receipt.name,result);
  recent.remove(before);
  if(!actionLabel(receipt.name).isEmpty()&&!Arrays.asList("local_command_no_spoken_reply","not_executed_parallel_step","explicit_stop_required").contains(result)){
   recent.addLast(receipt);
   while(recent.size()>MAX_RECENT)recent.removeFirst();
  }
 }
 /** Historical status for the latest requested action, ordered by reservation,
  * not asynchronous completion. This is not a current screen or action grant. */
 static final class ContextReceipt {
  final String action,evidence;
  ContextReceipt(String action,String evidence){this.action=action;this.evidence=evidence;}
 }
 synchronized ContextReceipt latestExecutionContext(){
  Receipt latest=null;
  for(Receipt r:calls.values()){
   if(actionLabel(r.name).isEmpty()||"get_media_volume".equals(r.name)||"get_battery_status".equals(r.name))continue;
   if(Arrays.asList("local_command_no_spoken_reply","not_executed_parallel_step","conversation_not_action").contains(r.result))continue;
   latest=r;
  }
  return latest==null?new ContextReceipt("","no_receipt"):new ContextReceipt(latest.name,evidence(latest.result));
 }
 private static String evidence(String result){
  if(result==null)return "unverified";
  switch(result){
   case "outcome_unknown_do_not_retry":return "receipt_not_yet_available";
   case "v4_goal_pending":case "v4_goal_app_launch_pending":
   case "v3_task_pending":case "sequence_whatsapp_pending":
   case "chat_switch_pending":case "tab_switch_pending":
   case "v4_navigation_requested_not_verified":return "pending";
   case "v4_goal_verified":return "goal_verified";
   case "app_foreground_verified":case "app_already_foreground":return "foreground_verified";
   case "chat_header_verified":case "tab_verified":case "v3_chat_list_verified":return "navigation_verified";
   case "draft_text_verified_not_sent":case "draft_appended_verified_not_sent":case "draft_already_written":return "editor_verified_not_sent";
   case "send_composer_cleared_not_delivery_verified":return "composer_cleared_delivery_unverified";
   case "v4_goal_cancelled":case "sequence_whatsapp_cancelled":return "cancelled";
   case "v4_navigation_layout_changed_not_verified":return "layout_changed_goal_unverified";
   default:
    if(result.startsWith("v3_cancelled:"))return "cancelled";
    if(result.startsWith("v4_goal_stopped_")||result.startsWith("v3_stopped:"))return "stopped_unverified";
    if(result.startsWith("v3_completed:"))return result.contains("send_composer_cleared_not_delivery_verified")?"composer_cleared_delivery_unverified":"steps_verified_only";
    return "unverified";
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
  if(name.equals("clear_written_draft"))return "مسح المسودة";
  if(name.equals("clinic_login"))return "دخول عيادتي";
  switch(name){
   case "open_app":return "فتح تطبيق";
   case "v4_typed_scroll":return "تمرير الشاشة";
   case "run_ordered_steps":return "مهمة متعددة الخطوات";
   case "run_whatsapp_steps":return "مهمة واتساب متسلسلة";
    case "submit_phone_task_v3":return "مهمة Gemini";
   case "start_timer":return "مؤقت";
   case "web_search":return "بحث على الإنترنت";
   case "map_search":return "بحث في الخرائط";
   case "show_alarms":return "عرض المنبهات";
   case "set_alarm":return "ضبط منبه";
   case "open_contacts":return "فتح جهات الاتصال";
   case "choose_visible_chat":return "اختيار المحادثة بالصوت";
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
   case "live_navigate":return "التنقّل داخل التطبيق";
   case "v4_app_goal":return "فتح تطبيق والوصول للهدف";
   case "v4_foreground_goal":return "الوصول للصفحة المطلوبة";
   case "v4_fast_navigation":return "تنقّل محلي مباشر";
   case "send_current_draft":case "send_written_draft":return "إرسال المسودة الحالية";
   case "attachment_open":case "prepare_attachment":return "فتح المرفقات";
   case "attachment_kind":return "اختيار نوع المرفق";
   case "attachment_select":return "تحديد المرفق";
   case "attachment_send":return "إرسال المرفق";
   case "attachment_cancel":return "إلغاء المرفق";
   case "delete_message":return "حذف رسالة محددة محلياً";
   case "live_write_draft":return "كتابة داخل التطبيق المفتوح";
   case "cancel_pending_recipient":return "إلغاء الطلب المعلّق";
   default:return "";
  }
 }
 private static String resultLabel(String result){
  if(result.equals("v3_task_pending"))return "جارٍ تنفيذ مهمة Gemini";
   if(result.startsWith("v3_completed:"))return result.contains("send_composer_cleared_not_delivery_verified")?"تم تنفيذ الخطوات وتحقق إفراغ حقل الرسالة؛ وصولها غير مؤكد":"تم التحقق من خطوات المهمة";
   if(result.startsWith("v3_stopped:"))return "توقفت المهمة عند خطوة غير مؤكدة؛ لم تُعد المحاولة";
   if(result.startsWith("v3_cancelled:"))return "أُلغيت الخطوات المتبقية";
   if(result.startsWith("v3_plan_"))return "الخطة غير مدعومة أو غير مصرح بها";
   if(result.equals("sequence_whatsapp_pending"))return "جارٍ التنفيذ والتحقق من الخطوات";
  if(result.equals("sequence_whatsapp_verified"))return "تم التحقق من جميع خطوات التنقّل والكتابة المطلوبة";
  if(result.equals("sequence_whatsapp_cancelled"))return "أُلغيت الخطوات المتبقية؛ لا يُعاد التنفيذ";
  if(result.equals("sequence_requires_complete_input"))return "لم يكتمل النص المسموع؛ لم تبدأ المهمة";
  if(result.equals("app_foreground_verified"))return "تم التحقق من التطبيق المفتوح";
  if(result.equals("launch_requested_not_verified"))return "طُلب فتح التطبيق؛ النتيجة غير مؤكدة";
  if(result.equals("app_launch_not_verified"))return "انتهت مهلة التحقق من ظهور التطبيق";
  if(result.equals("app_control_disabled"))return "التحكم بالتطبيقات غير مفعّل في إعدادات نما";
  if(result.equals("app_control_excluded"))return "هذا التطبيق خارج نطاق التحكم المسموح";
  if(result.equals("app_ambiguous_or_not_found"))return "تعذر تحديد تطبيق مثبت واحد بهذا الاسم";
  if(result.equals("launch_input_not_complete"))return "لم يكتمل أمر فتح التطبيق";
  if(result.equals("launch_app_not_requested"))return "تعذر مطابقة التطبيق المقترح مع طلبك الحالي";
  if(result.equals("launch_requires_foreground"))return "لفتح التطبيقات، اجعل نما بالواجهة أو مساعد الهاتف الافتراضي";
  if(result.equals("launch_unavailable"))return "تعذر تشغيل التطبيق من أندرويد";
  if(result.equals("app_control_disabled_or_excluded"))return "التحكم بالتطبيق متوقف أو التطبيق مستثنى";
  if(result.equals("speaker_trial_voice_control_disabled"))return "التجربة الصوتية للمحادثة فقط؛ لم يُنفذ الأمر";
  if(result.startsWith("sequence_whatsapp_stopped:")){
   String[] parts=result.split(":",3);
   return "توقفت المهمة عند الخطوة "+(parts.length>1?parts[1]:"؟")+"؛ لم تُنفذ الخطوات التالية";
  }
  if(result.equals("draft_cleared"))return "تم مسح نص المسودة";
  if(result.equals("draft_already_written"))return "النص مكتوب بالفعل";
  if(result.equals("clinic_login_requested"))return "تم الضغط على دخول";
  if(result.equals("clinic_site_unverified"))return "تعذر التحقق من عنوان موقع عيادتي";
  if(result.equals("clinic_button_unavailable"))return "تعذر تحديد زر دخول";
  if(result.equals("draft_clear_unverified")||result.equals("draft_clear_failed"))return "تعذر تأكيد مسح المسودة";
  if(result.equals("chat_header_verified"))return "تم التحقق من عنوان المحادثة المفتوحة";
  if(result.equals("tab_verified"))return "تم التحقق من التبويب المحدد";
  if(result.equals("tab_switch_pending"))return "جارٍ الانتقال إلى التبويب";
  if(result.equals("tab_click_requested_not_verified"))return "طُلب فتح التبويب؛ النتيجة غير مؤكدة";
  if(result.equals("tab_not_visible")||result.equals("tab_result_unverified"))return "تعذر التحقق من التبويب المطلوب";
  if(result.equals("home_requested_not_verified"))return "طُلب الخروج إلى الشاشة الرئيسية";
  if(result.equals("home_scope_requires_app_navigation"))return "المطلوب صفحة داخل التطبيق؛ لم يتم الخروج إلى شاشة الهاتف";
  if(result.equals("explicit_command_required"))return "الأمر المسموع غير واضح؛ لم يُنفذ";
  if(result.equals("delete_message_pending"))return "جارٍ تحديد الرسالة المطلوبة";
  if(result.equals("delete_local_requested_not_verified"))return "طُلب حذف الرسالة لديّ؛ النتيجة غير مؤكدة";
  if(result.equals("delete_message_not_unique"))return "لم أجد رسالة واحدة مطابقة للنص؛ لم تُحذف أي رسالة";
  if(result.equals("delete_exact_text_required"))return "حدد نص الرسالة المقصودة";
  if(result.equals("delete_selection_unverified")||result.equals("delete_selection_changed"))return "تعذر التحقق من الرسالة أو خيار الحذف المحلي؛ لم يُضغط تأكيد الحذف";
  if(result.equals("chat_switch_pending"))return "جارٍ الانتقال من المحادثة الحالية إلى المطلوبة";
  if(result.equals("chat_switch_target_not_visible"))return "قائمة المحادثات ظاهرة؛ المحادثة المطلوبة غير ظاهرة";
  if(result.equals("chat_switch_list_unverified"))return "تعذر التحقق من الرجوع إلى قائمة المحادثات";
  if(result.equals("v4_chat_click_requested_not_verified"))return "طُلب فتح المحادثة؛ جارٍ التحقق من العنوان";
  if(result.equals("chat_header_unverified"))return "طُلب فتح المحادثة؛ تعذر التحقق من عنوانها";
  if(result.equals("navigation_back_requested_not_verified"))return "طُلب الرجوع؛ نتيجة الشاشة غير مؤكدة";
  if(result.equals("visible_chat_one_choice"))return "هل تقصد الاسم الظاهر؟ قل نعم أو صحح الاسم";
  if(result.equals("visible_chat_choices")||result.equals("visible_chat_choice_pending"))return "قل اسم المحادثة المقصودة";
  if(result.equals("visible_choice_selected_pending"))return "جارٍ فتح المحادثة المختارة";
  if(result.equals("app_already_foreground"))return "التطبيق مفتوح حالياً";
  if(result.startsWith("sequence_verified:"))return "اكتملت الخطوات المحلية وتم التحقق منها";
  if(result.startsWith("sequence_final_launch_unverified:"))return "اكتملت الخطوات المحلية؛ فتح التطبيق أو المؤقت غير مؤكد";
  if(result.startsWith("sequence_stopped_at:"))return "توقفت المهمة عند الخطوة "+result.split(":",3)[1]+"؛ راجع النتيجة";
  if(result.equals("sequence_invalid_not_executed"))return "الخطة غير صالحة؛ لم تُنفذ أي خطوة";
  if(result.matches("volume_verified_percent:[0-9]{1,3}"))return "تم التحقق من مستوى الصوت: "+result.substring(result.indexOf(':')+1)+"%";
  if(result.matches("volume_limited_percent:[0-9]{1,3}"))return "المستوى المتاح: "+result.substring(result.indexOf(':')+1)+"%";
  if(result.matches("media_volume_percent:[0-9]{1,3}"))return "مستوى الصوت: "+result.substring(result.indexOf(':')+1)+"%";
  if(result.matches("battery_percent:[0-9]{1,3};charging:(true|false)"))return "البطارية: "+result.substring(result.indexOf(':')+1,result.indexOf(';'))+"%"+(result.endsWith("true")?" — قيد الشحن":"");
  if(result.equals("visible_target_review_required"))return "اختر العنصر المطابق من اللوحة — الطلب محفوظ";
  if(result.equals("visible_target_click_requested_not_verified"))return "طُلب فتح العنصر؛ تحقق من الشاشة";
  if(result.equals("visible_target_not_found"))return "العنصر المطلوب غير ظاهر أو غير قابل للقراءة";
  if(result.equals("visible_target_scan_incomplete"))return "لم تكتمل قراءة عناصر الشاشة";
  if(result.equals("visible_target_ambiguous"))return "يوجد أكثر من عنصر مطابق";
  if(result.equals("visible_target_not_permitted"))return "هذا الإجراء غير مسموح في التنقّل";
  if(result.equals("visible_target_cancelled"))return "ألغى المستخدم فتح العنصر";
  if(result.equals("visible_target_review_expired"))return "انتهت مهلة تأكيد فتح العنصر";
  if(result.equals("typed_scroll_explicit_app_required"))return "حدد التطبيق: مثلاً افتح تلغرام ومرر لتحت";
  if(result.equals("navigation_scope_required")||result.equals("live_session_unavailable"))return "ابدأ جلسة Live نشطة";
  if(result.equals("global_navigation_disabled"))return "فعّل التنقّل العام مرة واحدة من الإعدادات";
  if(result.equals("accessibility_service_required"))return "فعّل خدمة Alnmaa Screen Lab في إمكانية الوصول";
  if(result.equals("foreground_app_excluded"))return "التطبيق مستثنى من التنقّل العام";
  if(result.equals("foreground_app_protected"))return "هذه الواجهة محمية";
  if(result.equals("foreground_app_unavailable"))return "افتح التطبيق المقصود على الشاشة";
  if(result.equals("draft_text_verified_not_sent"))return "تمت كتابة النص والتحقق منه؛ لم يُرسل";
  if(result.equals("draft_appended_verified_not_sent"))return "تمت إضافة النص إلى المسودة والتحقق منه؛ لم يُرسل";
  if(result.equals("draft_length_limit_preserved"))return "بلغ الحقل حد طول النص؛ تم الحفاظ على المسودة";
  if(result.equals("draft_text_requested_not_verified"))return "طُلبت كتابة النص؛ لم يتم التحقق منها أو إرساله";
  if(result.equals("fresh_utterance_required"))return "الأمر الصوتي غير مكتمل؛ لم يُنفذ";
  if(result.equals("chat_name_not_in_current_request"))return "لم أتأكد من المحادثة المقصودة؛ لم تُفتح";
  if(result.equals("draft_text_not_in_current_request"))return "النص المطلوب غير مؤكد؛ لم يُكتب";
  if(result.equals("compound_send_requires_complete_plan")||result.equals("compound_send_unconfirmed")||result.equals("compound_input_not_complete"))return "تعذر التحقق من أمر الكتابة والإرسال المتسلسل كاملاً؛ لم يُرسل";
  if(result.equals("compound_existing_draft_preserved"))return "المسودة الحالية غير فارغة؛ لم يُغيّر النص أو يُرسل تلقائياً";
  if(result.equals("chat_target_not_verified"))return "المحادثة المطلوبة غير مؤكدة؛ افتحها بالاسم الكامل قبل الكتابة أو الإرسال";
  if(result.equals("trial_chat_required"))return "افتح المحادثة التي تختارها في واتساب الأعمال أولاً؛ لم يتم الإرسال";
  if(result.equals("send_composer_cleared_not_delivery_verified"))return "اختفى نص المسودة بعد الضغط على الإرسال؛ الوصول غير مؤكد";
  if(result.equals("send_composer_unverified"))return "طُلب الإرسال؛ تعذر التحقق من حالة المسودة";
  if(result.equals("send_button_waiting"))return "بانتظار ظهور زر الإرسال";
  if(result.equals("attachment_picker_pending"))return "جارٍ فتح نافذة اختيار المرفق";
  if(result.equals("attachment_menu_requested_not_verified"))return "طُلب فتح قائمة المرفقات";
  if(result.equals("attachment_picker_requested_not_verified"))return "طُلب فتح نافذة اختيار المرفق";
  if(result.equals("attachment_selected_not_sent"))return "تحدد اسم المرفق؛ لم يُرسل";
  if(result.equals("attachment_send_pending"))return "اختير المرفق بأمر الإرسال؛ النتيجة غير مؤكدة";
  if(result.equals("attachment_returned_to_chat_unverified"))return "عاد التطبيق إلى المحادثة؛ تحقق من ظهور المرفق المرسل";
  if(result.equals("attachment_send_requested_not_verified"))return "طُلب إرسال المرفق؛ الوصول غير مؤكد";
  if(result.equals("attachment_preview_unverified"))return "تعذر التحقق من المرفق والمستلم في شاشة المعاينة؛ لم يُضغط زر إرسال المعاينة";
  if(result.equals("attachment_name_required"))return "اذكر اسم الملف الظاهر بدقة";
  if(result.equals("attachment_name_not_visible"))return "اسم المرفق غير ظاهر أو تغير؛ لم يُرسل";
  if(result.equals("attachment_name_ambiguous"))return "يوجد أكثر من تطابق أو تعذر فحص القائمة؛ حدد الاسم الكامل";
  if(result.equals("attachment_picker_required")||result.equals("attachment_picker_unverified"))return "نافذة اختيار المرفق غير مؤكدة";
  if(result.equals("attachment_control_unavailable"))return "تعذر العثور على زر المرفقات أو نوع الملف";
  if(result.equals("attachment_chat_unverified"))return "تعذر التحقق من المحادثة المقصودة";
  if(result.equals("attachment_menu_required"))return "افتح قائمة المرفقات أولاً";
  if(result.equals("attachment_already_active"))return "اختيار المرفق قيد التنفيذ";
  if(result.equals("attachment_cancelled"))return "أُلغي الاختيار المحلي للمرفق";
  if(result.equals("attachment_click_rejected")||result.equals("attachment_selection_changed"))return "تعذر تنفيذ اختيار المرفق؛ لم يُعد الضغط";
  if(result.equals("send_click_rejected"))return "زر الإرسال لم يقبل الضغط؛ لم يُعد التنفيذ";
  if(result.equals("send_existing_draft_preserved"))return "توجد مسودة سابقة؛ تم الحفاظ عليها دون إرسال";
  if(result.equals("send_text_or_recipient_unclear"))return "نص الرسالة أو المستلم غير واضح؛ لم يتم الإرسال";
  if(result.equals("send_requested_not_verified"))return "طُلب إرسال المسودة في واتساب؛ الوصول غير مؤكّد";
  if(result.equals("send_verified_draft_required")||result.equals("send_explicit_verified_draft_required"))return "يلزم أمر إرسال صريح ومسودة سبق التحقق منها في نفس المحادثة";
  if(result.equals("send_draft_changed")||result.equals("send_draft_unavailable"))return "تعذّر تأكيد نفس المسودة والمحادثة";
  if(result.equals("send_button_unavailable"))return "تعذّر الوصول إلى زر الإرسال";
  if(result.equals("navigation_menu_opening"))return "يجري البحث عن الرسائل المحفوظة في قائمة تلغرام";
  if(result.equals("draft_field_focus_required")||result.equals("draft_field_ambiguous"))return "اضغط على حقل الكتابة المقصود";
  if(result.equals("draft_hint_review_required"))return "تأكد أن حقل الرسالة فارغ — النص المطلوب محفوظ";
  if(result.equals("draft_review_cancelled"))return "ألغيت الكتابة؛ تم الحفاظ على النص الموجود";
  if(result.equals("draft_review_expired"))return "انتهت مهلة تأكيد الكتابة";
  if(result.equals("draft_field_nonempty"))return "تم الحفاظ على النص الموجود";
  if(result.equals("draft_field_protected"))return "حقل الكتابة محمي";
  if(result.equals("draft_field_changed"))return "تغيّر حقل الكتابة؛ لم يُكتب النص";
  if(result.equals("draft_field_scan_incomplete")||result.equals("draft_field_unavailable")||result.equals("draft_write_unavailable"))return "تعذر الوصول إلى حقل الكتابة";
  if(result.equals("invalid_draft"))return "النص فارغ أو يتجاوز الحد المسموح";
  if(result.equals("navigation_click_requested_not_verified"))return "طلب الضغط مقبول؛ تحقق من الشاشة";
  if(result.equals("v4_goal_app_launch_pending"))return "جارٍ التحقق من فتح التطبيق المطلوب";
  if(result.equals("v4_goal_pending"))return "جارٍ البحث عن الهدف في التطبيق الحالي";
  if(result.equals("v4_goal_verified"))return "تم التحقق من ظهور الصفحة المطلوبة";
  if(result.equals("v4_goal_cancelled"))return "توقفت المهمة";
  if(result.startsWith("v4_goal_stopped_"))return "توقفت المهمة؛ لم يُتحقق من الوصول للهدف";
  if(result.equals("v4_navigation_requested_not_verified"))return "طُلب الإجراء؛ جارٍ فحص الشاشة";
  if(result.equals("v4_navigation_layout_changed_not_verified"))return "تغيرت الشاشة بعد الإجراء؛ الهدف غير مؤكد";
  if(result.equals("v4_navigation_layout_unchanged_not_verified"))return "لم يُرصد تغير في بنية الشاشة؛ النتيجة غير مؤكدة";
  if(result.equals("v4_navigation_observation_unavailable"))return "طُلب الإجراء؛ تعذر فحص النتيجة";
  if(result.equals("navigation_scroll_requested_not_verified"))return "طلب التمرير مقبول؛ تحقق من الشاشة";
  if(result.equals("navigation_control_changed"))return "تغيّر العنصر أو تعذر التنفيذ";
  if(result.equals("button_not_found_or_requires_review"))return "الزر غير مطابق أو يحتاج مراجعة";
  if(result.equals("scroll_control_not_found"))return "لم يُعثر على عنصر قابل للتمرير";
  if(result.equals("scroll_control_ambiguous"))return "أكثر من عنصر قابل للتمرير";
  if(result.equals("app_not_eligible"))return "التطبيق غير مؤهل للتنقّل المباشر";
  if(result.equals("button_review_visible_not_clicked"))return "بانتظار تأكيد الضغط";
  if(result.equals("screen_lab_consent_required"))return "استخدم التنقّل العام في Live";
  if(result.equals("button_not_found"))return "لم يُعثر على زر مطابق";
  if(result.equals("selected_app_not_visible"))return "التطبيق المقصود غير ظاهر";
  if(result.equals("draft_launch_requested_not_sent"))return "طُلب فتح المسودة؛ لم تُرسل";
  if(result.equals("recipient_selection_required"))return "اختر المستلم — الطلب محفوظ";
  if(result.equals("recipient_selection_in_progress"))return "اختيار المستلم قيد التنفيذ؛ لا تعِد الطلب";
  if(result.equals("recipient_review_cancelled"))return "تم إلغاء الطلب المعلّق؛ المحادثة مستمرة";
  if(result.equals("no_pending_recipient_review"))return "لا يوجد طلب اختيار مستلم معلّق";
  if(result.equals("another_task_waiting_for_review"))return "توجد مهمة أخرى بانتظار الاختيار";
  if(result.equals("contact_selection_cancelled"))return "أُلغي اختيار المستلم؛ لم تُرسل رسالة";
  if(result.equals("contact_selection_expired"))return "انتهت مهلة اختيار المستلم";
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
