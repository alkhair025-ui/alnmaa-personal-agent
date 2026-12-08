package com.alnmaa.agent;

import android.content.Context;
import android.os.Handler;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.*;

/** Experimental model suggestion service, not an executor. Uses the existing
 * authenticated worker origin, no redirects and no credentials in reports.
 * The worker must advertise this specific protocol before a goal is sent. */
final class V4GoalChoiceClient {
 private static final String BASE="https://alnmaa-agent-ai.alkhair025.workers.dev";
 private static final OkHttpClient HTTP=new OkHttpClient.Builder()
  .connectTimeout(4,TimeUnit.SECONDS).readTimeout(7,TimeUnit.SECONDS).callTimeout(8,TimeUnit.SECONDS)
  .followRedirects(false).followSslRedirects(false).build();
 interface Result {void done(V4GoalRunner.Choice choice);}
 private final Handler main;
 private final String goal;
 private final V4GoalOptions.Offer offer;
 private final Result result;
 private final String token;
 private volatile boolean cancelled;
 private volatile Call call;
 V4GoalChoiceClient(Context c,Handler main,String goal,V4GoalOptions.Offer offer,Result result){
  this.main=main;this.goal=goal;this.offer=offer;this.result=result;
  String saved=AgentSecrets.load(c);token=saved.isEmpty()?MainActivity.agentToken:saved;
 }
 void start(){
  if(token==null||token.length()<32||goal==null||goal.length()>120||offer==null||offer.size()<2){complete(null);return;}
  enqueue(new Request.Builder().url(BASE).get().build(),true);
 }
 private static JSONObject bounded(Response r)throws IOException,JSONException{
  if(!r.isSuccessful()||r.body()==null||r.body().source().request(8193))return null;
  return new JSONObject(r.body().source().readUtf8());
 }
 private void enqueue(Request request,boolean capability){
  if(cancelled)return;
  Call next=HTTP.newCall(request);call=next;
  if(cancelled){next.cancel();return;}
  next.enqueue(new Callback(){
   public void onFailure(Call c,IOException e){complete(null);}
   public void onResponse(Call c,Response response){
    try(Response r=response){
     if(cancelled)return;
     JSONObject obj=bounded(r);
     if(capability){
      if(obj==null||obj.optInt("v4_goal_choice",0)!=1){complete(offer.legacyFallback());return;}
      JSONArray options=new JSONArray();
      for(int i=1;i<=offer.size();i++)options.put(new JSONObject().put("id",i).put("kind",offer.kind(i)));
      JSONObject body=new JSONObject().put("offer",offer.id).put("goal",goal).put("options",options);
      Request req=new Request.Builder().url(BASE+"/v4-goal-choice").header("Authorization","Bearer "+token)
       .post(RequestBody.create(body.toString(),MediaType.get("application/json"))).build();
      enqueue(req,false);return;
     }
     Object number=obj==null?null:obj.opt("choice"),id=obj==null?null:obj.opt("offer");
     if(obj==null||obj.length()!=2||!(id instanceof String)||!(number instanceof Integer)){complete(null);return;}
     complete(offer.select((String)id,(Integer)number));
    }catch(Exception ignored){complete(null);}
   }
  });
 }
 private void complete(V4GoalRunner.Choice value){main.post(()->{if(!cancelled){cancelled=true;result.done(value);}});}
 void cancel(){cancelled=true;Call c=call;if(c!=null)c.cancel();}
}
