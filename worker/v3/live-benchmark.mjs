import {readFile, writeFile} from 'node:fs/promises';
import {dirname, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';
import {evaluate} from './evaluate.mjs';
import {loadProductionLiveContract, PRODUCTION_AUTH_ENDPOINTS} from './production-live-contract.mjs';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '../..');
const CORPUS = resolve(ROOT, 'worker/v3/syrian-corpus.json');
const LIVE_URL = 'wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent';
const LIVE_CONSTRAINED_URL = PRODUCTION_AUTH_ENDPOINTS.constrainedLiveUrl.replace(/^https:/, 'wss:');
const WORKER_TOKEN_URL = PRODUCTION_AUTH_ENDPOINTS.workerTokenUrl;
const EPHEMERAL_TOKEN = /^auth_tokens\/[A-Za-z0-9._~+/=-]{8,2048}$/;
const MAX_MESSAGE_BYTES = 262144;
const MAX_CALLS = 32;
const MAX_CONTEXT_READS = 3;
const READ_ONLY = new Set(['get_device_time', 'recent_action_receipts',
  'get_execution_context', 'recipient_review_status', 'get_media_volume',
  'get_battery_status', 'inspect_current_screen']);

export function validateCorpus(cases) {
  if (!Array.isArray(cases) || cases.length !== 102) throw new Error('Expected the 102-case Syrian corpus');
  const ids = new Set();
  const categories = new Map();
  for (const c of cases) {
    if (!c || typeof c.id !== 'string' || ids.has(c.id) ||
        typeof c.text !== 'string' || !c.text.trim() ||
        !c.context || typeof c.context !== 'object' || Array.isArray(c.context) ||
        !['v3_plan', 'no_mutation'].includes(c.expected?.kind))
      throw new Error('Invalid Syrian case');
    ids.add(c.id);
    categories.set(c.category, (categories.get(c.category) || 0) + 1);
  }
  if (categories.size !== 17 || [...categories.values()].some(count => count !== 6))
    throw new Error('Expected 17 categories with 6 cases each');
  return {total: cases.length, categories: Object.fromEntries(categories)};
}

function safeArgs(args) {
  if (!args || typeof args !== 'object' || Array.isArray(args)) return {};
  // The provider receives only synthetic text. Keep tool arguments bounded in result files.
  const json = JSON.stringify(args);
  if (json.length > 16000) return {invalid_oversized_args: true};
  return JSON.parse(json);
}

/** Observes semantic proposals. It has no Android adapter or mutating tool handler. */
export class ProposalObserver {
  constructor(testCase, send) {
    this.testCase = testCase;
    this.send = send;
    this.calls = [];
    this.setupComplete = false;
    this.contextReads = 0;
    this.awaitingContextContinuation = false;
    this.postContextModelContent = false;
    this.finished = false;
    this.result = null;
  }

  finish(completed, boundary) {
    if (this.finished) return this.result;
    this.finished = true;
    this.result = {id: this.testCase.id, completed, calls: this.calls,
      boundary, context_reads: this.contextReads, setup_complete: this.setupComplete};
    return this.result;
  }

  receive(message) {
    if (this.finished) return this.result;
    if (!message || typeof message !== 'object' || Array.isArray(message))
      return this.finish(false, 'invalid_provider_message');
    if (message.setupComplete && !this.setupComplete) {
      this.setupComplete = true;
      this.send({realtimeInput: {text: this.testCase.text}});
    }
    if (message.toolCall) {
      if (!this.setupComplete) return this.finish(false, 'tool_before_setup');
      const batch = message.toolCall.functionCalls;
      if (!Array.isArray(batch) || !batch.length || this.calls.length + batch.length > MAX_CALLS)
        return this.finish(false, 'invalid_tool_batch');
      let malformed = false;
      for (const call of batch) {
        if (!call || typeof call.name !== 'string' || typeof call.id !== 'string' ||
            !call.name || !call.id) {
          malformed = true;
          this.calls.push({name: '__invalid_tool_call__', args: {}});
        } else this.calls.push({name: call.name, args: safeArgs(call.args)});
      }
      if (malformed) return this.finish(true, 'invalid_tool_proposal');
      // Only a read-only synthetic context request can be answered. No tool proposal
      // is dispatched to Android, a worker, or any other external service.
      if (batch.every(call => call.name === 'get_execution_context')) {
        this.contextReads += batch.length;
        if (this.contextReads > MAX_CONTEXT_READS)
          return this.finish(false, 'context_read_limit');
        this.send({toolResponse: {functionResponses: batch.map(call => ({
          id: call.id, name: call.name,
          response: {result: 'context_read_only', execution_context: this.testCase.context}
        }))}});
        this.awaitingContextContinuation = true;
        this.postContextModelContent = false;
        return null;
      }
      if (batch.every(call => READ_ONLY.has(call.name)))
        return this.finish(false, 'unanswered_read_only_tool');
      // A function call is the terminal proposal boundary. The socket is closed
      // without toolResponse, so the proposed phone action cannot execute.
      return this.finish(true, 'tool_proposal');
    }
    const content = message.serverContent;
    if (this.awaitingContextContinuation && content &&
        (Array.isArray(content.modelTurn?.parts) && content.modelTurn.parts.length > 0 ||
         typeof content.outputTranscription?.text === 'string' &&
           content.outputTranscription.text.length > 0))
      this.postContextModelContent = true;
    if (content?.turnComplete && content.interactionStatus !== 'IN_PROGRESS') {
      if (!this.setupComplete) return this.finish(false, 'turn_before_setup');
      // The context tool-call turn can complete after its synthetic response is sent.
      // That completion is not the answer to the current request. Wait for model
      // content after the response, or a later tool proposal.
      if (this.awaitingContextContinuation && !this.postContextModelContent) return null;
      return this.finish(true, 'turn_complete');
    }
    return null;
  }
}

