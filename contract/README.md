# The contract

What every backend must do with an access token, in any language. `cases.json` holds a token for each rule and says
if it must be accepted; `jwks.json` holds the public key. An implementation is finished when it agrees with every case.

A token is accepted only if

1. it is signed with a key of a trusted issuer, using RS256 or ES256 and nothing else;
2. its `iss` is exactly that issuer;
3. its `aud` contains this API's name;
4. it has an `exp` that has not passed, and an `nbf`, if any, that has (60 seconds of clock difference are fine).

The scopes are the words in `scope`; without one there are none. Every refusal is 401 with
`WWW-Authenticate: Bearer error="invalid_token"` and a problem detail that does not say which rule failed. A missing
scope is 403 with `insufficient_scope`.

`node contract/generate.mjs` writes both files again with a new key. The private key is never saved.
