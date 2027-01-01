// Basic load testing
// import http from 'k6/http';
// import { check } from 'k6';

// export const options = {
//   vus: 20,          // 20 virtual users
//   duration: '15s',  // run for 15 seconds
// };

// const PRODUCT_ID = __ENV.PRODUCT_ID || '2';

// export default function () {
//   const res = http.get(`http://localhost:8080/api/products/${PRODUCT_ID}`);
//   check(res, { 'status is 200': (r) => r.status === 200 });
// }



import http from 'k6/http';
import { check } from 'k6';

export const options = {
  // Gradually increase traffic instead of starting all users at once
  stages: [
    { duration: '10s', target: 20 },
    { duration: '20s', target: 50 },
    { duration: '30s', target: 100 },
    { duration: '60s', target: 100 },
    { duration: '10s', target: 0 },
  ],

  // Performance targets
  thresholds: {
    http_req_failed: ['rate<0.01'],       // Less than 1% failures
    checks: ['rate>0.99'],                // More than 99% checks pass
    http_req_duration: [
      'p(95)<500',                        // 95% requests under 500ms
      'p(99)<1000',                       // 99% requests under 1 second
    ],
  },

  // Include useful latency statistics
  summaryTrendStats: [
    'avg',
    'min',
    'med',
    'max',
    'p(90)',
    'p(95)',
    'p(99)',
  ],
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const PRODUCT_ID = __ENV.PRODUCT_ID || '2';

export default function () {
  const url = `${BASE_URL}/api/products/${PRODUCT_ID}`;

  const res = http.get(url, {
    tags: {
      endpoint: 'get_product',
    },
  });

  // Validate HTTP response
  const isJson = (res.headers['Content-Type'] || '')
    .includes('application/json');

  let validJson = false;

  if (isJson && res.status === 200) {
    try {
      const body = res.json();
      validJson = body !== null && typeof body === 'object';
    } catch (e) {
      validJson = false;
    }
  }

  check(res, {
    'status is 200': (r) => r.status === 200,
    'response is JSON': () => isJson,
    'response body is not empty': (r) => r.body !== null && r.body.length > 0,
    'response contains valid JSON object': () => validJson,
    'response time below 500ms': (r) => r.timings.duration < 500,
  });
}
