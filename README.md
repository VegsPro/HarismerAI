# HarismerAI

Premium Android app for chatting with AI characters. Inspired by Character.AI concepts, built with modern stack and a secure OpenRouter proxy.

**Package:** `com.harismer.ai`  
**Min SDK:** 26 (Android 8.0)  
**Version:** 1.0.0

## Features

- Home with Recommended + Continue chatting
- Discover with search & category filters
- Create your own characters (local)
- Full chat with streaming (SSE), regenerate, clear
- Character memory & context management
- Local Room database (history survives offline)
- Dark / Light / System themes
- Settings for temperature, max tokens, top-p
- Bottom navigation: Home · Discover · Create · Chats · Profile
- Splash / Onboarding

## Architecture

- Kotlin + Jetpack Compose + Material 3
- MVVM + Hilt + Room + DataStore + OkHttp
- Clean separation: UI → ViewModel → Repository → Room / Network
- Backend: Cloudflare Worker proxy → OpenRouter (key never in APK)

## Backend (required for chat)

See `backend/README.md`.

```bash
cd backend
wrangler deploy
wrangler secret put OPENROUTER_API_KEY
wrangler secret put OPENROUTER_MODEL   # e.g. openrouter/free
```

Then set the Worker URL in `app/build.gradle.kts` → `API_BASE_URL` if needed and rebuild.

## Build signed APK

GitHub Actions (`.github/workflows/build-apk.yml`) automatically:

1. Builds release APK
2. Signs with v1 + v2 + v3
3. Uploads artifact
4. Creates GitHub Release

### Required repository secrets

| Secret | Description |
|--------|-------------|
| `KEYSTORE_BASE64` | base64 of `harismer-release.keystore` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `release` |
| `KEY_PASSWORD` | key password |

## Local development

```bash
./gradlew assembleDebug
```

## Security

- OpenRouter API key lives **only** in Cloudflare Worker secrets
- APK contains only the Worker URL
- Chats & characters stored on-device
- Model is fixed by `OPENROUTER_MODEL` secret (app cannot override)

## License

Private / all rights reserved by repository owner.
