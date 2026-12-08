import test from "node:test";
import assert from "node:assert/strict";
import {readFile} from "node:fs/promises";
const source=await readFile(new URL("./worker.js",import.meta.url),"utf8");
const {default:worker}=await import("data:text/javascript;base64,"+Buffer.from(source).toString("base64"));
const token="x".repeat(32),keys=[..."0123456789.+-*/=C"];
function request(body,auth=token){return new Request("https://test.invalid/calculator-plan",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify(body)});}
function env(plan){geminiPlan=plan;return {AGENT_TOKEN:token,GEMINI_API_KEY:"test-key-not-real",AI:{run:async()=>({response:JSON.stringify(plan)})}};}
test("valid plan",async()=>{const r=await worker.fetch(request({command:"احسب 25 ضرب 14",keys}),env({action:"calculate",expression:"25*14"}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"calculate",expression:"25*14"});});
test("unauthenticated",async()=>{assert.equal((await worker.fetch(request({command:"test",keys},"wrong"),env({}))).status,401);});
test("reject arbitrary input keys",async()=>{assert.equal((await worker.fetch(request({command:"test",keys:[...keys,"send"]}),env({}))).status,400);});
test("reject arbitrary model output",async()=>{assert.equal((await worker.fetch(request({command:"test",keys}),env({action:"calculate",expression:"launch()"}))).status,502);});
test("reject unavailable key",async()=>{assert.equal((await worker.fetch(request({command:"test",keys:keys.filter(k=>k!=="*")}),env({action:"calculate",expression:"2*3"}))).status,502);});
test("unsupported task",async()=>{const r=await worker.fetch(request({command:"publish",keys}),env({action:"unsupported"}));assert.deepEqual(await r.json(),{action:"unsupported"});});


const originalFetch=globalThis.fetch;
var geminiPlan;
var liveResponse={name:"auth_tokens/mock-token-123456"};
var liveStatus=200,liveCalls=0,liveSetup;
test.before(()=>{globalThis.fetch=async(url,options)=>{
  if(String(url)==="https://generativelanguage.googleapis.com/v1beta/auth_tokens"){
    liveCalls++;assert.equal(options.headers["x-goog-api-key"],"test-key-not-real");
    assert.equal(options.method,"POST");assert.equal(options.redirect,"manual");
    liveSetup=JSON.parse(options.body);return Response.json(liveResponse,{status:liveStatus});
  }
  assert.match(String(url),/^https:\/\/generativelanguage\.googleapis\.com\/v1beta\/models\//);
  assert.equal(options.headers["x-goog-api-key"],"test-key-not-real");
  const body=JSON.parse(options.body);assert.equal(body.generationConfig.responseMimeType,"application/json");
  return Response.json({candidates:[{finishReason:"STOP",content:{parts:[{text:JSON.stringify(geminiPlan)}]}}]});
};});
test.after(()=>{globalThis.fetch=originalFetch;});
function interpretRequest(command,auth=token){return new Request("https://test.invalid/interpret",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify({command,now:"2026-12-06T12:00:00",zone:"Asia/Damascus"})});}
test("natural-language app intent",async()=>{const r=await worker.fetch(interpretRequest("خليني فوت عالحاسبة"),env({action:"open_app",app:"الحاسبة"}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"open_app",app:"الحاسبة"});});
test("timer intent",async()=>{const r=await worker.fetch(interpretRequest("Start a five minute timer"),env({action:"set_timer",seconds:300}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"set_timer",seconds:300});});
test("reject arbitrary Android intents",async()=>{const r=await worker.fetch(interpretRequest("run code"),env({action:"execute_intent",uri:"intent://"}));assert.equal(r.status,200);const p=await r.json();assert.equal(p.action,"unsupported");assert.match(p.message,/PLAN_SCHEMA/);});
test("reject invalid timer",async()=>{const r=await worker.fetch(interpretRequest("timer"),env({action:"set_timer",seconds:-1}));assert.equal((await r.json()).action,"unsupported");});
test("reject invalid alarm",async()=>{const r=await worker.fetch(interpretRequest("alarm"),env({action:"set_alarm",date:"2026-12-07",hour:99,minute:0}));assert.equal((await r.json()).action,"unsupported");});
test("SMS composition never auto-sends",async()=>{const r=await worker.fetch(interpretRequest("ابعت رسالة لمحمد قول له مرحبا"),env({action:"compose_sms",recipient:"محمد",text:"مرحبا",auto_send:true}));assert.deepEqual(await r.json(),{action:"compose_sms",recipient:"محمد",text:"مرحبا"});});
test("unsupported operation stays unsupported",async()=>{const r=await worker.fetch(interpretRequest("control another app"),env({action:"unsupported",message:"Not available"}));assert.deepEqual(await r.json(),{action:"unsupported",message:"Not available"});});
test("semantic endpoint requires auth",async()=>{assert.equal((await worker.fetch(interpretRequest("open calculator","bad"),env({action:"open_app",app:"Calculator"}))).status,401);});

