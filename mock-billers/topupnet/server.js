const http = require('http');

const PORT = process.env.PORT || 8083;

const state = {
  callbackDelayMs: Number(process.env.CALLBACK_DELAY_MS || 2000),
  forceFail: false,
  duplicateCallback: false,
  topups: new Map(),
};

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

async function deliverCallback(callbackUrl, payload) {
  try {
    const resp = await fetch(callbackUrl, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    console.log(`Callback sent to ${callbackUrl} -> HTTP ${resp.status}`);
  } catch (err) {
    console.error(`Failed to send callback to ${callbackUrl}:`, err.message);
  }
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);
  const path = url.pathname;

  if (req.method === 'GET' && path === '/health') {
    return sendJson(res, 200, { status: 'UP', biller: 'TOPUPNET' });
  }

  if (req.method === 'POST' && path === '/admin/config') {
    const body = JSON.parse((await readBody(req)) || '{}');
    if (typeof body.callbackDelayMs === 'number') state.callbackDelayMs = body.callbackDelayMs;
    if (typeof body.forceFail === 'boolean') state.forceFail = body.forceFail;
    if (typeof body.duplicateCallback === 'boolean') state.duplicateCallback = body.duplicateCallback;
    return sendJson(res, 200, {
      callbackDelayMs: state.callbackDelayMs,
      forceFail: state.forceFail,
      duplicateCallback: state.duplicateCallback,
    });
  }

  if (req.method === 'POST' && path === '/api/v1/topups') {
    const body = JSON.parse((await readBody(req)) || '{}');
    const providerRef = `TUN-TX-${Date.now()}`;
    const mobile = body.mobileNumber || '';
    const shouldFail = state.forceFail || mobile === '01000000000';
    const shouldDuplicate = state.duplicateCallback || mobile === '01099999999';

    state.topups.set(body.paymentReference, { status: 'PENDING', providerRef });

    if (body.callbackUrl) {
      const eventId = `TUN-EVT-${Date.now()}`;
      const callbackPayload = {
        eventId,
        paymentReference: body.paymentReference,
        providerRef,
        status: shouldFail ? 'FAILED' : 'SUCCESS',
        reason: shouldFail ? 'Subscriber line inactive' : 'Mobile recharge completed',
      };

      setTimeout(async () => {
        state.topups.set(body.paymentReference, {
          status: callbackPayload.status,
          providerRef,
          reason: callbackPayload.reason,
        });
        await deliverCallback(body.callbackUrl, callbackPayload);
        if (shouldDuplicate) {
          await deliverCallback(body.callbackUrl, callbackPayload);
        }
      }, state.callbackDelayMs);
    }

    return sendJson(res, 202, {
      status: 'ACCEPTED',
      providerRef,
      message: 'Top-up accepted for asynchronous processing',
    });
  }

  if (req.method === 'GET' && path.startsWith('/api/v1/topups/')) {
    const ref = path.split('/').pop();
    const existing = state.topups.get(ref);
    if (!existing) {
      return sendJson(res, 404, { status: 'NOT_FOUND', message: 'Top-up reference not found' });
    }
    return sendJson(res, 200, existing);
  }

  sendJson(res, 404, { error: 'Endpoint not found' });
});

server.listen(PORT, () => console.log(`TopUpNet Mock Async Biller running on port ${PORT}`));