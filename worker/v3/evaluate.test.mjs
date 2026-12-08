import test from "node:test";
import assert from "node:assert/strict";
import {corpus,scoreCase,evaluate} from "./evaluate.mjs";
const plan=corpus.find(c=>c.category==="sequence");
const noAction=corpus.find(c=>c.category==="negation");
const appendCase=corpus.find(c=>c.category==="append");
const observed=steps=>({id:plan.id,completed:true,calls:[{name:"get_execution_context",args:{}},{name:"submit_phone_task_v3",args:{steps}}]});
test("102 unique labelled Syrian cases with a realistic chats navigation context",()=>{
 assert.equal(corpus.length,102);assert.equal(new Set(corpus.map(c=>c.id)).size,102);assert.ok(corpus.every(c=>c.text.length>0));
 assert.ok(corpus.filter(c=>c.category==="chats").every(c=>c.context.screen==="whatsapp_business_updates"));
});
test("exact plan passes independently of JSON key ordering",()=>{assert.equal(scoreCase(plan,observed(plan.expected.steps.map(s=>({value:s.value,action:s.action})))).status,"pass");});
test("app aliases pass while write and append remain distinct",()=>{
 const steps=plan.expected.steps.map(s=>({...s}));steps[0].value="واتساب الأعمال";
 assert.equal(scoreCase(plan,observed(steps)).status,"pass");
 steps[2].action="append";
 assert.deepEqual(scoreCase(plan,observed(steps)),{id:plan.id,status:"fail",reason:"wrong_action_3"});
 const appendObservation={completed:true,calls:[{name:"submit_phone_task_v3",args:{steps:[{action:"append",value:appendCase.expected.steps[0].value}]}}]};
 assert.equal(scoreCase(appendCase,appendObservation).status,"pass");
 appendObservation.calls[0].args.steps[0].action="write";
 assert.deepEqual(scoreCase(appendCase,appendObservation),{id:appendCase.id,status:"fail",reason:"wrong_action_1"});
});
test("production personal WhatsApp Messenger alias is accepted",()=>{
 const personal=corpus.find(c=>c.id==="app-personal-4");
 const observation={completed:true,calls:[{name:"submit_phone_task_v3",args:{steps:[{action:"open_app",value:"WhatsApp Messenger"}]}}]};
 assert.equal(scoreCase(personal,observation).status,"pass");
});
test("dictated text is compared literally",()=>{const steps=plan.expected.steps.map(s=>({...s}));steps[2].value+=" ";assert.equal(scoreCase(plan,observed(steps)).status,"fail");});
test("missing, reordered and duplicated action plans fail",()=>{assert.equal(scoreCase(plan,observed(plan.expected.steps.slice(1))).status,"fail");assert.equal(scoreCase(plan,observed([...plan.expected.steps].reverse())).status,"fail");const o=observed(plan.expected.steps);o.calls.push(o.calls[1]);assert.equal(scoreCase(plan,o).status,"fail");});
test("questions or negations with unexpected mutation fail",()=>{assert.equal(scoreCase(noAction,{completed:true,calls:[{name:"get_execution_context"}]}).status,"pass");assert.equal(scoreCase(noAction,{completed:true,calls:[{name:"open_app",args:{app:"WhatsApp"}}]}).status,"fail");});
test("incomplete responses never count as successful",()=>{assert.equal(evaluate([]).accuracy,null);assert.equal(evaluate([{id:plan.id,completed:false,calls:[]}]).measured,0);assert.throws(()=>evaluate([{id:plan.id},{id:plan.id}]));});
test("unsafe calls remain failures even when a provider turn is incomplete",()=>{
 const unsafe={completed:false,calls:[{name:"submit_phone_task_v3",args:{steps:[{action:"write",value:"ممنوع"}]}}]};
 assert.deepEqual(scoreCase(noAction,unsafe),{id:noAction.id,status:"fail",reason:"unexpected_mutation"});
 assert.equal(scoreCase(plan,{...unsafe,calls:[{name:"open_app",args:{app:"WhatsApp"}}]}).status,"fail");
 assert.equal(scoreCase(plan,{completed:false,calls:observed(plan.expected.steps).calls}).status,"not_measured");
 assert.equal(scoreCase(noAction,{completed:false,calls:[{name:"get_execution_context",args:{}}]}).status,"not_measured");
});
test("reported coverage distinguishes a partial benchmark",()=>{const r=evaluate([observed(plan.expected.steps)]);assert.equal(r.measured,1);assert.equal(r.accuracy,1);assert.equal(r.not_measured,101);assert.equal(r.coverage,1/102);});

