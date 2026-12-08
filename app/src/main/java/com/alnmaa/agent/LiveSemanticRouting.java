package com.alnmaa.agent;
import java.util.Arrays;
/** Gemini interprets ordinary intents; sensitive actions and canonical arguments remain locally guarded. */
final class LiveSemanticRouting {
 static boolean localGuarded(LiveFastCommand.Kind kind){
  return kind==LiveFastCommand.Kind.DELETE_MESSAGE||LiveFastCommand.attachment(kind);
 }
 static boolean semanticNavigationTool(String name){
  return Arrays.asList("open_app","open_contact","open_contacts","live_navigate","propose_screen_button","live_write_draft","run_whatsapp_steps","submit_phone_task_v3","prepare_attachment").contains(name);
 }
 static boolean politeActionQuestion(String raw){
  String n=LiveFastCommand.commandNorm(raw);
  return n.matches("^(?:هل )?(?:فيك|فيني اطلب منك|بامكانك|بتقدر|بتقدري|تقدر|تقدري|تستطيع|تستطيعي|يمكنك|يمكنكي|ممكن|could you|can you|would you)(?: .*|$)");
 }
 static boolean canonicalTab(String value){
  return Arrays.asList("chats","updates","calls","tools").contains(value);
 }
}