test("Gemini secret is required",async()=>{const r=await worker.fetch(interpretRequest("open calculator"),{AGENT_TOKEN:token});assert.equal(r.status,503);});


function v2(command,recent_app=""){return new Request("https://test.invalid/interpret",{method:"POST",headers:{Authorization:"Bearer "+token},body:JSON.stringify({command,now:"2026-12-06T12:00:00",zone:"Asia/Damascus",plan_version:2,recent_app})});}
const steps=[{action:"set_timer",seconds:300},{action:"open_app",app:"WhatsApp"}];
test("v2 validates an ordered two-step plan",async()=>{const r=await worker.fetch(v2("Set a five minute timer then open WhatsApp"),env({action:"sequence",steps}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"sequence",steps});});
test("legacy client rejects sequences",async()=>{const r=await worker.fetch(interpretRequest("two actions"),env({action:"sequence",steps}));assert.equal((await r.json()).action,"unsupported");});
test("reject more than three steps",async()=>{const r=await worker.fetch(v2("multiple commands"),env({action:"sequence",steps:[...steps,...steps]}));assert.equal((await r.json()).action,"unsupported");});
test("reject nested sequences",async()=>{const r=await worker.fetch(v2("multiple commands"),env({action:"sequence",steps:[steps[0],{action:"sequence",steps}]}));assert.equal((await r.json()).action,"unsupported");});
test("reject whole sequence containing an unknown action",async()=>{const r=await worker.fetch(v2("multiple commands"),env({action:"sequence",steps:[steps[0],{action:"execute_intent",uri:"intent://"}]}));assert.equal((await r.json()).action,"unsupported");});
test("reject sequence containing clarification",async()=>{const r=await worker.fetch(v2("multiple commands"),env({action:"sequence",steps:[steps[0],{action:"clarify",message:"Which recipient?"}]}));assert.equal((await r.json()).action,"unsupported");});
test("WhatsApp draft removes automatic send fields",async()=>{const r=await worker.fetch(v2("ابعت لمحمد مرحبا","WhatsApp"),env({action:"compose_whatsapp",recipient:"محمد",text:"مرحبا",auto_send:true}));assert.deepEqual(await r.json(),{action:"compose_whatsapp",recipient:"محمد",text:"مرحبا"});});
test("legacy client rejects WhatsApp draft action",async()=>{const r=await worker.fetch(interpretRequest("send WhatsApp"),env({action:"compose_whatsapp",recipient:"محمد",text:"مرحبا"}));assert.equal((await r.json()).action,"unsupported");});
test("reject WhatsApp draft missing recipient",async()=>{const r=await worker.fetch(v2("send WhatsApp"),env({action:"compose_whatsapp",text:"مرحبا"}));assert.equal((await r.json()).action,"unsupported");});

