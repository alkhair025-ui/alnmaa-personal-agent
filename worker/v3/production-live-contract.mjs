import {readFile} from 'node:fs/promises';
import {join} from 'node:path';
import {createHash} from 'node:crypto';

const VOICE = 'app/src/main/java/com/alnmaa/agent/LiveVoiceService.java';
const V3 = 'app/src/main/java/com/alnmaa/agent/v3/V3LiveProtocol.java';
const PLAN = 'app/src/main/java/com/alnmaa/agent/v3/V3TaskPlan.java';
const WORKER = 'worker/worker.js';
export const PRODUCTION_AUTH_ENDPOINTS = Object.freeze({
  workerTokenUrl: 'https://alnmaa-agent-ai.alkhair025.workers.dev/live-token',
  constrainedLiveUrl: 'https://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContentConstrained'
});
// Reviewed Live setup and V3 descriptions distinguish app pages from the phone launcher and scope V3 tasks to supported apps. The 30 tool schemas are unchanged.
// Any production setup, helper schema, or V3 declaration edit requires review.
const PRODUCTION_DECLARATION_SHA256 =
  'a85d78507d3138a776c08c1c95cb3fee2b432011e5a76570400eb74c7a7b271f';

function sliceBetween(source, start, end) {
  const from = source.indexOf(start);
  const to = source.indexOf(end, from);
  if (from < 0 || to < 0) throw new Error('Production Live declaration boundaries changed');
  return source.slice(from, to);
}

function assertProductionFingerprint(voice, v3, plan) {
  const parts = [
    sliceBetween(voice, 'JSONObject setup=new JSONObject()', 'if(!ws.send('),
    sliceBetween(voice, 'private JSONObject declaration(', 'private boolean sendHistoricalContext('),
    sliceBetween(voice, 'private JSONObject twoFields(', 'private String runOrderedSteps('),
    sliceBetween(v3, 'public static JSONObject declaration()', 'public static V3TaskPlan decode('),
    sliceBetween(plan, 'public static final String TOOL_NAME=',
      'public static final Set<String> ACTIONS=')
  ];
  const digest = createHash('sha256').update(parts.join('\n')).digest('hex');
  if (digest !== PRODUCTION_DECLARATION_SHA256)
    throw new Error('Production Live tool/setup source drifted; review and update benchmark contract');
}

function requireAt(source, needle) {
  const at = source.indexOf(needle);
  if (at < 0) throw new Error('Production Live contract changed; inspect the Android declaration before benchmarking');
  return at + needle.length;
}

function javaString(source, at) {
  while (/\s/.test(source[at])) at++;
  if (source[at] !== '"') throw new Error('Expected a Java string literal in the production Live contract');
  let end = at + 1;
  for (; end < source.length; end++) {
    if (source[end] === '\\') { end++; continue; }
    if (source[end] === '"') break;
  }
  if (end === source.length) throw new Error('Unterminated production Live string literal');
  return {value: JSON.parse(source.slice(at, end + 1)), end: end + 1};
}

