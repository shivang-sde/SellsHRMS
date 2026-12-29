const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const scriptPath = path.resolve(__dirname, '../../main/resources/static/js/orgadmin/meet.js');
const script = fs.readFileSync(scriptPath, 'utf8');

function makeElement(id, extras = {}) {
  const listeners = {};
  return {
    id,
    style: {},
    dataset: extras.dataset || {},
    children: [],
    _html: '',
    textContent: '',
    value: '',
    disabled: false,
    className: '',
    set innerHTML(v) {
      this._html = String(v);
      if (this._html === '') { this.children = []; }
    },
    get innerHTML() { return this._html; },
    appendChild(child) { this.children.push(child); return child; },
    setAttribute() {},
    addEventListener(type, fn) { (listeners[type] = listeners[type] || []).push(fn); },
    dispatch(type, ev) { (listeners[type] || []).forEach((fn) => fn(ev)); },
    querySelector() { return null; },
    querySelectorAll() { return []; },
    contains() { return false; },
  };
}

async function flush() {
  for (let i = 0; i < 12; i += 1) {
    await new Promise((resolve) => setImmediate(resolve));
  }
}

const MEETINGS = [
  { externalMeetingRef: 'HRMS-MEET-1', title: 'Scheduled', status: 'scheduled', meetingCode: 'abc-defg-hij', myRole: 'attendee' },
  { externalMeetingRef: 'HRMS-MEET-p', title: 'Pending', status: 'pending_sync', localSyncStatus: 'PENDING', myRole: 'attendee' },
  { externalMeetingRef: 'HRMS-MEET-f', title: 'Failed', status: 'pending_sync', localSyncStatus: 'FAILED', myRole: 'attendee' },
  { externalMeetingRef: 'HRMS-MEET-c', title: 'Cancelled', status: 'cancelled', meetingCode: 'zzz-yyyy-xxx', myRole: 'attendee' },
  { externalMeetingRef: 'HRMS-MEET-m', title: 'Missing', status: 'scheduled', myRole: 'attendee' },
];

async function setup(meetings = MEETINGS) {
  const elements = {
    meetPage: makeElement('meetPage', {
      dataset: {
        connectApiBaseUrl: 'https://connect.test',
        connectAppBaseUrl: 'https://connect.test/',
      },
    }),
    meetList: makeElement('meetList'),
    meetListStatus: makeElement('meetListStatus'),
    meetJoinStatus: makeElement('meetJoinStatus'),
    meetEmpty: makeElement('meetEmpty'),
    meetCreateCard: makeElement('meetCreateCard'),
    meetCreateForm: makeElement('meetCreateForm'),
    meetCreateStatus: makeElement('meetCreateStatus'),
    meetTitle: makeElement('meetTitle'),
    meetDescription: makeElement('meetDescription'),
    meetDuration: makeElement('meetDuration'),
    meetTimezone: makeElement('meetTimezone'),
    meetStartsAt: makeElement('meetStartsAt'),
    meetEmployeeSearch: makeElement('meetEmployeeSearch'),
    meetEmployeeResults: makeElement('meetEmployeeResults'),
    meetSelectedEmployees: makeElement('meetSelectedEmployees'),
    meetEmployeeSearchStatus: makeElement('meetEmployeeSearchStatus'),
    refreshMeetBtn: makeElement('refreshMeetBtn'),
  };

  const fetchCalls = [];
  let exchangeMode = 'success';
  const fetch = async (url, init = {}) => {
    fetchCalls.push({ url, init });
    if (url === '/ctx/api/hrms/meet') {
      return { ok: true, json: async () => ({ canCreate: false, meetings }) };
    }
    if (url === '/ctx/api/hrms/connect-handoff') {
      return {
        ok: true,
        json: async () => ({ handoffToken: 'handoff-token-123', expiresInSeconds: 60 }),
      };
    }
    if (url === 'https://connect.test/api/connect/exchange-handoff') {
      return exchangeMode === 'success'
        ? { ok: true, json: async () => ({ success: true }) }
        : { ok: false, json: async () => ({ success: false, message: 'Connect exchange failed' }) };
    }
    throw new Error(`Unexpected fetch: ${url}`);
  };

  const opened = [];
  const window = {
    APP: { CONTEXT_PATH: '/ctx', USER_ID: '7', ORG_ID: '10' },
    open: (...args) => {
      const tab = {
        args,
        location: { href: '' },
        closed: false,
        close() { this.closed = true; },
      };
      opened.push(tab);
      return tab;
    },
  };
  const document = {
    getElementById: (id) => elements[id] || null,
    createElement: (tag) => makeElement(tag),
    addEventListener() {},
  };

  const context = vm.createContext({
    window,
    document,
    fetch,
    URL,
    Promise,
    setTimeout,
    clearTimeout,
    console,
  });
  vm.runInContext(script, context);
  await flush();
  return {
    elements,
    opened,
    fetchCalls,
    setExchangeMode: (mode) => { exchangeMode = mode; },
  };
}

