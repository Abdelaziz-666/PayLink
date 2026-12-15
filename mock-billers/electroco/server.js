const http = require('http');
const crypto = require('crypto');

const PORT = process.env.PORT || 8081;
const V2_SECRET = process.env.ELECTROCO_V2_SECRET || 'electroco-v2-secret';

const state = {
  delayMs: 100,
  forceFail: false,
  payments: new Map(),
};

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function readBody(req) {
  return new Promise((resolve) => {
    let data = '';
    req.on('data', (chunk) => (data += chunk));
    req.on('end', () => resolve(data));
  });
}

function sendJson(res, status, payload) {
  res.writeHead(status, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify(payload));
}

function verifyV2Signature(rawBody, signatureHeader) {
  if (!signatureHeader) return false;
  const expected = crypto.createHmac('sha256', V2_SECRET).update(rawBody).digest('hex');
  return signatureHeader === expected;
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);
  const path = url.pathname;

  if (req.method === 'GET' && path === '/health') {
    return sendJson(res, 200, { status: 'UP', biller: 'ELECTROCO' });
  }

  if (req.method === 'POST' && path === '/admin/config') {
    const body = JSON.parse((await readBody(req)) || '{}');
    if (typeof body.delayMs === 'number') state.delayMs = body.delayMs;
    if (typeof body.forceFail === 'boolean') state.forceFail = body.forceFail;
    return sendJson(res, 200, { delayMs: state.delayMs, forceFail: state.forceFail });
  }

  if (req.method === 'GET' && path.startsWith('/api/v1/bills/')) {
    const meterNumber = path.split('/').pop();
    await sleep(meterNumber === '99999999' ? 12000 : state.delayMs);
    if (state.forceFail || meterNumber === '00000000') {
      return sendJson(res, 404, { code: 'ELC_NOT_FOUND', message: 'Meter number not found' });
    }
    return sendJson(res, 200, {
      inquiryRef: `ELC-INQ-${Date.now()}`,
      meterNumber,
      amountEgp: 350.00,
      customerName: 'Sara Ahmed',
    });
  }

  if (req.method === 'POST' && path === '/api/v1/payments') {
    const body = JSON.parse((await readBody(req)) || '{}');
    const meter = body.meterNumber || '';
    await sleep(meter === '99999999' ? 12000 : state.delayMs);

    if (state.forceFail || meter === '00000000') {
      return sendJson(res, 422, { status: 'FAILED', code: 'ELC_REJECTED', message: 'Payment rejected by ElectroCo' });
    }
    const txRef = `ELC-TX-${Date.now()}`;
    const record = { status: 'PAID', billerTxRef: txRef, code: '00', message: 'Payment confirmed', amountEgp: body.amountEgp };
    state.payments.set(body.paymentReference, record);
    return sendJson(res, 200, record);
  }

  if (req.method === 'GET' && path.startsWith('/api/v1/payments/')) {
    const ref = path.split('/').pop();
    const existing = state.payments.get(ref);
    if (!existing) {
      return sendJson(res, 404, { status: 'NOT_FOUND', code: 'ELC_404', message: 'Payment not found' });
    }
    return sendJson(res, 200, existing);
  }

  if (path.startsWith('/api/v2/')) {
    const rawBody = await readBody(req);
    const sig = req.headers['x-electroco-signature'];
    if (!verifyV2Signature(rawBody, sig)) {
      return sendJson(res, 401, { error_code: 'ELC_V2_BAD_SIGNATURE', error_message: 'Invalid or missing HMAC signature' });
    }
    const body = JSON.parse(rawBody || '{}');
    const meterId = body.meter_id || '';
    await sleep(meterId === '99999999' ? 12000 : state.delayMs);

    if (req.method === 'POST' && path === '/api/v2/inquiry') {
      if (state.forceFail || meterId === '00000000') {
        return sendJson(res, 404, { error_code: 'ELC_V2_NOT_FOUND', error_message: 'Meter ID not found' });
      }
      return sendJson(res, 200, {
        inquiry_token: `ELC2-INQ-${Date.now()}`,
        meter_id: meterId,
        due_amount_piasters: 35000, 
      });
    }

    if (req.method === 'POST' && path === '/api/v2/settle') {
      if (state.forceFail || meterId === '00000000') {
        return sendJson(res, 422, { settlement_state: 'DECLINED', error_code: 'ELC_V2_DECLINED', error_message: 'Settlement declined' });
      }
      const txId = `ELC2-TX-${Date.now()}`;
      const record = { settlement_state: 'SETTLED', provider_tx_id: txId, amount_piasters: body.amount_piasters };
      state.payments.set(body.client_ref, record);
      return sendJson(res, 200, record);
    }

    if (req.method === 'POST' && path === '/api/v2/status') {
      const existing = state.payments.get(body.client_ref);
      if (!existing) {
        return sendJson(res, 404, { settlement_state: 'NOT_FOUND', error_code: 'ELC_V2_404', error_message: 'Unknown client_ref' });
      }
      return sendJson(res, 200, existing);
    }
  }

  sendJson(res, 404, { error: 'Endpoint not found' });
});

server.listen(PORT, () => console.log(`ElectroCo Mock Biller running on port ${PORT}`));