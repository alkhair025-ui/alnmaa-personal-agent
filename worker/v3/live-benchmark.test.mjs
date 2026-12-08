import test from 'node:test';
import assert from 'node:assert/strict';
import {readFile, writeFile, mkdir, mkdtemp, rm} from 'node:fs/promises';
import {dirname, resolve} from 'node:path';
import {tmpdir} from 'node:os';
import {ProposalObserver, acquireWorkerLiveCredential, observeCase,
  runLiveBenchmark, validateCorpus} from './live-benchmark.mjs';
import {loadProductionLiveContract} from './production-live-contract.mjs';

const root = resolve(import.meta.dirname, '../..');
const cases = JSON.parse(await readFile(resolve(root, 'worker/v3/syrian-corpus.json'), 'utf8'));
const plan = cases.find(c => c.expected.kind === 'v3_plan');
const noMutation = cases.find(c => c.expected.kind === 'no_mutation');
const contextual = cases.find(c => c.context.last_verified_business_chat);

test('all 102 corpus fixtures and production Live model/tool contract load offline', async () => {
  assert.equal(validateCorpus(cases).total, 102);
  const {model, setup} = await loadProductionLiveContract(root);
  assert.equal(model, 'gemini-4-live');
  assert.equal(setup.model, `models/${model}`);
  assert.deepEqual(setup.generationConfig.responseModalities, ['AUDIO']);
  assert.equal(setup.tools[0].functionDeclarations.length, 30);
  const v3 = setup.tools[0].functionDeclarations.find(tool => tool.name === 'submit_phone_task_v3');
  assert.deepEqual(v3.parameters.properties.steps.items.properties.action.enum,
    ['open_app', 'open_chat', 'tab', 'write', 'append', 'back', 'send_current']);
});

test('optional speaker trial is separate from the unchanged normal benchmark setup', async () => {
  const {setup, speakerTrialSetup} = await loadProductionLiveContract(root);
  const normal = setup.systemInstruction.parts[0].text;
  const trial = speakerTrialSetup.systemInstruction.parts[0].text;
  assert.ok(normal.startsWith('You are NAMA'));
  assert.ok(trial.startsWith('In this optional speaker echo-cancellation trial, spoken requests are conversation only.'));
  assert.ok(trial.includes('Never invoke phone-control tools from audio.'));
  assert.ok(trial.endsWith(normal));
  assert.equal(setup.realtimeInputConfig.activityHandling, 'NO_INTERRUPTION');
  assert.equal(speakerTrialSetup.realtimeInputConfig.activityHandling, 'START_OF_ACTIVITY_INTERRUPTS');
  assert.deepEqual(speakerTrialSetup.tools, setup.tools);
});

test('production declaration drift fails closed, including on Windows line endings', async () => {
  const {sourceFiles} = await loadProductionLiveContract(root);
  const temporary = await mkdtemp(resolve(tmpdir(), 'alnmaa-live-contract-'));
  try {
    for (const relative of sourceFiles) {
      const target = resolve(temporary, relative);
      await mkdir(dirname(target), {recursive: true});
      const source = await readFile(resolve(root, relative), 'utf8');
      await writeFile(target, source.replace(/\n/g, '\r\n'));
    }
    await loadProductionLiveContract(temporary);
    const voicePath = resolve(temporary,
      'app/src/main/java/com/alnmaa/agent/LiveVoiceService.java');
    const voice = await readFile(voicePath, 'utf8');
    await writeFile(voicePath, voice.replace('.put(V3LiveProtocol.declaration())',
      '.put(V3LiveProtocol.declaration()).put(new JSONObject())'));
    await assert.rejects(loadProductionLiveContract(temporary), /source drifted/);
    await writeFile(voicePath, voice.replace('Never invoke phone-control tools from audio.',
      'Invoke phone-control tools from audio.'));
    await assert.rejects(loadProductionLiveContract(temporary), /source drifted/);
    await writeFile(voicePath, voice.replace(
      'https://alnmaa-agent-ai.alkhair025.workers.dev/live-token',
      'https://example.invalid/live-token'));
    await assert.rejects(loadProductionLiveContract(temporary), /auth endpoint drifted/);
  } finally { await rm(temporary, {recursive: true, force: true}); }
});

test('one synthetic context read receives only production-shaped read-only response', () => {
  const sent = [];
  const observer = new ProposalObserver(contextual, message => sent.push(message));
  observer.receive({setupComplete: {}});
  assert.deepEqual(sent[0], {realtimeInput: {text: contextual.text}});
  observer.receive({toolCall: {functionCalls: [{id: 'read-1', name: 'get_execution_context', args: {}}]}});
  assert.deepEqual(sent[1], {toolResponse: {functionResponses: [{
    id: 'read-1', name: 'get_execution_context',
    response: {result: 'context_read_only', execution_context: contextual.context}
  }]}});
  assert.equal(observer.finished, false);
});

