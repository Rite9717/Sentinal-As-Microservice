# Sentinal Operator Console

Focused React console for registering an operator, reviewing Recovery Proof, and approving, rejecting, or cancelling remediation tasks.

## Run locally

1. Start auth-service, remediation-service, and api-gateway.
2. Copy `.env.example` to `.env.local` only if the gateway is not at `http://localhost:8080`.
3. Install dependencies with `npm install`.
4. Start the console with `npm run dev`.

The console runs at `http://localhost:5173` and communicates only through the API gateway.

## Verification

```bash
npm test
npm run build
```

JWTs are retained in React memory only. Reloading or closing the page ends the frontend session.
