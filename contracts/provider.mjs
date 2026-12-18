import { Verifier } from '@pact-foundation/pact';
import path from 'node:path';

await new Verifier({
    provider: 'FinovaAPI',
    providerBaseUrl: 'http://localhost:8080',
    pactUrls: [
        path.resolve('pacts/FinovaWeb-FinovaAPI.json')
    ]
}).verifyProvider();