function v3(command,clarifications=[]){return new Request("https://test.invalid/interpret",{method:"POST",headers:{Authorization:"Bearer "+token},body:JSON.stringify({command,now:"2026-12-06T12:00:00",zone:"Asia/Damascus",plan_version:3,clarifications})});}
test("v3 validates six ordered steps",async()=>{const list=[...steps,...steps,...steps];const r=await worker.fetch(v3("six commands"),env({action:"sequence",steps:list}));assert.deepEqual(await r.json(),{action:"sequence",steps:list});});
test("v3 rejects seven steps",async()=>{const r=await worker.fetch(v3("seven commands"),env({action:"sequence",steps:[...steps,...steps,...steps,steps[0]]}));assert.equal((await r.json()).action,"unsupported");});
test("v3 allows conversational response without execution",async()=>{const r=await worker.fetch(v3("hello"),env({action:"reply",message:"أهلاً",action_to_execute:"dial"}));assert.deepEqual(await r.json(),{action:"reply",message:"أهلاً"});});
test("v2 rejects reply action",async()=>{const r=await worker.fetch(v2("hello"),env({action:"reply",message:"hi"}));assert.equal((await r.json()).action,"unsupported");});
test("v3 sequence cannot contain conversational replies",async()=>{const r=await worker.fetch(v3("multiple commands"),env({action:"sequence",steps:[steps[0],{action:"reply",message:"hi"}]}));assert.equal((await r.json()).action,"unsupported");});
test("v3 limits reply size",async()=>{const r=await worker.fetch(v3("hello"),env({action:"reply",message:"x".repeat(1001)}));assert.equal((await r.json()).action,"unsupported");});
test("v3 supports clarification follow-up",async()=>{const history=[{command:"ابعت رسالة لمحمد",question:"شو نص الرسالة؟"}];const r=await worker.fetch(v3("مرحبا",history),env({action:"compose_whatsapp",recipient:"محمد",text:"مرحبا"}));assert.deepEqual(await r.json(),{action:"compose_whatsapp",recipient:"محمد",text:"مرحبا"});});

const navigationControls=[{id:1,label:"Home"},{id:2,label:"Search"}];
function screenRequest(command,controls=navigationControls,auth=token){return new Request("https://test.invalid/screen-plan",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify({command,controls})});}
test("screen navigation accepts a visible control ID only",async()=>{const r=await worker.fetch(screenRequest("افتح البحث"),env({action:"click",id:2,extra:"ignored"}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"click",id:2});});
test("screen navigation rejects invented ID",async()=>{const r=await worker.fetch(screenRequest("open search"),env({action:"click",id:99}));assert.equal((await r.json()).action,"unsupported");});
test("screen navigation rejects arbitrary actions",async()=>{const r=await worker.fetch(screenRequest("type"),env({action:"type",text:"hello"}));assert.equal((await r.json()).action,"unsupported");});
test("screen navigation rejects nonintegral ID",async()=>{const r=await worker.fetch(screenRequest("open search"),env({action:"click",id:1.5}));assert.equal((await r.json()).action,"unsupported");});
test("screen navigation rejects nonsequential control IDs",async()=>{const r=await worker.fetch(screenRequest("open search",[{id:3,label:"Search"}]),env({action:"click",id:3}));assert.equal(r.status,400);});
test("screen navigation rejects too many controls",async()=>{const r=await worker.fetch(screenRequest("search",Array.from({length:33},(_,i)=>({id:i+1,label:"Button"}))),env({action:"click",id:1}));assert.equal(r.status,400);});
test("screen navigation requires authentication",async()=>{const r=await worker.fetch(screenRequest("search",navigationControls,"wrong"),env({action:"click",id:1}));assert.equal(r.status,401);});
test("screen navigation can ask for clarification",async()=>{const r=await worker.fetch(screenRequest("open it"),env({action:"clarify",message:"Which one?"}));assert.deepEqual(await r.json(),{action:"clarify",message:"Which one?"});});