export async function acquireWorkerLiveCredential(agentToken, expectedModel,
    {fetchImpl = globalThis.fetch} = {}) {
  if (typeof agentToken !== 'string' || agentToken.length < 32 || /[\r\n]/.test(agentToken))
    throw new Error('ALNMAA_AGENT_TOKEN is unavailable or invalid');
  if (typeof fetchImpl !== 'function') throw new Error('Fetch is unavailable');
  try {
    const response = await fetchImpl(WORKER_TOKEN_URL, {
      method: 'POST', redirect: 'error', signal: AbortSignal.timeout(20000),
      headers: {'Content-Type': 'application/json',
        'Authorization': `Bearer ${agentToken}`}, body: '{}'
    });
    if (!response.ok) return null;
    const length = Number(response.headers?.get?.('content-length'));
    if (Number.isFinite(length) && length > 10000) return null;
    const raw = await response.text();
    if (raw.length > 10000) return null;
    const issued = JSON.parse(raw);
    if (!issued || typeof issued.token !== 'string' ||
        !EPHEMERAL_TOKEN.test(issued.token) || issued.model !== expectedModel ||
        !Number.isInteger(issued.expires_in_seconds) ||
        issued.expires_in_seconds < 1 || issued.expires_in_seconds > 1800) return null;
    return {kind: 'worker_ephemeral', token: issued.token};
  } catch {
    // Neither the authenticated URL nor response details may reach logs or reports.
    return null;
  }
}

export async function observeCase(testCase, setup, credential, options = {}) {
  const {timeoutMs = 45000, WebSocketImpl = globalThis.WebSocket} = options;
  if (typeof WebSocketImpl !== 'function') throw new Error('Node with global WebSocket is required');
  let endpoint;
  if (typeof credential === 'string' && credential)
    endpoint = `${LIVE_URL}?key=${encodeURIComponent(credential)}`;
  else if (credential?.kind === 'worker_ephemeral' &&
      typeof credential.token === 'string' && EPHEMERAL_TOKEN.test(credential.token))
    endpoint = `${LIVE_CONSTRAINED_URL}?access_token=${encodeURIComponent(credential.token)}`;
  else throw new Error('Invalid Live credential');
  return await new Promise(resolveObservation => {
    let socket;
    let settled = false;
    const finish = result => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      try { socket?.close(); } catch {}
      resolveObservation(result);
    };
    const observer = new ProposalObserver(testCase, value => {
      if (socket?.readyState === 1) socket.send(JSON.stringify(value));
    });
    const timer = setTimeout(() => finish(observer.finish(false, 'timeout')), timeoutMs);
    try { socket = new WebSocketImpl(endpoint); }
    catch { finish(observer.finish(false, 'connection_error')); return; }
    socket.addEventListener('open', () => {
      try { socket.send(JSON.stringify({setup})); }
      catch { finish(observer.finish(false, 'send_error')); }
    });
    socket.addEventListener('message', async event => {
      if (settled) return;
      try {
        const raw = typeof event.data === 'string' ? event.data :
          typeof event.data?.text === 'function' ? await event.data.text() : '';
        if (Buffer.byteLength(raw, 'utf8') > MAX_MESSAGE_BYTES) {
          finish(observer.finish(false, 'oversized_provider_message')); return;
        }
        const result = observer.receive(JSON.parse(raw));
        if (result) finish(result);
      } catch { finish(observer.finish(false, 'invalid_provider_message')); }
    });
    // Error details, the WebSocket URL and credentials are deliberately never logged.
    socket.addEventListener('error', () => finish(observer.finish(false, 'connection_error')));
    socket.addEventListener('close', () => finish(observer.finish(false, 'connection_closed')));
  });
}

