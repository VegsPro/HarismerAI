# HarismerAI Backend (Cloudflare Worker)

Secure proxy that keeps your OpenRouter API key off the device.

## Deploy

```bash
cd backend
npm i -g wrangler
wrangler login
wrangler deploy
wrangler secret put OPENROUTER_API_KEY
# paste: sk-or-v1-...
wrangler secret put OPENROUTER_MODEL
# paste: openrouter/free
```

After deploy you get a URL like:
`https://harismer-ai-proxy.<your-subdomain>.workers.dev`

Update `API_BASE_URL` in `app/build.gradle.kts` if the subdomain differs, then rebuild the app.

## Endpoints

- `GET /health` — status + configured model name
- `POST /v1/chat/completions` — OpenAI-compatible, supports `stream: true` (SSE)

## Security notes

- Key never leaves the Worker
- Model is fixed by secret (app cannot change it)
- Basic payload size / message count limits
- CORS open for mobile clients
