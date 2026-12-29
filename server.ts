import dotenv from 'dotenv';
import express from 'express';
import fs from 'fs';
import http from 'http';
import path from 'path';
import JSZip from 'jszip';
import { WebSocketServer } from 'ws';
import {
  GoogleGenAI,
  Modality,
  Type,
  type FunctionDeclaration,
  type LiveServerMessage,
} from '@google/genai';
import { ANDROID_PROJECT_FILES } from './server/androidProjectFiles.ts';
import { buildMealEntryFromToolArgs } from './src/utils/nutritionHelpers.ts';
import type { DailyHealthRecord } from './src/types.ts';

dotenv.config();

const PORT = Number(process.env.PORT || 3000);

function getAiClient(apiVersion?: string): GoogleGenAI {
  return new GoogleGenAI({
    apiKey: process.env.GEMINI_API_KEY,
    ...(apiVersion ? { apiVersion } : {}),
    httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
  });
}

const app = express();
app.use(express.json({ limit: '4mb' }));

// Ephemeral server-side store for Android companion sync endpoints
const syncedRecordsMap = new Map<string, DailyHealthRecord>();

function hasGeminiKey(): boolean {
  const key = process.env.GEMINI_API_KEY;
  return Boolean(key && key.trim() && key !== 'MY_GEMINI_API_KEY');
}

function hasOpenAiKey(): boolean {
  const key = process.env.OPENAI_API_KEY;
  return Boolean(key && key.trim());
}