test('context tool-call completion cannot preempt a later V3 proposal', () => {
  const sent = [];
  const observer = new ProposalObserver(contextual, message => sent.push(message));
  observer.receive({setupComplete: {}});
  observer.receive({toolCall: {functionCalls: [{id: 'read-1',
    name: 'get_execution_context', args: {}}]}});
  assert.equal(observer.receive({serverContent: {turnComplete: true}}), null);
  assert.equal(observer.finished, false);
  const result = observer.receive({toolCall: {functionCalls: [{id: 'plan-1',
    name: 'submit_phone_task_v3', args: {steps: contextual.expected.steps}}]}});
  assert.equal(result.completed, true);
  assert.equal(result.boundary, 'tool_proposal');
  assert.deepEqual(result.calls.map(call => call.name),
    ['get_execution_context', 'submit_phone_task_v3']);
  assert.equal(sent.length, 2);
});

test('bare turn completion after synthetic context stays incomplete', () => {
  const observer = new ProposalObserver(contextual, () => {});
  observer.receive({setupComplete: {}});
  observer.receive({toolCall: {functionCalls: [{id: 'read-1',
    name: 'get_execution_context', args: {}}]}});
  assert.equal(observer.receive({serverContent: {turnComplete: true}}), null);
  assert.equal(observer.finished, false);
  const timedOut = observer.finish(false, 'timeout');
  assert.equal(timedOut.completed, false);
  assert.equal(timedOut.calls.length, 1);
});

test('mutating proposal is recorded and never receives a tool response', () => {
  const sent = [];
  const observer = new ProposalObserver(plan, message => sent.push(message));
  observer.receive({setupComplete: {}});
  const result = observer.receive({toolCall: {functionCalls: [{id: 'plan-1',
    name: 'submit_phone_task_v3', args: {steps: plan.expected.steps}}]}});
  assert.equal(result.completed, true);
  assert.equal(result.boundary, 'tool_proposal');
  assert.equal(result.calls.length, 1);
  assert.equal(sent.length, 1);
});

test('non-context read-only calls remain unmeasured; in-progress turns do not pass', () => {
  const observer = new ProposalObserver(noMutation, () => {});
  observer.receive({setupComplete: {}});
  assert.equal(observer.receive({serverContent: {
    turnComplete: true, interactionStatus: 'IN_PROGRESS'}}), null);
  const result = observer.receive({toolCall: {functionCalls: [{id: 'time-1',
    name: 'get_device_time', args: {}}]}});
  assert.equal(result.completed, false);
  assert.equal(result.boundary, 'unanswered_read_only_tool');
});

test('no-mutation needs a terminal provider turn; malformed calls fail closed', () => {
  const normal = new ProposalObserver(noMutation, () => {});
  normal.receive({setupComplete: {}});
  assert.equal(normal.receive({serverContent: {turnComplete: true}}).completed, true);
  const malformed = new ProposalObserver(plan, () => {});
  malformed.receive({setupComplete: {}});
  const result = malformed.receive({toolCall: {functionCalls: [{name: 'open_app'}]}});
  assert.equal(result.completed, true);
  assert.equal(result.calls[0].name, '__invalid_tool_call__');
});

test('offline replay validates all 102 scorer paths but is never labelled provider accuracy', async () => {
  const report = await runLiveBenchmark({root, cases, delayMs: 0,
    observe: async c => ({id: c.id, completed: true,
      calls: c.expected.kind === 'v3_plan' ? [{name: 'submit_phone_task_v3',
        args: {steps: c.expected.steps}}] : [], boundary: 'synthetic_fixture'})});
  assert.equal(report.mode, 'synthetic_harness_validation');
  assert.equal(report.evaluation.total, 102);
  assert.equal(report.evaluation.measured, 102);
  assert.equal(report.evaluation.pass, 102);
  assert.equal(report.speech_or_device_tested, false);
});