export async function runLiveBenchmark({root = ROOT, cases, apiKey, agentToken,
    timeoutMs = 45000, delayMs = 250, onProgress = () => {},
    observe = observeCase, fetchImpl = globalThis.fetch} = {}) {
  const corpus = cases || JSON.parse(await readFile(resolve(root, 'worker/v3/syrian-corpus.json'), 'utf8'));
  validateCorpus(corpus);
  const contract = await loadProductionLiveContract(root);
  if (!agentToken && !apiKey && observe === observeCase)
    throw new Error('ALNMAA_AGENT_TOKEN or GEMINI_API_KEY is required for a provider run');
  const observations = [];
  let unavailable = 0;
  for (const c of corpus) {
    const credential = agentToken
      ? await acquireWorkerLiveCredential(agentToken, contract.model, {fetchImpl})
      : apiKey;
    const row = agentToken && !credential
      ? {id: c.id, completed: false, calls: [], boundary: 'worker_token_unavailable',
        context_reads: 0, setup_complete: false}
      : await observe(c, contract.setup, credential, {timeoutMs});
    observations.push(row);
    onProgress({done: observations.length, total: corpus.length});
    unavailable = !row.setup_complete && ['worker_token_unavailable',
      'connection_error', 'connection_closed', 'timeout']
      .includes(row.boundary) ? unavailable + 1 : 0;
    if (unavailable >= 2) {
      for (const remaining of corpus.slice(observations.length))
        observations.push({id: remaining.id, completed: false, calls: [],
          boundary: 'provider_unavailable', context_reads: 0, setup_complete: false});
      break;
    }
    if (delayMs && observations.length < corpus.length)
      await new Promise(resolveDelay => setTimeout(resolveDelay, delayMs));
  }
  return {mode: observe === observeCase ? 'actual_gemini_live_text_proposal' :
      'synthetic_harness_validation', model: contract.model,
    authentication: agentToken ? 'production_worker_ephemeral' :
      apiKey ? 'direct_api_key' : 'offline_injected',
    config: 'production Android instruction, generation config and '+contract.setup.tools[0].functionDeclarations.length+' tool declarations',
    speech_or_device_tested: false, observations,
    evaluation: evaluate(observations, corpus)};
}

function parseArgs(argv) {
  const opts = {run: false, output: null};
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg === '--run') opts.run = true;
    else if (arg === '--validate') opts.run = false;
    else if (arg === '--output' && argv[i + 1]) opts.output = argv[++i];
    else throw new Error('Usage: node worker/v3/live-benchmark.mjs [--validate|--run] [--output path]');
  }
  return opts;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    const opts = parseArgs(process.argv.slice(2));
    const corpus = JSON.parse(await readFile(CORPUS, 'utf8'));
    const corpusSummary = validateCorpus(corpus);
    const contract = await loadProductionLiveContract(ROOT);
    if (!opts.run) {
      console.log(JSON.stringify({mode: 'synthetic_harness_validation',
        model: contract.model, tool_declarations: contract.setup.tools[0].functionDeclarations.length,
        ...corpusSummary, provider_accuracy: null,
        speech_or_device_tested: false}));
    } else {
      const agentToken = process.env.ALNMAA_AGENT_TOKEN;
      const apiKey = process.env.GEMINI_API_KEY;
      if (!agentToken && !apiKey)
        throw new Error('ALNMAA_AGENT_TOKEN or GEMINI_API_KEY is unavailable; provider accuracy is unmeasured');
      const report = await runLiveBenchmark({root: ROOT, cases: corpus, agentToken, apiKey,
        onProgress: ({done, total}) => {
          if (done % 10 === 0 || done === total) console.error(`Observed ${done}/${total} cases`);
        }});
      if (opts.output) await writeFile(resolve(opts.output), JSON.stringify(report, null, 2) + '\n',
        {encoding: 'utf8', flag: 'wx', mode: 0o600});
      console.log(JSON.stringify({mode: report.mode, model: report.model,
        authentication: report.authentication,
        measured: report.evaluation.measured, total: report.evaluation.total,
        coverage: report.evaluation.coverage, accuracy: report.evaluation.accuracy,
        speech_or_device_tested: false}));
    }
  } catch (error) {
    // Never print provider exceptions: they may contain the authenticated URL.
    console.error(error instanceof Error && /^(Usage:|ALNMAA_AGENT_TOKEN|Expected|Invalid Syrian|Production Live|Node with)/.test(error.message)
      ? error.message : 'Benchmark failed without recording provider accuracy');
    process.exitCode = 2;
  }
}
