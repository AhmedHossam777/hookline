import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { Rate, Trend } from 'k6/metrics';

const run = __ENV.CASE || 'fast';
if (!['fast', 'fail', 'slow', 'limited'].includes(run)) {
  throw new Error('Use CASE=fast, fail, slow or limited');
}
const wanted = run === 'limited' ? 'SLOW' : run.toUpperCase();
const workers = run === 'limited' ? 2 : 8;
const receiver = 'http://127.0.0.1:8081';
const producer = 'http://127.0.0.1:8080/events';
const targets = 'http://127.0.0.1:8082/internal/targets?type=lab.chaos.paid';
const producerMs = new Trend('producer_ms', true);
const bothOk = new Rate('both_receivers_ok');

export const options = {
  scenarios: {
    orders: {
      executor: 'constant-arrival-rate',
      rate: 6,
      timeUnit: '1s',
      duration: '10s',
      preAllocatedVUs: workers,
      maxVUs: workers,
      gracefulStop: '10s',
    },
  },
  thresholds: {
    checks: ['rate==1'],
    both_receivers_ok: ['rate==1'],
    producer_ms: ['p(95)<500'],
    dropped_iterations: ['count==0'],
  },
};

function read(url) {
  const response = http.get(url, { timeout: '3s', redirects: 0 });
  if (response.status !== 200) {
    throw new Error('Setup GET failed: ' + url + ' HTTP ' + response.status);
  }
  return response.json();
}

export function setup() {
  const a = read(receiver + '/lab/receivers/accounting');
  const w = read(receiver + '/lab/receivers/warehouse');
  if (a?.mode !== wanted || w?.mode !== 'FAST') {
    throw new Error('Expected accounting=' + wanted + ' and warehouse=FAST');
  }
  const rows = read(targets);
  if (!Array.isArray(rows) || rows.length !== 2 ||
      rows[0]?.subscriptionId !== 'chaos-01' ||
      rows[0]?.targetUrl !== receiver + '/hooks/accounting' ||
      rows[1]?.subscriptionId !== 'chaos-02' ||
      rows[1]?.targetUrl !== receiver + '/hooks/warehouse') {
    throw new Error('Check the two lab.chaos.paid subscriptions and their order');
  }
  const prefix = 'k6-' + run + '-' + Date.now() + '-';
  console.log('First event ID: ' + prefix + '0');
  return { prefix };
}

export default function ({ prefix }) {
  const index = exec.scenario.iterationInTest;
  const id = prefix + index;
  const response = http.post(producer, JSON.stringify({
    id,
    eventType: 'lab.chaos.paid',
    payload: { orderId: index },
  }), {
    headers: { 'Content-Type': 'application/json' },
    timeout: '8s',
    redirects: 0,
  });
  producerMs.add(response.timings.duration);

  let report;
  try {
    report = response.json();
  } catch (_) {
    report = null;
  }
  const rows = report?.receipts;
  const complete = response.status === 200 &&
    report?.eventId === id && report?.state === 'ATTEMPTS_RECORDED' &&
    Array.isArray(rows) && rows.length === 2 &&
    rows[0]?.subscriptionId === 'chaos-01' && rows[1]?.subscriptionId === 'chaos-02';
  check(response, {
    'expected report and statuses': () => complete &&
      rows[0].statusCode === (run === 'fail' ? 503 : 204) &&
      rows[1].statusCode === 204,
  });
  bothOk.add(complete && rows.every(r =>
    Number.isInteger(r.statusCode) && r.statusCode >= 200 && r.statusCode < 300));
}