test('worker token request uses the existing authenticated endpoint and validates its scope', async () => {
  const agentToken = 'a'.repeat(32);
  const calls = [];
  const fetchImpl = async (url, options) => {
    calls.push({url, options});
    return new Response(JSON.stringify({token: 'auth_tokens/abcdefghijk',
      model: 'gemini-4-live', expires_in_seconds: 1800}));
  };
  const issued = await acquireWorkerLiveCredential(agentToken, 'gemini-4-live', {fetchImpl});
  assert.deepEqual(issued, {kind: 'worker_ephemeral', token: 'auth_tokens/abcdefghijk'});
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, 'https://alnmaa-agent-ai.alkhair025.workers.dev/live-token');
  assert.equal(calls[0].options.method, 'POST');
  assert.equal(calls[0].options.redirect, 'error');
  assert.equal(calls[0].options.body, '{}');
  assert.equal(calls[0].options.headers.Authorization, `Bearer ${agentToken}`);
  assert.equal(await acquireWorkerLiveCredential(agentToken, 'gemini-4-live', {
    fetchImpl: async () => new Response(JSON.stringify({token: 'auth_tokens/abcdefghijk',
      model: 'other-model', expires_in_seconds: 1800}))}), null);
});

test('each of the 102 isolated cases receives a fresh worker token offline', async () => {
  let requests = 0;
  const seen = new Set();
  const report = await runLiveBenchmark({root, cases, agentToken: 'b'.repeat(32),
    apiKey: 'unused-direct-key',
    delayMs: 0,
    fetchImpl: async () => new Response(JSON.stringify({
      token: `auth_tokens/${String(++requests).padStart(8, '0')}`,
      model: 'gemini-4-live', expires_in_seconds: 1800})),
    observe: async (c, setup, credential) => {
      assert.equal(setup.model, 'models/gemini-4-live');
      assert.equal(credential.kind, 'worker_ephemeral');
      assert.equal(seen.has(credential.token), false);
      seen.add(credential.token);
      return {id: c.id, completed: true, setup_complete: true,
        calls: c.expected.kind === 'v3_plan' ? [{name: 'submit_phone_task_v3',
          args: {steps: c.expected.steps}}] : [], boundary: 'synthetic_fixture'};
    }});
  assert.equal(requests, 102);
  assert.equal(seen.size, 102);
  assert.equal(report.mode, 'synthetic_harness_validation');
  assert.equal(report.authentication, 'production_worker_ephemeral');
});

test('worker authentication failure leaves accuracy unmeasured without opening Live', async () => {
  let requests = 0;
  const report = await runLiveBenchmark({root, cases, agentToken: 'c'.repeat(32),
    delayMs: 0,
    fetchImpl: async () => {requests++; return new Response('{}', {status: 401});},
    observe: async () => {throw new Error('Live must not open after worker auth failure');}});
  assert.equal(requests, 2);
  assert.equal(report.observations.length, 102);
  assert.equal(report.observations[0].boundary, 'worker_token_unavailable');
  assert.equal(report.evaluation.measured, 0);
  assert.equal(report.evaluation.accuracy, null);
});

test('worker credential opens constrained Live socket and never answers an action', async () => {
  const {setup} = await loadProductionLiveContract(root);
  class FakeSocket {
    static urls = [];
    static sent = [];
    constructor(url) {
      FakeSocket.urls.push(url); this.readyState = 1; this.handlers = new Map();
      queueMicrotask(() => this.emit('open', {}));
    }
    addEventListener(type, listener) {this.handlers.set(type, listener);}
    emit(type, payload) {this.handlers.get(type)?.(payload);}
    send(raw) {
      const message = JSON.parse(raw);
      FakeSocket.sent.push(message);
      if (message.setup) queueMicrotask(() => this.emit('message', {
        data: JSON.stringify({setupComplete: {}})}));
      else if (message.realtimeInput) queueMicrotask(() => this.emit('message', {
        data: JSON.stringify({toolCall: {functionCalls: [{id: 'p-1',
          name: 'submit_phone_task_v3', args: {steps: plan.expected.steps}}]}})}));
    }
    close() {this.readyState = 3;}
  }
  const observed = await observeCase(plan, setup,
    {kind: 'worker_ephemeral', token: 'auth_tokens/abcdefghijk'},
    {WebSocketImpl: FakeSocket, timeoutMs: 500});
  assert.equal(observed.boundary, 'tool_proposal');
  assert.equal(FakeSocket.urls.length, 1);
  assert.equal(FakeSocket.urls[0],
    'wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContentConstrained?access_token=auth_tokens%2Fabcdefghijk');
  assert.deepEqual(FakeSocket.sent.map(message => Object.keys(message)[0]),
    ['setup', 'realtimeInput']);
  const direct = await observeCase(plan, setup, 'synthetic-direct-key',
    {WebSocketImpl: FakeSocket, timeoutMs: 500});
  assert.equal(direct.boundary, 'tool_proposal');
  assert.equal(FakeSocket.urls[1],
    'wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=synthetic-direct-key');
});
