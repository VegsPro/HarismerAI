/**
 * HarismerAI — Cloudflare Worker proxy for OpenRouter
 *
 * Secrets (wrangler secret put ...):
 *   OPENROUTER_API_KEY
 *   OPENROUTER_MODEL   (e.g. openrouter/free  or  openai/gpt-4o-mini)
 *
 * Deploy:
 *   npx wrangler deploy
 *   npx wrangler secret put OPENROUTER_API_KEY
 *   npx wrangler secret put OPENROUTER_MODEL
 */

const OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";

export default {
  async fetch(request, env, ctx) {
    // CORS
    if (request.method === "OPTIONS") {
      return new Response(null, {
        headers: corsHeaders()
      });
    }

    const url = new URL(request.url);

    if (url.pathname === "/health") {
      return json({ status: "ok", model: env.OPENROUTER_MODEL || "not-set" });
    }

    if (url.pathname === "/v1/chat/completions" && request.method === "POST") {
      return handleChat(request, env);
    }

    return json({ error: "Not found" }, 404);
  }
};

async function handleChat(request, env) {
  if (!env.OPENROUTER_API_KEY) {
    return json({ error: "OPENROUTER_API_KEY not configured" }, 500);
  }
  if (!env.OPENROUTER_MODEL) {
    return json({ error: "OPENROUTER_MODEL not configured" }, 500);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return json({ error: "Invalid JSON" }, 400);
  }

  // Basic abuse protection
  if (!Array.isArray(body.messages) || body.messages.length === 0) {
    return json({ error: "messages required" }, 400);
  }
  if (body.messages.length > 40) {
    return json({ error: "Too many messages" }, 400);
  }
  const totalChars = JSON.stringify(body.messages).length;
  if (totalChars > 100_000) {
    return json({ error: "Payload too large" }, 400);
  }

  const payload = {
    model: env.OPENROUTER_MODEL,
    messages: body.messages,
    temperature: clamp(body.temperature, 0, 2, 0.8),
    max_tokens: clamp(body.max_tokens, 1, 4096, 1024),
    top_p: clamp(body.top_p, 0, 1, 0.95),
    stream: body.stream !== false
  };

  const upstream = await fetch(OPENROUTER_URL, {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${env.OPENROUTER_API_KEY}`,
      "Content-Type": "application/json",
      "HTTP-Referer": "https://harismer.ai",
      "X-Title": "HarismerAI"
    },
    body: JSON.stringify(payload)
  });

  if (!upstream.ok) {
    const errText = await upstream.text();
    return new Response(errText, {
      status: upstream.status,
      headers: { ...corsHeaders(), "Content-Type": "application/json" }
    });
  }

  // Stream passthrough
  if (payload.stream) {
    return new Response(upstream.body, {
      status: 200,
      headers: {
        ...corsHeaders(),
        "Content-Type": "text/event-stream",
        "Cache-Control": "no-cache",
        "Connection": "keep-alive"
      }
    });
  }

  const data = await upstream.text();
  return new Response(data, {
    status: 200,
    headers: { ...corsHeaders(), "Content-Type": "application/json" }
  });
}

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Access-Control-Max-Age": "86400"
  };
}

function json(obj, status = 200) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { ...corsHeaders(), "Content-Type": "application/json" }
  });
}

function clamp(v, min, max, def) {
  const n = Number(v);
  if (Number.isNaN(n)) return def;
  return Math.min(max, Math.max(min, n));
}