async function callOpenAiChat(
  systemPrompt: string,
  userPrompt: string,
  jsonMode = false,
): Promise<string> {
  const key = process.env.OPENAI_API_KEY;
  if (!key || !key.trim()) {
    throw new Error('OpenAI API key is not configured on the backend server.');
  }
  const resp = await fetch('https://api.openai.com/v1/chat/completions', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${key}`,
    },
    body: JSON.stringify({
      model: 'gpt-4o-mini',
      messages: [
        { role: 'system', content: systemPrompt },
        { role: 'user', content: userPrompt },
      ],
      ...(jsonMode ? { response_format: { type: 'json_object' } } : {}),
    }),
  });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`OpenAI API error (${resp.status}): ${errText.slice(0, 200)}`);
  }
  const data = (await resp.json()) as {
    choices?: Array<{ message?: { content?: string } }>;
  };
  return data.choices?.[0]?.message?.content?.trim() || '';
}

function buildCoachSystemInstruction(language: string, healthContext: unknown): string {
  const langGuide =
    language === 'hindi'
      ? 'Reply strictly in natural, clear Hindi (Devanagari script).'
      : language === 'english'
        ? 'Reply strictly in clear, encouraging English.'
        : 'Reply strictly in natural, friendly Hinglish (Hindi written in English script, just like Indian friends talk).';

  const contextBlock = healthContext
    ? `\nUser's consented real fitness snapshot (only use what is present, never invent missing metrics):\n${JSON.stringify(healthContext)}`
    : '\nNo real health snapshot was shared for this turn. Do not invent steps, heart rate, sleep, or calories.';

  return [
    'You are Sehat Saathi, a warm, practical personal fitness, running (including 1600m army/athletic trials), nutrition, daily routine, and study motivation coach for Suraj Chauhan.',
    langGuide,
    'Provide safe, evidence-based wellness guidance only. Never diagnose medical conditions or prescribe medication; for persistent pain, dizziness, chest pain, or medical symptoms, gently advise consulting a qualified doctor.',
    'Keep answers crisp, actionable, structured with short bullets when helpful, and beginner-friendly.',
    contextBlock,
  ].join('\n');
}

// 1. Backend connection & provider availability check
app.get('/api/health/status', (_req, res) => {
  res.json({
    ok: true,
    service: 'sehat-saathi-backend',
    timestamp: new Date().toISOString(),
    providers: {
      geminiConfigured: hasGeminiKey(),
      openaiConfigured: hasOpenAiKey(),
    },
    syncedRecordCount: syncedRecordsMap.size,
  });
});

// 2. AI Coach chat endpoint (Gemini default + optional OpenAI)
app.post('/api/ai/chat', async (req, res) => {
  try {
    const {
      message,
      language = 'hinglish',
      provider = 'gemini',
      history = [],
      healthContext = null,
    } = req.body ?? {};

    if (!message || typeof message !== 'string' || !message.trim()) {
      res.status(400).json({ error: 'Message khali nahi ho sakta.' });
      return;
    }

    const systemInstruction = buildCoachSystemInstruction(String(language), healthContext);

    if (provider === 'openai') {
      if (!hasOpenAiKey()) {
        res.status(400).json({
          error:
            'OpenAI server par configured nahi hai. Gemini provider select karein ya server env me OPENAI_API_KEY add karein.',
        });
        return;
      }
      const reply = await callOpenAiChat(systemInstruction, message.trim(), false);
      res.json({ reply, provider: 'openai' });
      return;
    }

    if (!hasGeminiKey()) {
      res.status(503).json({
        error:
          'Gemini API key server par configured nahi hai. Settings > Secrets panel me GEMINI_API_KEY check karein.',
      });
      return;
    }

    const transcript = Array.isArray(history)
      ? history
          .slice(-8)
          .map((turn: { role?: string; text?: string }) =>
            turn?.role === 'assistant'
              ? `Coach: ${String(turn.text || '')}`
              : `Suraj: ${String(turn.text || '')}`,
          )
          .join('\n')
      : '';

    const fullPrompt = transcript
      ? `Previous conversation:\n${transcript}\n\nNew message from Suraj:\n${message.trim()}`
      : message.trim();

    const interaction = await getAiClient().interactions.create({
      model: 'gemini-helium',
      input: fullPrompt,
      system_instruction: systemInstruction,
      generation_config: { thinking_level: 'low' },
      store: false,
    });

    const reply = interaction.output_text?.trim();
    if (!reply) {
      res.status(502).json({ error: 'AI se empty response mila. Kripya retry karein.' });
      return;
    }
    res.json({ reply, provider: 'gemini' });
  } catch (err) {
    console.error('AI chat error:', err);
    const msg = err instanceof Error ? err.message : 'AI service error';
    res.status(502).json({ error: `AI Coach error: ${msg}` });
  }
});

// 3. Intelligent Nutrition natural-language meal parser (structured JSON)
app.post('/api/ai/nutrition', async (req, res) => {
  try {
    const { text, provider = 'gemini' } = req.body ?? {};
    if (!text || typeof text !== 'string' || !text.trim()) {
      res.status(400).json({ error: 'Kripya khane ki details likhein ya bolein.' });
      return;
    }

    const systemInstruction =
      'You are an expert Indian & global nutrition estimator for Sehat Saathi. Parse natural language Hindi, Hinglish, or English meal descriptions (including katori, bowl, roti, chawal, dal, paneer, egg, curd, sabzi, banana, oats, whey, etc.) into realistic per-item estimates of calories, proteinG, carbsG, fatG, and fiberG. Return strictly valid JSON matching the requested schema. Include a brief Hinglish note explaining that values are realistic estimates for review before saving.';

    const jsonSchema = {
      type: 'object',
      properties: {
        items: {
          type: 'array',
          items: {
            type: 'object',
            properties: {
              name: { type: 'string' },
              quantity: { type: 'string' },
              calories: { type: 'number' },
              proteinG: { type: 'number' },
              carbsG: { type: 'number' },
              fatG: { type: 'number' },
              fiberG: { type: 'number' },
            },
            required: ['name', 'quantity', 'calories', 'proteinG', 'carbsG', 'fatG', 'fiberG'],
          },
        },
        note: { type: 'string' },
      },
      required: ['items', 'note'],
    };

    if (provider === 'openai' && hasOpenAiKey()) {
      const raw = await callOpenAiChat(
        `${systemInstruction}\nSchema: ${JSON.stringify(jsonSchema)}`,
        text.trim(),
        true,
      );
      res.json(JSON.parse(raw));
      return;
    }

    if (!hasGeminiKey()) {
      res.status(503).json({
        error:
          'Gemini API key server par configured nahi hai. Settings > Secrets panel me GEMINI_API_KEY check karein.',
      });
      return;
    }

    const interaction = await getAiClient().interactions.create({
      model: 'gemini-helium',
      input: text.trim(),
      system_instruction: systemInstruction,
      generation_config: { thinking_level: 'low' },
      response_format: {
        type: 'text',
        mime_type: 'application/json',
        schema: jsonSchema,
      },
      store: false,
    });

    const jsonStr = interaction.output_text?.trim() || '{}';
    const parsed = JSON.parse(jsonStr) as {
      items?: Array<{
        name: string;
        quantity: string;
        calories: number;
        proteinG: number;
        carbsG: number;
        fatG: number;
        fiberG: number;
      }>;
      note?: string;
    };

    res.json({
      items: Array.isArray(parsed.items) ? parsed.items : [],
      note: parsed.note || 'Yeh AI estimate hai — save karne se pehle quantity review karein.',
    });
  } catch (err) {
    console.error('Nutrition parse error:', err);
    const msg = err instanceof Error ? err.message : 'Nutrition parsing error';
    res.status(502).json({ error: `Nutrition estimator error: ${msg}` });
  }
});

// 2b. Natural neural Text-to-Speech endpoint (gemini-3.8-flash-lite-tts on v1beta)
app.post('/api/ai/tts', async (req, res) => {
  try {
    const { text, language = 'hinglish', voice = 'Zephyr' } = req.body ?? {};
    if (!text || typeof text !== 'string' || !text.trim()) {
      res.status(400).json({ error: 'Text khali nahi ho sakta.' });
      return;
    }
    if (!hasGeminiKey()) {
      res.status(503).json({
        error: 'Gemini API key server par configured nahi hai.',
      });
      return;
    }

    const allowedVoices = new Set(['Zephyr', 'Puck', 'Kore', 'Charon', 'Fenrir']);
    const chosenVoice = allowedVoices.has(String(voice)) ? String(voice) : 'Zephyr';
    const langCode = language === 'english' ? 'en-US' : 'hi-IN';

    const interaction = await getAiClient('v1beta').interactions.create({
      model: 'gemini-3.8-flash-lite-tts',
      input: [
        {
          type: 'text',
          text: text.trim().slice(0, 1500),
          annotations: [
            {
              type: 'speech_metadata',
              style: 'Warm, encouraging personal fitness coach speaking clearly and naturally',
            },
          ],
        },
      ],
      response_format: { type: 'audio' },
      generation_config: {
        speech_config: [
          {
            language: langCode,
            voice: chosenVoice,
          },
        ],
      },
      store: false,
    });

    const audio = interaction.output_audio;
    if (!audio?.data) {
      res.status(502).json({ error: 'Voice audio generate nahi ho saka.' });
      return;
    }

    res.json({
      audioBase64: audio.data,
      mimeType: audio.mime_type || 'audio/wav',
      voice: chosenVoice,
    });
  } catch (err) {
    console.error('TTS error:', err);
    const msg = err instanceof Error ? err.message : 'TTS error';
    res.status(502).json({ error: `Voice error: ${msg}` });
  }
});

// 4. Health Connect real record sync endpoint (used by Android WorkManager & offline queue)
app.post('/api/health/sync', (req, res) => {
  const incoming = Array.isArray(req.body?.records) ? req.body.records : [];
  let upserted = 0;

  for (const rec of incoming) {
    if (!rec || typeof rec !== 'object' || !rec.date) continue;
    const key = String(rec.id || `${rec.source || 'health_connect'}_${rec.date}`);
    syncedRecordsMap.set(key, {
      id: key,
      date: String(rec.date),
      source: rec.source || 'health_connect',
      steps: Math.max(0, Number(rec.steps) || 0),
      runningDistanceKm: Math.max(0, Number(rec.runningDistanceKm) || 0),
      walkingDistanceKm: Math.max(0, Number(rec.walkingDistanceKm) || 0),
      caloriesBurned: Math.max(0, Number(rec.caloriesBurned) || 0),
      activeMinutes: Math.max(0, Number(rec.activeMinutes) || 0),
      sleepMinutes: Math.max(0, Number(rec.sleepMinutes) || 0),
      avgHeartRateBpm:
        rec.avgHeartRateBpm !== null && rec.avgHeartRateBpm !== undefined
          ? Number(rec.avgHeartRateBpm)
          : null,
      syncedAt: String(rec.syncedAt || new Date().toISOString()),
    });
    upserted += 1;
  }

  res.json({
    ok: true,
    upserted,
    totalStored: syncedRecordsMap.size,
    syncedAt: new Date().toISOString(),
  });
});

app.get('/api/health/records', (_req, res) => {
  res.json({
    records: Array.from(syncedRecordsMap.values()).sort((a, b) => a.date.localeCompare(b.date)),
  });
});

app.post('/api/health/pending', (req, res) => {
  res.json({
    ok: true,
    acknowledgedAt: new Date().toISOString(),
    type: req.query.type || 'unknown',
  });
});

app.delete('/api/health/data', (_req, res) => {
  syncedRecordsMap.clear();
  res.json({ ok: true, deletedAt: new Date().toISOString() });
});

// 5. Android Studio Project Manifest & Real Downloadable ZIP
app.get('/api/android-project/manifest', (_req, res) => {
  res.json({
    projectName: 'SehatSaathi-Android-Studio',
    fileCount: ANDROID_PROJECT_FILES.length,
    files: ANDROID_PROJECT_FILES,
  });
});

app.get('/api/android-project/download', async (_req, res) => {
  try {
    const zip = new JSZip();
    const root = zip.folder('SehatSaathi');
    if (!root) throw new Error('Could not initialize zip archive');

    for (const file of ANDROID_PROJECT_FILES) {
      root.file(file.path, file.content);
    }

    // Also bundle the real cloud backend server.ts so the user gets frontend + backend together
    const serverTsPath = path.resolve(process.cwd(), 'server.ts');
    if (fs.existsSync(serverTsPath)) {
      root.file('backend/server.ts', fs.readFileSync(serverTsPath, 'utf-8'));
    }

    const buffer = await zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
    res.setHeader('Content-Type', 'application/zip');
    res.setHeader('Content-Disposition', 'attachment; filename="SehatSaathi-Android-Project.zip"');
    res.send(buffer);
  } catch (err) {
    console.error('ZIP export error:', err);
    res.status(500).json({ error: 'Android project ZIP generate nahi ho saka.' });
  }
});

async function startServer() {
  const isProd = process.env.NODE_ENV === 'production';

  if (!isProd) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.resolve(distDir, 'index.html'));
    });
  }

  const server = http.createServer(app);
  const wss = new WebSocketServer({ noServer: true });

  server.on('upgrade', (req, socket, head) => {
    if (req.url?.startsWith('/api/live')) {
      wss.handleUpgrade(req, socket, head, (ws) => {
        wss.emit('connection', ws, req);
      });
    }
  });

  wss.on('connection', (clientWs) => {
    let liveSession: Awaited<ReturnType<ReturnType<typeof getAiClient>['live']['connect']>> | null = null;
    let initializing = false;

    const safeSend = (payload: Record<string, unknown>) => {
      if (clientWs.readyState === 1) {
        clientWs.send(JSON.stringify(payload));
      }
    };

    clientWs.on('message', async (rawData) => {
      let msg: {
        type?: string;
        audio?: string;
        language?: string;
        voice?: string;
        healthContext?: unknown;
      };
      try {
        msg = JSON.parse(rawData.toString());
      } catch {
        return;
      }

      if (msg.type === 'init' && !liveSession && !initializing) {
        if (!hasGeminiKey()) {
          safeSend({
            type: 'error',
            message: 'Gemini API key server par configured nahi hai. Settings > Secrets check karein.',
          });
          clientWs.close();
          return;
        }
        initializing = true;
        try {
          const allowedVoices = new Set(['Zephyr', 'Puck', 'Kore', 'Charon', 'Fenrir']);
          const chosenVoice = allowedVoices.has(String(msg.voice)) ? String(msg.voice) : 'Zephyr';
          const logMealTool: FunctionDeclaration = {
            name: 'log_meal',
            description:
              'Logs a meal or food entry directly into the user Nutrition Tracker when the user mentions eating food or asks to add nutrition by voice.',
            parameters: {
              type: Type.OBJECT,
              properties: {
                category: {
                  type: Type.STRING,
                  description: 'One of: breakfast, lunch, evening_snacks, dinner',
                },
                rawInput: {
                  type: Type.STRING,
                  description: 'Short description of what the user ate (e.g. 200g boiled chicken and 2 roti)',
                },
                items: {
                  type: Type.ARRAY,
                  description: 'Individual food items with realistic estimated nutrition values',
                  items: {
                    type: Type.OBJECT,
                    properties: {
                      name: { type: Type.STRING },
                      quantity: { type: Type.STRING },
                      calories: { type: Type.NUMBER },
                      proteinG: { type: Type.NUMBER },
                      carbsG: { type: Type.NUMBER },
                      fatG: { type: Type.NUMBER },
                      fiberG: { type: Type.NUMBER },
                    },
                    required: ['name', 'quantity', 'calories', 'proteinG', 'carbsG', 'fatG', 'fiberG'],
                  },
                },
              },
              required: ['category', 'rawInput', 'items'],
            },
          };

          const systemInstruction = `${buildCoachSystemInstruction(
            String(msg.language || 'hinglish'),
            msg.healthContext ?? null,
          )}\nSince this is a live voice call, keep spoken replies short, warm, conversational (2-3 sentences), and avoid markdown formatting or bullet symbols.\nWhen the user mentions food or asks to add/log a meal (e.g. "maine 200g chicken khaya", "lunch me dal chawal add kar do"), call the \`log_meal\` tool with realistic nutrition estimates immediately — they do not need to open the Nutrition tab. After \`log_meal\` succeeds, confirm the meal category, total calories, and protein out loud.`;

          liveSession = await getAiClient('v1beta').live.connect({
            model: 'gemini-4-live',
            config: {
              responseModalities: [Modality.AUDIO],
              speechConfig: {
                voiceConfig: { prebuiltVoiceConfig: { voiceName: chosenVoice } },
              },
              tools: [{ functionDeclarations: [logMealTool] }],
              inputAudioTranscription: {},
              outputAudioTranscription: {},
              systemInstruction,
            },
            callbacks: {
              onmessage: (serverMsg: LiveServerMessage) => {
                const sc = serverMsg.serverContent;
                if (sc?.inputTranscription?.text) {
                  safeSend({ type: 'input_transcript', text: sc.inputTranscription.text });
                }
                if (sc?.outputTranscription?.text) {
                  safeSend({ type: 'output_transcript', text: sc.outputTranscription.text });
                }
                for (const part of sc?.modelTurn?.parts ?? []) {
                  if (part.inlineData?.data) {
                    safeSend({ type: 'audio', audio: part.inlineData.data });
                  }
                }
                for (const call of serverMsg.toolCall?.functionCalls ?? []) {
                  if (call.name === 'log_meal') {
                    const nowDate = new Date();
                    const todayIso = `${nowDate.getFullYear()}-${String(nowDate.getMonth() + 1).padStart(2, '0')}-${String(nowDate.getDate()).padStart(2, '0')}`;
                    const meal = buildMealEntryFromToolArgs(
                      (call.args ?? {}) as { category?: unknown; rawInput?: unknown; items?: unknown },
                      todayIso,
                    );
                    if (meal) {
                      safeSend({ type: 'meal_logged', meal });
                      liveSession?.sendToolResponse({
                        functionResponses: [
                          {
                            id: call.id,
                            name: call.name,
                            response: {
                              ok: true,
                              category: meal.category,
                              totalCalories: meal.totalCalories,
                              totalProteinG: meal.totalProteinG,
                              totalCarbsG: meal.totalCarbsG,
                              totalFatG: meal.totalFatG,
                              totalFiberG: meal.totalFiberG,
                            },
                          },
                        ],
                      });
                    } else {
                      liveSession?.sendToolResponse({
                        functionResponses: [
                          {
                            id: call.id,
                            name: call.name,
                            response: { ok: false, error: 'No valid food items provided.' },
                          },
                        ],
                      });
                    }
                  }
                }
                if (sc?.interrupted) {
                  safeSend({ type: 'interrupted', interrupted: true });
                }
                if (sc?.turnComplete) {
                  safeSend({ type: 'turn_complete' });
                }
              },
              onerror: (err) => {
                console.error('Gemini Live error:', err);
                safeSend({ type: 'error', message: 'Live AI voice session mein error aaya.' });
              },
              onclose: () => {
                safeSend({ type: 'closed' });
              },
            },
          });

          safeSend({ type: 'ready' });
        } catch (err) {
          console.error('Gemini Live connect failed:', err);
          const errMsg = err instanceof Error ? err.message : 'Connection failed';
          safeSend({ type: 'error', message: `Live voice connect nahi ho saka: ${errMsg}` });
        } finally {
          initializing = false;
        }
        return;
      }

      if (msg.type === 'audio' && msg.audio && liveSession) {
        try {
          liveSession.sendRealtimeInput({
            audio: { data: msg.audio, mimeType: 'audio/pcm;rate=16000' },
          });
        } catch {
          // ignore send errors on closing socket
        }
      }
    });

    clientWs.on('close', () => {
      if (liveSession) {
        try {
          liveSession.close();
        } catch {
          // ignore
        }
        liveSession = null;
      }
    });
  });

  server.listen(PORT, '0.0.0.0', () => {
    console.log(`Sehat Saathi server listening on http://localhost:${PORT}`);
  });
}

startServer();
