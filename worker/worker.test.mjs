import test from "node:test";
import assert from "node:assert/strict";
import {readFile} from "node:fs/promises";
const source=await readFile(new URL("./worker.js",import.meta.url),"utf8");
const {default:worker}=await import("data:text/javascript;base64,"+Buffer.from(source).toString("base64"));
const token="x".repeat(32),keys=[..."0123456789.+-*/=C"];
function request(body,auth=token){return new Request("https://test.invalid/calculator-plan",{method:"POST",headers:{Authorization:"Bearer "+auth},body:JSON.stringify(body)});}
function env(plan){return {AGENT_TOKEN:token,AI:{run:async()=>({response:JSON.stringify(plan)})}};}
test("valid plan",async()=>{const r=await worker.fetch(request({command:"احسب 25 ضرب 14",keys}),env({action:"calculate",expression:"25*14"}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{action:"calculate",expression:"25*14"});});
test("unauthenticated",async()=>{assert.equal((await worker.fetch(request({command:"test",keys},"wrong"),env({}))).status,401);});
test("reject arbitrary input keys",async()=>{assert.equal((await worker.fetch(request({command:"test",keys:[...keys,"send"]}),env({}))).status,400);});
test("reject arbitrary model output",async()=>{assert.equal((await worker.fetch(request({command:"test",keys}),env({action:"calculate",expression:"launch()"}))).status,502);});
test("reject unavailable key",async()=>{assert.equal((await worker.fetch(request({command:"test",keys:keys.filter(k=>k!=="*")}),env({action:"calculate",expression:"2*3"}))).status,502);});
test("unsupported task",async()=>{const r=await worker.fetch(request({command:"publish",keys}),env({action:"unsupported"}));assert.deepEqual(await r.json(),{action:"unsupported"});});
