import test from 'node:test';
import assert from 'node:assert/strict';
import {readFile, writeFile, mkdir, mkdtemp, rm} from 'node:fs/promises';
import {dirname, resolve} from 'node:path';
import {tmpdir} from 'node:os';
import {ProposalObserver, runLiveBenchmark, validateCorpus} from './live-benchmark.mjs';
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
  assert.equal(setup.tools[0].functionDeclarations.length, 29);
  const v3 = setup.tools[0].functionDeclarations.find(tool => tool.name === 'submit_phone_task_v3');
  assert.deepEqual(v3.parameters.properties.steps.items.properties.action.enum,
    ['open_app', 'open_chat', 'tab', 'write', 'append', 'back']);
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
