from fastapi import FastAPI, Request
from pydantic import BaseModel
import base64
import json
import uuid
import os
import logging
from pythonjsonlogger import jsonlogger
from google.cloud import storage
import firebase_admin
from firebase_admin import credentials, db
from google.cloud import storage, texttospeech
import datetime
from google import genai
from google.antigravity import Agent, LocalAgentConfig
from pydantic import BaseModel
from typing import Optional
from lyria_realtime import serve_lyria_realtime
# Initialize Firebase Admin SDK
firebase_admin.initialize_app(options={
    'databaseURL': os.environ.get('FIREBASE_DATABASE_URL', 'https://musically-studio.firebaseio.com')
})

app = FastAPI()

logger = logging.getLogger()
logHandler = logging.StreamHandler()
formatter = jsonlogger.JsonFormatter('%(asctime)s %(levelname)s %(name)s %(message)s')
logHandler.setFormatter(formatter)
logger.addHandler(logHandler)
logger.setLevel(logging.INFO)

storage_client = storage.Client()
tts_client = texttospeech.TextToSpeechClient()

# Shared clients for connection pooling and performance
genai_client = genai.Client()


@app.websocket("/ws/lyria-realtime")
async def lyria_realtime_socket(websocket):
    await serve_lyria_realtime(websocket)

class PubSubMessage(BaseModel):
    message: dict
    subscription: str

@app.post("/")
async def process_audio_task(request: Request):
    try:
        body = await request.json()
        logger.info("Received audio synthesis request", extra={"payload": body})
        message = body.get("message", {})
        data = message.get("data")

        if not data:
            return {"status": "ok"}

        payload = json.loads(base64.b64decode(data).decode("utf-8"))
        task_id = payload.get("taskId")
        script_data = payload.get("scriptData")
        uid = payload.get("uid")

        if not task_id or not script_data:
            logger.warning("Invalid payload received")
            return {"status": "invalid payload"}

        logger.info(f"Synthesizing audio for task {task_id}")

        # Update RTDB Status to Processing
        ref = db.reference(f'tasks/{task_id}')
        ref.update({'status': 'PROCESSING'})

        # Synthesize audio using Google Cloud Text-to-Speech
        conversation = script_data.get("conversation", [])
        if conversation:
            # Multi-speaker: concatenate each turn with a different voice
            audio_parts = []
            voices = ["en-US-Neural2-D", "en-US-Neural2-F"]
            for i, turn in enumerate(conversation):
                text = turn.get("text", turn) if isinstance(turn, dict) else str(turn)
                synthesis_input = texttospeech.SynthesisInput(text=text)
                voice = texttospeech.VoiceSelectionParams(
                    language_code="en-US",
                    name=voices[i % len(voices)]
                )
                audio_config = texttospeech.AudioConfig(
                    audio_encoding=texttospeech.AudioEncoding.LINEAR16
                )
                resp = tts_client.synthesize_speech(input=synthesis_input, voice=voice, audio_config=audio_config)
                audio_parts.append(resp.audio_content)
            audio_bytes = b"".join(audio_parts)
        else:
            text = script_data.get("text", "")
            synthesis_input = texttospeech.SynthesisInput(text=text)
            voice = texttospeech.VoiceSelectionParams(language_code="en-US", name="en-US-Neural2-D")
            audio_config = texttospeech.AudioConfig(audio_encoding=texttospeech.AudioEncoding.LINEAR16)
            resp = tts_client.synthesize_speech(input=synthesis_input, voice=voice, audio_config=audio_config)
            audio_bytes = resp.audio_content

        output_filename = f"{uuid.uuid4().hex}.wav"
        output_path = f"/tmp/{output_filename}"
        with open(output_path, "wb") as f:
            f.write(audio_bytes)

        # Upload to GCS
        project_id = os.environ.get("PROJECT_ID", storage_client.project)
        bucket_name = f"{project_id}.appspot.com"
        bucket = storage_client.bucket(bucket_name)
        blob = bucket.blob(f"podcasts/{uid}-{output_filename}")
        blob.upload_from_filename(output_path, content_type="audio/wav")
        audio_url = blob.generate_signed_url(
            expiration=datetime.timedelta(hours=24),
            version="v4",
            method="GET"
        )
        os.remove(output_path)

        # Update RTDB Status to Completed
        ref.update({
            'status': 'COMPLETED',
            'audioUrl': audio_url
        })

        logger.info(f"Successfully processed and uploaded task {task_id}", extra={"audioUrl": audio_url})
        return {"status": "success"}

    except Exception as e:
        if 'task_id' in locals() and task_id:
            ref = db.reference(f'tasks/{task_id}')
            ref.update({
                'status': 'FAILED',
                'error': str(e)
            })
        logger.error("Error processing task", extra={"error": str(e)})
        return {"status": "error", "message": str(e)}

