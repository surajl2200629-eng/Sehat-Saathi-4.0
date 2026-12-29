# Secure Cloud Backend Deployment (Google Cloud Run)

Once deployed, your personal computer does **NOT** need to stay switched on.

## Environment Variables (Configure in Cloud Run Secrets — NEVER inside APK)
- `GEMINI_API_KEY`: Your Gemini API key
- `OPENAI_API_KEY`: Optional OpenAI key if you want OpenAI fallback/switching
- `PORT`: Automatically provided by Cloud Run (default 3000)

## Deploy Command
```bash
gcloud run deploy sehat-saathi-backend \
  --source . \
  --region asia-south1 \
  --allow-unauthenticated \
  --set-secrets GEMINI_API_KEY=GEMINI_API_KEY:latest
```

Copy the resulting `https://...run.app` URL into Android Studio's `local.properties`:
```properties
BACKEND_BASE_URL=https://sehat-saathi-backend-xxxx.a.run.app
```
