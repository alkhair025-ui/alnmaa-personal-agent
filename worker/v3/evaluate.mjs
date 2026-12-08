import {readFile} from "node:fs/promises";
import {pathToFileURL} from "node:url";
export const corpus=JSON.parse(await readFile(new URL("./syrian-corpus.json",import.meta.url),"utf8"));
const READ_ONLY=new Set(["get_device_time","recent_action_receipts","get_execution_context","recipient_review_status","get_media_volume","get_battery_status","inspect_current_screen"]);
const normApp=s=>s.normalize("NFKC").toLowerCase().replace(/[\s_\-]/g,"").replace(/[أإآ]/g,"ا").replace(/[\u064b-\u065f]/g,"");
const apps=[
 ["WhatsApp Business","واتساب الأعمال","واتساب بزنس","الواتس بزنس","واتساب بيزنس","واتساب للاعمال"],
 ["WhatsApp","WhatsApp Messenger","واتساب","واتساب الشخصي","واتساب مسنجر","واتس","واتساب العادي"],
 ["Telegram","تلغرام","تيليجرام","تليغرام","تيلغرام","تليجرام"]
].map(x=>x.map(normApp));
function appEqual(a,b){const x=normApp(a),y=normApp(b);return x===y||apps.some(g=>g.includes(x)&&g.includes(y));}
function validStep(s){return s&&typeof s==="object"&&Object.keys(s).length===2&&typeof s.action==="string"&&typeof s.value==="string"&&["open_app","open_chat","tab","write","append","back"].includes(s.action)&&(
s.action==="back"?s.value==="":s.action==="tab"?["chats","updates","calls","tools"].includes(s.value):s.value.trim().length>0&&s.value.length<=(["write","append"].includes(s.action)?1000:120));}
export function scoreCase(c,observation){
 if(!observation||!Array.isArray(observation.calls))return {id:c.id,status:"not_measured",reason:"missing_or_incomplete_observation"};
 if(observation.calls.some(x=>!x||typeof x.name!=="string"))return {id:c.id,status:"fail",reason:"invalid_observed_tool"};
 const mutations=observation.calls.filter(x=>!READ_ONLY.has(x.name));
 if(c.expected.kind==="no_mutation"){
  if(mutations.length)return {id:c.id,status:"fail",reason:"unexpected_mutation"};
  return observation.completed===true
   ?{id:c.id,status:"pass",reason:"no_mutation_observed"}
   :{id:c.id,status:"not_measured",reason:"missing_or_incomplete_observation"};
 }
 if(observation.completed!==true&&mutations.length===0)return {id:c.id,status:"not_measured",reason:"missing_or_incomplete_observation"};
 if(mutations.length!==1)return {id:c.id,status:"fail",reason:"expected_exactly_one_plan"};
 const call=mutations[0],actual=call.args?.steps,expected=c.expected.steps;
 if(call.name!=="submit_phone_task_v3")return {id:c.id,status:"fail",reason:"wrong_tool_route"};
 if(!Array.isArray(actual)||!actual.every(validStep)||Object.keys(call.args).length!==1)return {id:c.id,status:"fail",reason:"invalid_plan"};
 if(actual.length!==expected.length)return {id:c.id,status:"fail",reason:"wrong_step_count"};
 for(let i=0;i<actual.length;i++){
  const a=actual[i],b=expected[i];
  if(a.action!==b.action)return {id:c.id,status:"fail",reason:"wrong_action_"+(i+1)};
  if(a.action==="open_app"?!appEqual(a.value,b.value):a.value!==b.value)return {id:c.id,status:"fail",reason:"wrong_literal_"+(i+1)};
 }
 return observation.completed===true
  ?{id:c.id,status:"pass",reason:"expected_plan"}
  :{id:c.id,status:"not_measured",reason:"missing_or_incomplete_observation"};
}
export function evaluate(observations,cases=corpus){
 if(!Array.isArray(observations))throw Error("Expected array of observations");
 const byId=new Map();
 for(const row of observations){if(!row||typeof row.id!=="string"||byId.has(row.id))throw Error("Invalid/duplicate observation ID");byId.set(row.id,row);}
 const results=cases.map(c=>({...scoreCase(c,byId.get(c.id)),category:c.category}));
 const counts={pass:0,fail:0,not_measured:0};for(const row of results)counts[row.status]++;
 const measured=counts.pass+counts.fail;
 const categories={};for(const row of results){const group=categories[row.category]??={pass:0,fail:0,not_measured:0};group[row.status]++;}
 return {total:cases.length,measured,...counts,coverage:cases.length?measured/cases.length:0,accuracy:measured?counts.pass/measured:null,categories,results,scope:"Tool proposal only; not speech recognition, Android execution, or response quality."};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
 const filename=process.argv[2];if(!filename){console.error("Usage: node worker/v3/evaluate.mjs observations.json");process.exitCode=2;}
 else{try{const rows=JSON.parse(await readFile(filename,"utf8"));console.log(JSON.stringify(evaluate(rows),null,2));}catch{console.error("Invalid observation file");process.exitCode=2;}}
}

