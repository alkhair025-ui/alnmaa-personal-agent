package com.alnmaa.agent;
import java.util.Locale;
import java.util.Set;
import com.alnmaa.agent.v3.V3TaskPlan;
/** The model supplies semantics, but literal recipient/text evidence must
 * come from the current user turn, never model memory or a tool receipt. */
final class V3RequestEvidence {
 private static String tokens(String raw){
  return V3ChatIdentity.key(raw).toLowerCase(Locale.ROOT)
   .replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").replaceAll("\\s+"," ").trim();
 }
 static boolean meaningful(String text){
  String t=tokens(NamaAddress.command(text));
  return t.codePoints().anyMatch(Character::isLetter);
 }
 static boolean literal(String text,String value){
  String t=tokens(NamaAddress.command(text)),v=tokens(value);
  return !v.isEmpty()&&(" "+t+" ").contains(" "+v+" ");
 }
 private static boolean historicalReopen(String text){
  String t=tokens(NamaAddress.command(text)).replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي');
  return t.matches(".*(?:افتح|ارجع|رجعني|فوت|ادخل|روح|طلعني|reopen|open|return|go back).*")&&
   t.matches(".*(?:نفس المحادثه|المحادثه السابقه|المحادثه اللي قبل|اخر محادثه|نفس الشات|الشات السابق|previous chat|last chat|same chat).*");
 }
 static boolean named(String text,String target,String lastVerified){
  if(!meaningful(text)||target==null||target.trim().isEmpty())return false;
  if(literal(text,target))return true;
  return V3ChatIdentity.exact(lastVerified,target)&&historicalReopen(text);
 }
 /** Detect clearly requested additional send outside quoted dictation.
  * Do not silently downgrade such a compound into a write-only plan. */
 static boolean compoundSend(String raw){
  if(raw==null)return false;
  String t=raw.replaceAll("\"[^\"]*\"|«[^»]*»|“[^”]*”"," ");
  t=tokens(t).replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي');
  return t.matches(".*(?:^| )(?:اكتب|اكتبلي|اكتبله|اكتب لها|ضيف|اضف|write|type|append)(?: |$).*")&&
   t.matches(".*(?:^| )(?:وابعثها|وابعتها|وابعتا|وارسلها|وارسله|وبعتها|وابعته|وبعدين ابعتها|وبعدين ارسلها|ثم ارسلها|واضغط على زر الارسال|واضغط علي زر الارسال|and send it|then send it)(?: |$).*");
 }
 static String spokenQuery(String text,V3TaskPlan plan,String lastVerified){
  if(plan==null||plan.steps().size()!=1||!"open_chat".equals(plan.steps().get(0).action())||historicalReopen(text))return "";
  return V3SpokenChat.requested(text);
 }
 static String planFailure(String text,V3TaskPlan plan,String lastVerified){
  if(plan==null)return "";
  if(!meaningful(text))return "fresh_utterance_required";
  if(compoundSend(text)&&!V3CompoundSend.hasSend(plan))return "compound_send_requires_complete_plan";
  if(V3CompoundSend.hasSend(plan)&&!V3CompoundSend.allowed(text,plan))return "compound_send_unconfirmed";
  for(V3TaskPlan.Step step:plan.steps()){
   if("open_chat".equals(step.action())){
    String spoken=spokenQuery(text,plan,lastVerified);
    if(spoken.isEmpty()){
     String command=tokens(NamaAddress.command(text)).replace('أ','ا').replace('إ','ا');
     if(plan.steps().size()==1&&(V3SpokenChat.compatible(NamaAddress.command(text),step.value())||command.matches("^(?:لا|ما|مو|dont|do not|never) (?:تفتح|تدخل|افتح|ادخل|تروح|open|go).*")))return "chat_name_not_in_current_request";
     if(!named(text,step.value(),lastVerified))return "chat_name_not_in_current_request";
    }else if(!V3SpokenChat.compatible(spoken,step.value()))return "chat_name_not_in_current_request";
   }
   if(Set.of("write","append").contains(step.action())&&!literal(text,step.value()))return "draft_text_not_in_current_request";
  }
  return "";
 }
}
