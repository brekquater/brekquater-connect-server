// Writes cases.json and jwks.json with new keys. The private keys are thrown away. Run: node contract/generate.mjs
import { createHmac, generateKeyPairSync, sign } from 'node:crypto';
import { writeFileSync } from 'node:fs';

const issuer = 'https://id.example.test/realms/apps';
const audience = 'orders-api';
const LATER = 4102444800; // 2100-01-01
const pair = () => generateKeyPairSync('ec', { namedCurve: 'P-256' });
const [known, unknown] = [pair(), pair()];
const jwk = { ...known.publicKey.export({ format: 'jwk' }), kid: 'known', use: 'sig', alg: 'ES256' };
const b64 = (value) => Buffer.from(typeof value === 'string' ? value : JSON.stringify(value)).toString('base64url');
const token = (claims, { key = known.privateKey, header = {} } = {}) => {
  const body = `${b64({ alg: 'ES256', typ: 'JWT', kid: 'known', ...header })}.${b64(claims)}`;
  return `${body}.${sign('sha256', Buffer.from(body), { key, dsaEncoding: 'ieee-p1363' }).toString('base64url')}`;
};
const good = { iss: issuer, aud: [audience], sub: 'user-1', iat: 1700000000, exp: LATER, scope: 'orders.read orders.write' };
const without = (name) => Object.fromEntries(Object.entries(good).filter(([key]) => key !== name));

const valid = token(good);
const [head, , signature] = valid.split('.');
const hmacBody = `${b64({ alg: 'HS256', typ: 'JWT', kid: 'known' })}.${b64(good)}`;
const accept = (scopes) => ({ accepted: true, subject: 'user-1', scopes });
const refuse = { accepted: false };

const cases = [
  { name: 'a valid token', token: valid, ...accept(['orders.read', 'orders.write']) },
  { name: 'one of several audiences', token: token({ ...good, aud: ['other-api', audience] }), ...accept(['orders.read', 'orders.write']) },
  { name: 'the audience as plain text', token: token({ ...good, aud: audience }), ...accept(['orders.read', 'orders.write']) },
  { name: 'no scopes at all', token: token(without('scope')), ...accept([]) },
  { name: 'expired', token: token({ ...good, exp: 1700000600 }), ...refuse },
  { name: 'not valid yet', token: token({ ...good, nbf: LATER - 1 }), ...refuse },
  { name: 'made for another API', token: token({ ...good, aud: ['other-api'] }), ...refuse },
  { name: 'made for no API', token: token(without('aud')), ...refuse },
  { name: 'from another issuer', token: token({ ...good, iss: 'https://evil.example.test' }), ...refuse },
  { name: 'without an issuer', token: token(without('iss')), ...refuse },
  { name: 'never expires', token: token(without('exp')), ...refuse },
  { name: 'signed by somebody else', token: token(good, { key: unknown.privateKey }), ...refuse },
  { name: 'changed after signing', token: `${head}.${b64({ ...good, sub: 'admin' })}.${signature}`, ...refuse },
  { name: 'not signed', token: `${b64({ alg: 'none', typ: 'JWT' })}.${b64(good)}.`, ...refuse },
  { name: 'signed with the public key as a password', token: `${hmacBody}.${createHmac('sha256', JSON.stringify(jwk)).update(hmacBody).digest('base64url')}`, ...refuse },
  { name: 'not a token', token: 'hello', ...refuse },
];
const write = (name, value) => writeFileSync(new URL(name, import.meta.url), JSON.stringify(value, null, 2) + '\n');
write('cases.json', { issuer, audience, cases });
write('jwks.json', { keys: [jwk] });