function liveRequest(body={},auth=token){return new Request("https://test.invalid/live-token",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify(body)});}
test("Live tokens require authentication",async()=>{const n=liveCalls;assert.equal((await worker.fetch(liveRequest({},"bad"),env({}))).status,401);assert.equal(liveCalls,n);});
test("Live tokens reject caller-controlled settings",async()=>{const n=liveCalls;assert.equal((await worker.fetch(liveRequest({model:"different"}),env({}))).status,400);assert.equal(liveCalls,n);});
test("Live token constrained to audio and single use",async()=>{const r=await worker.fetch(liveRequest(),env({}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{token:"auth_tokens/mock-token-123456",model:"gemini-4-live",expires_in_seconds:1800});assert.equal(liveSetup.uses,1);assert.equal(liveSetup.bidiGenerateContentSetup.model,"models/gemini-4-live");assert.deepEqual(liveSetup.bidiGenerateContentSetup.generationConfig.responseModalities,["AUDIO"]);assert.equal(liveSetup.fieldMask,"model,generationConfig");assert.equal(liveSetup.bidiGenerateContentSetup.sessionResumption,undefined);assert.ok(Date.parse(liveSetup.expireTime)>Date.parse(liveSetup.newSessionExpireTime));assert.equal(r.headers.get("Cache-Control"),"no-store");});
test("Live token failure does not expose provider body",async()=>{liveStatus=403;liveResponse={error:"private-provider-details"};try{const r=await worker.fetch(liveRequest(),env({}));assert.equal(r.status,502);assert.deepEqual(await r.json(),{error:"Live token unavailable",code:"GOOGLE_HTTP",upstream_status:403,upstream_reason:""});}finally{liveStatus=200;liveResponse={name:"auth_tokens/mock-token-123456"};}});
test("Live token rejects malformed credential",async()=>{liveResponse={name:"invalid"};try{assert.equal((await worker.fetch(liveRequest(),env({}))).status,502);}finally{liveResponse={name:"auth_tokens/mock-token-123456"};}});

test("Live token safe upstream reason",async()=>{liveStatus=400;liveResponse={error:{status:"INVALID_ARGUMENT",message:"private detail"}};try{const r=await worker.fetch(liveRequest(),env({}));assert.equal(r.status,502);assert.deepEqual(await r.json(),{error:"Live token unavailable",code:"GOOGLE_HTTP",upstream_status:400,upstream_reason:"INVALID_ARGUMENT"});}finally{liveStatus=200;liveResponse={name:"auth_tokens/mock-token-123456"};}});

const goalOffer="12345678-1234-1234-1234-123456789abc";
const goalOptions=[{id:1,kind:"open_menu"},{id:2,kind:"scroll_down"}];
function goalRequest(body={offer:goalOffer,goal:"الأقسام",options:goalOptions},auth=token){
 return new Request("https://test.invalid/v4-goal-choice",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify(body)});
}
test("V4 goal planner selects an offered abstract option",async()=>{
 const r=await worker.fetch(goalRequest(),env({choice:1}));
 assert.equal(r.status,200);assert.deepEqual(await r.json(),{offer:goalOffer,choice:1});
});
test("V4 goal planner can stop without an action",async()=>{
 const r=await worker.fetch(goalRequest(),env({choice:0}));assert.deepEqual(await r.json(),{offer:goalOffer,choice:0});
});
test("V4 goal planner rejects unknown actions and arbitrary UI data",async()=>{
 for(const options of [[{id:1,kind:"send"},{id:2,kind:"scroll_down"}],[{id:1,kind:"open_menu",label:"private label"},{id:2,kind:"scroll_down"}],[{id:1,kind:"open_menu"},{id:2,kind:"open_menu"}]]){
  const r=await worker.fetch(goalRequest({offer:goalOffer,goal:"target",options}),env({choice:1}));assert.equal(r.status,400);
 }
});
test("V4 goal planner rejects invented IDs and extra model output",async()=>{
 for(const plan of [{choice:99},{choice:1,action:"send"},{choice:"1"}])assert.equal((await worker.fetch(goalRequest(),env(plan))).status,502);
});
test("V4 goal planner requires existing worker authentication",async()=>{
 assert.equal((await worker.fetch(goalRequest(undefined,"wrong"),env({choice:1}))).status,401);
});