function clickJoin(env, code) {
  const button = { disabled: false, dataset: { meetingCode: code } };
  env.elements.meetList.dispatch('click', {
    target: {
      closest: (selector) => (selector === '[data-join]' ? button : null),
    },
  });
  return button;
}

test('Join uses Connect meet code and hides Join for pending, failed, cancelled and missing code', async () => {
  const env = await setup();
  const html = env.elements.meetList.children.map((child) => child.innerHTML);
  const byTitle = (title) => html.find((card) => card.includes(`>${title}<`));

  const scheduled = byTitle('Scheduled');
  assert.ok(scheduled.includes('data-join'));
  assert.ok(scheduled.includes('data-meeting-code="abc-defg-hij"'));
  assert.ok(!scheduled.includes('/org/meet/'));
  assert.ok(!scheduled.includes('/room'));

  for (const title of ['Pending', 'Failed', 'Cancelled']) {
    const card = byTitle(title);
    assert.ok(card, `missing ${title} card`);
    assert.ok(!card.includes('data-join'), `${title} must not expose Join`);
  }
  const missing = byTitle('Missing');
  assert.ok(missing.includes('Join unavailable'));
  assert.ok(!missing.includes('data-join'));

  assert.ok(!env.fetchCalls.some((c) => c.url === '/ctx/api/hrms/meet' && c.init.method === 'POST'));
});

test('Successful handoff exchange navigates the already-open tab to Connect Meet', async () => {
  const env = await setup();
  env.fetchCalls.length = 0;

  const button = clickJoin(env, 'abc-defg-hij');

  // Tab opens synchronously in the click handler, before any async work.
  assert.equal(env.opened.length, 1);
  assert.deepEqual(env.opened[0].args, ['about:blank', '_blank']);
  assert.equal(env.opened[0].location.href, '');
  assert.equal(button.disabled, true);

  await flush();

  assert.equal(env.opened[0].location.href, 'https://connect.test/meet/abc-defg-hij');
  const handoffIndex = env.fetchCalls.findIndex((c) => c.url === '/ctx/api/hrms/connect-handoff');
  const exchangeIndex = env.fetchCalls.findIndex((c) => c.url === 'https://connect.test/api/connect/exchange-handoff');
  assert.ok(handoffIndex >= 0 && exchangeIndex > handoffIndex);

  const handoff = env.fetchCalls[handoffIndex];
  assert.equal(handoff.init.method, 'POST');
  assert.equal(handoff.init.credentials, 'same-origin');
  assert.deepEqual(JSON.parse(handoff.init.body), { userId: '7', tenantId: '10' });

  const exchange = env.fetchCalls[exchangeIndex];
  assert.equal(exchange.init.method, 'POST');
  assert.equal(exchange.init.credentials, 'include');
  assert.deepEqual(JSON.parse(exchange.init.body), { token: 'handoff-token-123' });

  for (const call of env.fetchCalls) {
    assert.ok(!call.url.includes('handoff-token-123'));
    assert.ok(!call.url.includes('handoffToken'));
  }
  assert.ok(!env.fetchCalls.some((c) => c.url === '/ctx/api/hrms/meet' && c.init.method === 'POST'));
});

test('Failed handoff exchange closes the tab and does not navigate to the meeting', async () => {
  const env = await setup();
  env.fetchCalls.length = 0;
  env.setExchangeMode('fail');

  const button = clickJoin(env, 'abc-defg-hij');
  assert.equal(env.opened.length, 1);

  await flush();

  assert.equal(env.opened[0].location.href, '');
  assert.equal(env.opened[0].closed, true);
  assert.equal(button.disabled, false);
  assert.match(env.elements.meetJoinStatus.innerHTML, /Connect exchange failed/);
});

test('Missing meeting code does not open a tab, call handoff or create a meeting', async () => {
  const env = await setup();
  env.fetchCalls.length = 0;
  const openedBefore = env.opened.length;

  const button = clickJoin(env, '');
  await flush();

  assert.equal(env.opened.length, openedBefore);
  assert.equal(button.disabled, false);
  assert.equal(env.fetchCalls.length, 0);
  assert.match(env.elements.meetJoinStatus.innerHTML, /not ready/);
});
