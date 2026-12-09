package com.alnmaa.agent.v3;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Gemini Live wire adapter. Only the first runtime adapter's supported actions are advertised. */
public final class V3LiveProtocol {
 private V3LiveProtocol(){}
 public static JSONObject declaration() throws JSONException {
  JSONArray actions=new JSONArray();
  for(String action:java.util.Arrays.asList("open_app","open_chat","tab","write","append","back","send_current"))actions.put(action);
  JSONObject item=new JSONObject().put("type","OBJECT").put("properties",new JSONObject()
    .put("action",new JSONObject().put("type","STRING").put("enum",actions))
    .put("value",new JSONObject().put("type","STRING").put("description","Literal app/chat name or new dictated text; tab chats/updates/calls/tools; empty for back or send_current.")))
    .put("required",new JSONArray().put("action").put("value"));
  return new JSONObject().put("name",V3TaskPlan.TOOL_NAME)
    .put("description","Use for a single installed authorized app launch, or 1 to 8 ordered steps exclusively in current-account WhatsApp Personal or Business. For other apps, use live_navigate or another existing supported standalone tool; do not submit open_chat, tab, write, append or back in a V3 plan outside WhatsApp. Business alone supports drafting and verified send. Use the actual current account or an explicitly requested open_app first; never mix account histories. For follow-up actions consult the current execution context; do not guess an app. Open chat by literal name; write and append preserve the draft; back exits a chat to its own account chat list; Personal tabs are chats/updates/calls only. For an explicit compound request in Business, order write, send_current (empty value), optional tab/back; optionally a preceding explicitly named open_chat. One send only, initially empty composer, current utterance and local verification required. Standalone Send uses send_current_draft. No delete, guessed targets or automatic retry.")
    .put("parameters",new JSONObject().put("type","OBJECT").put("properties",new JSONObject().put("steps",new JSONObject().put("type","ARRAY").put("items",item)))
      .put("required",new JSONArray().put("steps")));
 }
 public static V3TaskPlan decode(JSONObject call) {
  if(call==null||!V3TaskPlan.TOOL_NAME.equals(call.optString("name")))return null;
  JSONObject args=call.optJSONObject("args");
  if(args==null||args.length()!=1)return null;
  JSONArray a=args.optJSONArray("steps");
  if(a==null||a.length()<1||a.length()>V3TaskPlan.MAX_STEPS)return null;
  List<V3TaskPlan.Step> steps=new ArrayList<>();
  for(int i=0;i<a.length();i++){
   JSONObject row=a.optJSONObject(i);
   if(row==null||row.length()!=2||!(row.opt("action") instanceof String)||!(row.opt("value") instanceof String))return null;
   steps.add(new V3TaskPlan.Step(row.optString("action"),row.optString("value")));
  }
  try{return new V3TaskPlan(steps);}catch(IllegalArgumentException ex){return null;}
 }
 public static JSONObject response(V3TaskEngine.Receipt receipt,JSONObject verifiedContext)throws JSONException{
  JSONObject payload=new JSONObject().put("state",receipt.state().name()).put("verified_steps",receipt.verifiedSteps())
   .put("total_steps",receipt.totalSteps()).put("code",receipt.code()).put("silent_action",true);
  if(verifiedContext!=null)payload.put("execution_context",verifiedContext);
  return new JSONObject().put("id",receipt.taskId()).put("name",V3TaskPlan.TOOL_NAME).put("response",payload);
 }
}
