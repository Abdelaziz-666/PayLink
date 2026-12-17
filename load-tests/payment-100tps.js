import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const ELECTROCO_BILLER_ID = '11111111-1111-1111-1111-111111111101';
const ELECTROCO_SERVICE_ID = '22222222-2222-2222-2222-222222222201';
const CUSTOMER_POOL_SIZE = 1500; // <= 5 payments per customer in 60s (avoids velocity block)

export const options = {
  setupTimeout: '180s',
  scenarios: {
    sustained_100_tps: {
      executor: 'constant-arrival-rate',
      rate: 100,
      timeUnit: '1s',
      duration: '60s',
      preAllocatedVUs: 120,
      maxVUs: 300,
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<2000'],
  },
};

export function setup() {
  const customers = [];
  const runTag = Date.now();
  const headers = { 'Content-Type': 'application/json' };

  for (let i = 0; i < CUSTOMER_POOL_SIZE; i++) {
    const phone = '010' + String(10000000 + ((runTag + i) % 89999999));
    const regRes = http.post(
      `${BASE_URL}/api/v1/auth/register/customer`,
      JSON.stringify({
        firstName: 'Load',
        lastName: `User${i}`,
        phoneNumber: phone,
        email: `load.${runTag}.${i}@paylink.eg`,
        password: 'StrongPass#2026',
      }),
      { headers }
    );

    if (regRes.status !== 201) {
      continue;
    }

    const reg = regRes.json();
    const topupRes = http.post(
      `${BASE_URL}/api/v1/wallets/${reg.walletId}/top-ups`,
      JSON.stringify({
        initiatedByUserId: reg.userId,
        fundingChannel: 'BANK_CARD',
        amountEgp: 2000.00,
        externalReference: `LOAD-TOPUP-${runTag}-${i}`,
      }),
      { headers }
    );

    if (topupRes.status === 201) {
      customers.push({ userId: reg.userId, walletId: reg.walletId });
    }
  }

  if (customers.length === 0) {
    throw new Error('Failed to seed any customers in setup()');
  }
  console.log(`Seeded ${customers.length} funded customers for 100 TPS test.`);
  return { customers, runTag };
}

export default function (data) {
  const idx = exec.scenario.iterationInTest % data.customers.length;
  const customer = data.customers[idx];
  const idempKey = `LOAD-${data.runTag}-${__VU}-${__ITER}`;

  const payload = JSON.stringify({
    customerId: customer.userId,
    initiatedByUserId: customer.userId,
    agentId: null,
    billerId: ELECTROCO_BILLER_ID,
    serviceId: ELECTROCO_SERVICE_ID,
    serviceCode: 'ELEC_POSTPAID',
    inquiryId: null,
    channel: 'APP',
    cashCollected: false,
    billerAccountRef: '12345678',
    inputPayload: { meter_number: '12345678' },
    principalAmountEgp: 50.00,
  });

  const res = http.post(`${BASE_URL}/api/v1/payments`, payload, {
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': idempKey,
    },
  });

  check(res, {
    'payment status is 201': (r) => r.status === 201,
    'payment state is COMPLETED': (r) => r.json('state') === 'COMPLETED',
  });
}