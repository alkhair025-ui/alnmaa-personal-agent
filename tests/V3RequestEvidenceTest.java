package com.alnmaa.agent;
import java.util.List;
import com.alnmaa.agent.v3.V3TaskPlan;
public final class V3RequestEvidenceTest {
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 static V3TaskPlan plan(String a,String v){return new V3TaskPlan(List.of(new V3TaskPlan.Step(a,v)));}
 public static void main(String[] args){
  check(!V3RequestEvidence.meaningful("980"),"truncated numeric utterance");
  check(!V3RequestEvidence.meaningful("يا نما"),"name alone no command");
  check(!V3RequestEvidence.named("يا نما، افتح أحمد","نما",""),"address is not recipient evidence");
  check(V3RequestEvidence.named("يا نما، افتح محادثة نما","نما",""),"explicitly named recipient remains available");
  check(!V3RequestEvidence.named("980","رقم سوري 1980",""),"never infer missing digits and name");
  check(V3RequestEvidence.named("افتح لي المحادثة رقم سوري ١٩٨٠.","رقم سوري 1980",""),"full literal name");
  check(!V3RequestEvidence.named("افتح رقم سوري 19801","رقم سوري 1980",""),"no substring digits");
  check(V3RequestEvidence.named("ارجع لنفس المحادثة","رقمي سيريتل","رقمي سيريتل"),"explicit historical reference");
  check(!V3RequestEvidence.named("اكتب مرحبا","رقمي سيريتل","رقمي سيريتل"),"no implicit reopening");
  check(V3RequestEvidence.planFailure("980",plan("open_chat","رقم سوري 1980"),"").equals("fresh_utterance_required"),"fragment");
  check(V3RequestEvidence.planFailure("افتح أحمد",plan("open_chat","سامر"),"").equals("chat_name_not_in_current_request"),"invented recipient");
  check(V3RequestEvidence.planFailure("افتح لي محادثة ميديكال.",plan("open_chat","Medical"),"").isEmpty(),"spoken alias allowed for visible validation");
  check(V3RequestEvidence.planFailure("افتح رقم سوري 1980",plan("open_chat","رقم سوري"),"").equals("chat_name_not_in_current_request"),"no shortened target");
  check(V3RequestEvidence.planFailure("Medical",plan("open_chat","Medical"),"").equals("chat_name_not_in_current_request"),"bare name not explicit");
  check(V3RequestEvidence.planFailure("محادثة رقمي سيريتل شايفها؟",plan("open_chat","رقمي سيريتل"),"").equals("chat_name_not_in_current_request"),"visibility question does not click");
  check(V3RequestEvidence.planFailure("لا تفتح Medical",plan("open_chat","Medical"),"").equals("chat_name_not_in_current_request"),"negated open rejected");
  check(V3RequestEvidence.planFailure("اكتب مرحبا شلونك",plan("write","مرحبا شلونك."),"").isEmpty(),"dictation punctuation");
  check(V3RequestEvidence.planFailure("اكتب مرحبا",plan("write","مرحبا بك أحمد"),"").equals("draft_text_not_in_current_request"),"invented dictation");
  check(V3RequestEvidence.planFailure("يعني اكتب \"مرحبا شلونك\" وابعثها. انتقل للمكالمات طيب.",plan("write","مرحبا شلونك"),"").equals("compound_send_requires_complete_plan"),"no silent downgrade");
  check(!V3RequestEvidence.compoundSend("اكتب \"وابعثها\""),"quoted dictation is not send");
  check(V3RequestEvidence.planFailure("اكتب مرحبا شلونك وابعثها",new V3TaskPlan(List.of(new V3TaskPlan.Step("write","مرحبا شلونك"),new V3TaskPlan.Step("send_current",""))),"").isEmpty(),"authorized ordered send");
  check(V3RequestEvidence.planFailure("دخل على رقمي سيريتيل.",plan("open_chat","رقمي سيريتيل"),"").isEmpty(),"device report exact command");
  check(V3RequestEvidence.planFailure("طيب، ادخل على رقم سريتيل 1980.",plan("open_chat","رقم سريتيل 1980"),"").isEmpty(),"comma does not reject exact target");
  check(V3RequestEvidence.planFailure("طيب، ادخل على رقم سريتيل 1980.",plan("open_chat","رقم سريتيل 1981"),"").equals("chat_name_not_in_current_request"),"digits still exact");
  check(V3RequestEvidence.planFailure("ادخل على رقم سيريتيل 1980.",plan("open_chat","رقم سوري 1980"),"").equals("chat_name_not_in_current_request"),"wrong model recipient stays rejected");
  check(V3RequestEvidence.planFailure("طيب، لا تدخل على Medical",plan("open_chat","Medical"),"").equals("chat_name_not_in_current_request"),"no negative authorization");
  V3StaleToolGuard g=new V3StaleToolGuard();
  for(int i=0;i<3;i++)check(g.rejectedBatch(1000+i*1000)<0,"allow transcript lag before recovery");
  long ticket=g.rejectedBatch(4000);check(ticket>=0,"four stale batches");
  g.freshInput();check(!g.recover(ticket,4100),"new input cancels stale recovery");
  for(int i=0;i<3;i++)g.rejectedBatch(5000+i*1000);
  ticket=g.rejectedBatch(8000);check(g.recover(ticket,8500),"bounded recovery");
  check(!g.recover(ticket,8600),"never replay recovery");
  for(int i=0;i<4;i++)check(g.rejectedBatch(9000+i*1000)<0,"cooldown");
  check(g.recoveries()==1,"diagnostic count");
  System.out.println("V3RequestEvidenceTest passed");
 }
}
