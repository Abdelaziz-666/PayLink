const http = require('http');

const PORT = process.env.PORT || 8082;
const BILL_AMOUNT = 250.00;

const state = {
  delayMs: Number(process.env.DEFAULT_DELAY_MS || 2000), 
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

function extractTag(xml, tag) {
  const match = xml.match(new RegExp(`<${tag}>([^<]*)</${tag}>`));
  return match ? match[1].trim() : '';
}

function sendXml(res, status, innerXml) {
  const envelope = `<?xml version="1.0" encoding="UTF-8"?>\n<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body>${innerXml}</soap:Body></soap:Envelope>`;
  res.writeHead(status, { 'Content-Type': 'application/xml' });
  res.end(envelope);
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);

  if (req.method === 'GET' && url.pathname === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({ status: 'UP', biller: 'AQUACO' }));
  }

  if (req.method === 'POST' && url.pathname === '/admin/config') {
    const body = JSON.parse((await readBody(req)) || '{}');
    if (typeof body.delayMs === 'number') state.delayMs = body.delayMs;
    if (typeof body.forceFail === 'boolean') state.forceFail = body.forceFail;
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({ delayMs: state.delayMs, forceFail: state.forceFail }));
  }

  if (req.method === 'POST' && url.pathname === '/soap') {
    const xml = await readBody(req);
    await sleep(state.delayMs);

    if (xml.includes('<BillInquiryRequest>')) {
      const subId = extractTag(xml, 'SubscriptionId');
      if (state.forceFail || subId.startsWith('000000')) {
        return sendXml(res, 200, `<BillInquiryResponse><Status>ERROR</Status><ErrorCode>AQUA_ACCOUNT_SUSPENDED</ErrorCode><ErrorMessage>Water subscription is suspended</ErrorMessage></BillInquiryResponse>`);
      }
      return sendXml(res, 200, `<BillInquiryResponse><Status>OK</Status><WaterInquiryId>AQUA-INQ-${Date.now()}</WaterInquiryId><SubscriptionId>${subId}</SubscriptionId><DueAmount>${BILL_AMOUNT.toFixed(2)}</DueAmount></BillInquiryResponse>`);
    }

    if (xml.includes('<PayWaterBillRequest>')) {
      const subId = extractTag(xml, 'SubscriptionId');
      const clientRef = extractTag(xml, 'ExternalPaymentRef');
      const paidAmount = parseFloat(extractTag(xml, 'PaidAmount'));

      if (state.forceFail || subId.startsWith('000000')) {
        return sendXml(res, 200, `<PayWaterBillResponse><Result>REJECTED</Result><ErrorCode>AQUA_ACCOUNT_SUSPENDED</ErrorCode><ErrorMessage>Subscription blocked by AquaCo</ErrorMessage></PayWaterBillResponse>`);
      }
      if (paidAmount > BILL_AMOUNT) {
        return sendXml(res, 200, `<PayWaterBillResponse><Result>REJECTED</Result><ErrorCode>AQUA_OVERPAYMENT</ErrorCode><ErrorMessage>Payment exceeds due bill amount of ${BILL_AMOUNT.toFixed(2)} EGP</ErrorMessage></PayWaterBillResponse>`);
      }

      const receiptNo = `AQUA-TX-${Date.now()}`;
      state.payments.set(clientRef, { result: 'CONFIRMED', receiptNo });
      return sendXml(res, 200, `<PayWaterBillResponse><Result>CONFIRMED</Result><AquaReceiptNo>${receiptNo}</AquaReceiptNo><ErrorCode>00</ErrorCode><ErrorMessage>Water bill settled</ErrorMessage></PayWaterBillResponse>`);
    }

    if (xml.includes('<QueryPaymentStatusRequest>')) {
      const clientRef = extractTag(xml, 'ExternalPaymentRef');
      const existing = state.payments.get(clientRef);
      if (!existing) {
        return sendXml(res, 200, `<QueryPaymentStatusResponse><Result>NOT_FOUND</Result><ErrorCode>AQUA_404</ErrorCode><ErrorMessage>No payment found</ErrorMessage></QueryPaymentStatusResponse>`);
      }
      return sendXml(res, 200, `<QueryPaymentStatusResponse><Result>CONFIRMED</Result><AquaReceiptNo>${existing.receiptNo}</AquaReceiptNo><ErrorCode>00</ErrorCode><ErrorMessage>Confirmed</ErrorMessage></QueryPaymentStatusResponse>`);
    }
  }

  res.writeHead(404);
  res.end('Not Found');
});

server.listen(PORT, () => console.log(`AquaCo Mock SOAP Biller running on port ${PORT}`));