@app.post("/api/gemini-token")
async def generate_gemini_token():
    try:
        now = datetime.datetime.now(tz=datetime.timezone.utc)
        # Auth tokens endpoint uses v1alpha
        token_client = genai.Client(http_options={'api_version': 'v1alpha'})

        token = token_client.auth_tokens.create(
            config={
                'uses': 1,
                'expire_time': now + datetime.timedelta(minutes=30),
                'new_session_expire_time': now + datetime.timedelta(minutes=1),
                'http_options': {'api_version': 'v1alpha'}
            }
        )
        return {"token": token.name}
    except Exception as e:
        logger.error("Error generating Gemini token", extra={"error": str(e)})
        return {"status": "error", "message": str(e)}

class ToolRequest(BaseModel):
    prompt: Optional[str] = None
    track_id: Optional[str] = None
    topic: Optional[str] = None
    style: Optional[str] = None
    type: Optional[str] = None
    target_episodes: Optional[int] = None
    message: Optional[str] = None

@app.post("/api/tools/generate_cover_media")
async def generate_cover_media(req: ToolRequest):
    try:
        response = genai_client.models.generate_images(
            model='imagen-3.0-generate-001',
            prompt=f"A highly detailed, beautiful album cover for the prompt: {req.prompt}. Style: {req.style or 'digital art'}",
            config=dict(
                number_of_images=1,
                output_mime_type="image/jpeg"
            )
        )
        if response.generated_images:
            image_bytes = response.generated_images[0].image.image_bytes
            project_id = os.environ.get("PROJECT_ID", storage_client.project)
            bucket_name = f"{project_id}.appspot.com"
            bucket = storage_client.bucket(bucket_name)
            output_filename = f"covers/{uuid.uuid4().hex}.jpg"
            blob = bucket.blob(output_filename)
            blob.upload_from_string(image_bytes, content_type="image/jpeg")
            image_url = blob.generate_signed_url(
                expiration=datetime.timedelta(hours=24),
                version="v4",
                method="GET"
            )
            return {"url": image_url}
        return {"error": "No image generated"}
    except Exception as e:
        logger.error("Error generating cover media", extra={"error": str(e)})
        return {"error": str(e)}

@app.post("/api/tools/generate_lyrics")
async def generate_lyrics(req: ToolRequest):
    try:
        async with Agent(LocalAgentConfig(model="gemini-2.5-flash")) as agent:
            response = await agent.chat(f"Generate creative, structured lyrics for a music track. Topic or context: {req.track_id}")
            return {"lyrics": await response.text()}
    except Exception as e:
        logger.error("Error generating lyrics", extra={"error": str(e)})
        return {"error": str(e)}

@app.post("/api/tools/generate_narrative_series")
async def generate_narrative_series(req: ToolRequest):
    try:
        async with Agent(LocalAgentConfig(model="gemini-2.5-flash")) as agent:
            response = await agent.chat(f"Generate a short title for a {req.type or 'podcast'} series about {req.topic} with {req.target_episodes or 3} episodes.")
            title = (await response.text()).strip()
            return {"title": title}
    except Exception as e:
        logger.error("Error generating narrative series", extra={"error": str(e)})
        return {"error": str(e)}

@app.post("/api/tools/chat_message")
async def chat_message(req: ToolRequest):
    try:
        async with Agent(LocalAgentConfig(model="gemini-2.5-flash")) as agent:
            response = await agent.chat(req.message or req.prompt or "Hello")
            return {"reply": await response.text()}
    except Exception as e:
        logger.error("Error generating chat response", extra={"error": str(e)})
        return {"error": str(e)}