function description(source, name) {
  const at = requireAt(source, `.put("name","${name}")`);
  const tail = source.slice(at);
  const match = tail.match(/^\s*\.put\("description",/);
  if (!match) throw new Error('Production Live description changed');
  return javaString(source, at + match[0].length).value;
}

function simple(source, name, method) {
  const at = requireAt(source, `${method}("${name}",`);
  const d = javaString(source, at);
  let pos = requireAt(source.slice(d.end), ',') + d.end;
  const first = javaString(source, pos);
  const fields = [first.value];
  if (method === 'twoFields') {
    pos = requireAt(source.slice(first.end), ',') + first.end;
    fields.push(javaString(source, pos).value);
  }
  return {name, description: d.value, parameters: {
    type: 'OBJECT',
    properties: Object.fromEntries(fields.map(field => [field, {type: 'STRING'}])),
    required: fields
  }};
}

function stringsBetween(source, start, end) {
  const from = requireAt(source, start);
  const to = source.indexOf(end, from);
  if (to < 0) throw new Error('Production Live enum changed');
  return [...source.slice(from, to).matchAll(/"(?:\\.|[^"\\])*"/g)].map(match => JSON.parse(match[0]));
}

function stepTool(name, descriptionText, actions, valueDescription) {
  return {name, description: descriptionText, parameters: {
    type: 'OBJECT', properties: {steps: {type: 'ARRAY', items: {
      type: 'OBJECT', properties: {
        action: {type: 'STRING', enum: actions},
        value: {type: 'STRING', description: valueDescription}
      }, required: ['action', 'value']
    }}}, required: ['steps']
  }};
}

function declarations(voice, v3) {
  // Keep the entire production tool surface. Alternative tools affect routing accuracy.
  const none = name => ({name, description: description(voice, name)});
  const one = name => simple(voice, name, 'declaration');
  const two = name => simple(voice, name, 'twoFields');
  const orderedActions = stringsBetween(voice,
    'for(String action:new String[]{', '})actions.put(action);');
  const v3Actions = stringsBetween(v3,
    'for(String action:java.util.Arrays.asList(', '))actions.put(action);');
  const orderedValue = javaString(voice, requireAt(voice,
    '.put("value",new JSONObject().put("type","STRING").put("description",')).value;
  const v3Value = javaString(v3, requireAt(v3,
    '.put("value",new JSONObject().put("type","STRING").put("description",')).value;
  const ordered = stepTool('run_ordered_steps', description(voice, 'run_ordered_steps'),
    orderedActions, orderedValue);
  const taskDescription = javaString(v3, requireAt(v3,
    '.put("name",V3TaskPlan.TOOL_NAME)\n    .put("description",')).value;
  const task = stepTool('submit_phone_task_v3', taskDescription,
    v3Actions, v3Value);
  const whatsapp = {name: 'prepare_whatsapp_draft',
    description: description(voice, 'prepare_whatsapp_draft'),
    parameters: {type: 'OBJECT', properties: {
      recipient: {type: 'STRING'}, text: {type: 'STRING'},
      app: {type: 'STRING', enum: ['personal', 'business', 'unspecified']}
    }, required: ['recipient', 'text', 'app']}};
  requireAt(voice, '.put("app",new JSONObject().put("type","STRING").put("enum",new JSONArray().put("personal").put("business").put("unspecified")))');
  requireAt(voice, 'private JSONObject declaration(String name,String description,String field)');
  requireAt(voice, 'private JSONObject twoFields(String name,String description,String first,String second)');
  requireAt(voice, '.put(V3LiveProtocol.declaration())');
  return [
    none('get_device_time'), none('recent_action_receipts'),
    none('get_execution_context'), none('recipient_review_status'),
    none('cancel_pending_recipient'), one('open_app'), ordered, task,
    none('get_media_volume'), one('set_media_volume'), none('get_battery_status'),
    one('open_settings'), one('propose_screen_button'), none('inspect_current_screen'),
    two('live_navigate'), one('prepare_attachment'), none('send_current_draft'), one('live_write_draft'), one('start_timer'),
    one('web_search'), one('map_search'), none('show_alarms'), two('set_alarm'),
    none('open_contacts'), one('choose_visible_chat'), two('open_contact'),
    one('dial_contact'), two('compose_sms'), whatsapp,
    none('stop_session')
  ];
}

export async function loadProductionLiveContract(root) {
  const [voice, v3, plan, worker] = await Promise.all([VOICE, V3, PLAN, WORKER]
    .map(async file => (await readFile(join(root, file), 'utf8')).replace(/\r\n/g, '\n')));
  assertProductionFingerprint(voice, v3, plan);
  const modelMatch = worker.match(/const LIVE_MODEL="([^"]+)";/);
  if (!modelMatch) throw new Error('Production Live model was not found');
  const model = modelMatch[1];
  requireAt(voice, `!"${model}".equals(model)`);
  const workerTokenUrl = javaString(voice, requireAt(voice,
    'Request req=new Request.Builder().url(')).value;
  const constrainedLiveUrl = javaString(voice, requireAt(voice,
    'HttpUrl endpoint=HttpUrl.get(')).value;
  if (workerTokenUrl !== PRODUCTION_AUTH_ENDPOINTS.workerTokenUrl ||
      constrainedLiveUrl !== PRODUCTION_AUTH_ENDPOINTS.constrainedLiveUrl)
    throw new Error('Production Live auth endpoint drifted; review before benchmarking');
  requireAt(voice, '.newBuilder().addQueryParameter("access_token",credential)');
  for (const needle of [
    'request.headers.get("Authorization") !== "Bearer " + env.AGENT_TOKEN',
    'new URL(request.url).pathname === "/live-token"',
    'uses:1,expireTime:',
    'fieldMask:"model,generationConfig"',
    'bidiGenerateContentSetup:{model:"models/"+LIVE_MODEL,generationConfig:{responseModalities:["AUDIO"]}}'
  ]) requireAt(worker, needle);
  const instructionAt = requireAt(voice,
    '.put("systemInstruction",new JSONObject().put("parts",new JSONArray().put(new JSONObject().put("text",');
  const conditional = voice.slice(instructionAt).match(/^\s*\(speakerAecRequested\?/);
  if (!conditional) throw new Error('Speaker trial instruction conditional changed');
  const trialPrefix = javaString(voice, instructionAt + conditional[0].length);
  const normalBranch = voice.slice(trialPrefix.end).match(/^:""\)\+/);
  if (!normalBranch) throw new Error('Normal Live instruction branch changed');
  const instruction = javaString(voice, trialPrefix.end + normalBranch[0].length).value;
  requireAt(voice, '.put("activityHandling",stableVoice?"NO_INTERRUPTION":"START_OF_ACTIVITY_INTERRUPTS")');
  for (const needle of [
    '.put("responseModalities",new JSONArray().put("AUDIO"))',
    '.put("startOfSpeechSensitivity","START_SENSITIVITY_HIGH")',
    '.put("endOfSpeechSensitivity","END_SENSITIVITY_LOW")',
    '.put("prefixPaddingMs",500).put("silenceDurationMs",650)',
    '.put("inputAudioTranscription",new JSONObject()).put("outputAudioTranscription",new JSONObject())',
    '.put("contextWindowCompression",new JSONObject().put("slidingWindow",new JSONObject()))'
  ]) requireAt(voice, needle);
  const tools = declarations(voice, v3);
  if (tools.length !== 30 || new Set(tools.map(tool => tool.name)).size !== tools.length)
    throw new Error('Production Live tool set changed');
  const setup = {
    model: `models/${model}`,
    generationConfig: {responseModalities: ['AUDIO']},
    systemInstruction: {parts: [{text: instruction}]},
    realtimeInputConfig: {automaticActivityDetection: {
      disabled: false, startOfSpeechSensitivity: 'START_SENSITIVITY_HIGH',
      endOfSpeechSensitivity: 'END_SENSITIVITY_LOW', prefixPaddingMs: 500,
      silenceDurationMs: 650
    }, activityHandling: 'NO_INTERRUPTION'},
    inputAudioTranscription: {}, outputAudioTranscription: {},
    sessionResumption: {}, contextWindowCompression: {slidingWindow: {}},
    tools: [{functionDeclarations: tools}]
  };
  // The provider benchmark continues to measure only the normal setup.
  // Expose the separately reviewed opt-in setup for offline contract tests.
  const speakerTrialSetup = {...setup,
    systemInstruction: {parts: [{text: trialPrefix.value + instruction}]},
    realtimeInputConfig: {...setup.realtimeInputConfig,
      activityHandling: 'START_OF_ACTIVITY_INTERRUPTS'}
  };
  return {model, authEndpoints: PRODUCTION_AUTH_ENDPOINTS, setup, speakerTrialSetup,
    sourceFiles: [VOICE, V3, PLAN, WORKER]};
}
