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
test.before(()=>{globalThis.fetch=async(url,options)=>{
  assert.match(String(url),/^https:\/\/generativelanguage\.googleapis\.com\/v1beta\/models\//);
  assert.equal(options.headers["x-goog-api-key"],"test-key-not-real");
  const body=JSON.parse(options.body);assert.equal(body.generationConfig.responseMimeType,"application/json");
  return Response.json({candidates:[{finishReason:"STOP",content:{parts:[{text:JSON.stringify(geminiPlan)}]}}]});
};});
test.after(()=>{globalThis.fetch=originalFetch;});
function interpretRequest(command,auth=token){return new Request("https://test.invalid/interpret",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify({command,now:"2026-12-06T12:00:00",zone:"Asia/Damascus"})});}
test("natural-language app intent",async()=>{const r=await worker.fetch(interpretRequest("خليني فوت عالحاسبة"),env({action:"open_app",app:"الحاسبة"}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"open_app",app:"الحاسبة"});});
test("timer intent",async()=>{const r=await worker.fetch(interpretRequest("Start a five minute timer"),env({action:"set_timer",seconds:300}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"set_timer",seconds:300});});
test("reject arbitrary Android intents",async()=>{const r=await worker.fetch(interpretRequest("run code"),env({action:"execute_intent",uri:"intent://"}));assert.equal(r.status,502);});
test("reject invalid timer",async()=>{assert.equal((await worker.fetch(interpretRequest("timer"),env({action:"set_timer",seconds:-1}))).status,502);});
test("reject invalid alarm",async()=>{assert.equal((await worker.fetch(interpretRequest("alarm"),env({action:"set_alarm",date:"2026-12-07",hour:99,minute:0}))).status,502);});
test("SMS composition never auto-sends",async()=>{const r=await worker.fetch(interpretRequest("ابعت رسالة لمحمد قول له مرحبا"),env({action:"compose_sms",recipient:"محمد",text:"مرحبا",auto_send:true}));assert.deepEqual(await r.json(),{action:"compose_sms",recipient:"محمد",text:"مرحبا"});});
test("unsupported operation stays unsupported",async()=>{const r=await worker.fetch(interpretRequest("control another app"),env({action:"unsupported",message:"Not available"}));assert.deepEqual(await r.json(),{action:"unsupported",message:"Not available"});});
test("semantic endpoint requires auth",async()=>{assert.equal((await worker.fetch(interpretRequest("open calculator","bad"),env({action:"open_app",app:"Calculator"}))).status,401);});

test("Gemini secret is required",async()=>{const r=await worker.fetch(interpretRequest("open calculator"),{AGENT_TOKEN:token});assert.equal(r.status,503);});
