import asyncio
import base64
import datetime
import json
import os
import tempfile
import uuid
import wave
from typing import Any

import firebase_admin
from fastapi import WebSocket, WebSocketDisconnect
from firebase_admin import auth, db
from google import genai
from google.cloud import storage


MODEL = "models/lyria-realtime-exp"
SAMPLE_RATE_HZ = 44100
CHANNELS = 2
SAMPLE_WIDTH_BYTES = 2
MAX_PROMPT_LENGTH = 2000


def _required_text(value: Any, field: str) -> str:
    if not isinstance(value, str) or not value.strip():
        raise ValueError(f"{field} is required")
    value = value.strip()
    if len(value) > MAX_PROMPT_LENGTH:
        raise ValueError(f"{field} is too long")
    return value


def _verify_websocket_user(websocket: WebSocket) -> str:
    header = websocket.headers.get("authorization", "")
    token = header.removeprefix("Bearer ").strip()
    if not token:
        token = websocket.query_params.get("token", "").strip()
    if not token:
        raise PermissionError("Missing Firebase ID token")
    return auth.verify_id_token(token)["uid"]


def _client() -> genai.Client:
    api_key = os.environ.get("GEMINI_API_KEY")
    return genai.Client(api_key=api_key) if api_key else genai.Client()


async def _upload_variant(uid: str, session_id: str, temp_path: str) -> str:
    project_id = os.environ.get("PROJECT_ID")
    bucket_name = os.environ.get("MEDIA_BUCKET") or f"{project_id or storage.Client().project}.appspot.com"
    bucket = storage.Client().bucket(bucket_name)
    object_name = f"generated/{uid}/realtime_{session_id}.wav"
    blob = bucket.blob(object_name)
    blob.upload_from_filename(temp_path, content_type="audio/wav")
    return blob.generate_signed_url(
        version="v4",
        expiration=datetime.timedelta(hours=1),
        method="GET",
    )


async def serve_lyria_realtime(websocket: WebSocket) -> None:
    await websocket.accept()
    session = None
    temp_path = None
    session_id = uuid.uuid4().hex
    uid = None
    wav_file = None
    should_finalize = False

    try:
        try:
            uid = _verify_websocket_user(websocket)
        except Exception:
            await websocket.close(code=4401, reason="Authentication required")
            return

        start = await websocket.receive_json()
        if start.get("type") != "start":
            raise ValueError("The first message must be a start message")

        prompt = _required_text(start.get("prompt"), "prompt")
        source_prompt = _required_text(start.get("sourcePrompt"), "sourcePrompt")
        source_track_id = _required_text(start.get("sourceTrackId"), "sourceTrackId")
        bpm = int(start.get("bpm", 120))
        if not 40 <= bpm <= 240:
            raise ValueError("bpm must be between 40 and 240")

        session_ref = db.reference(f"realtime_sessions/{session_id}")
        session_ref.set({
            "uid": uid,
            "sourceTrackId": source_track_id,
            "status": "STARTING",
            "createdAt": {".sv": "timestamp"},
        })

        client = _client()
        session = await client.aio.live.music.connect(
            model=MODEL,
            callbacks={
                "onerror": lambda error: None,
                "onclose": lambda: None,
            },
        )
        await session.set_weighted_prompts({
            "weightedPrompts": [
                {"text": source_prompt, "weight": 1.0},
                {"text": prompt, "weight": 1.0},
            ]
        })
        await session.set_music_generation_config({
            "musicGenerationConfig": {
                "bpm": bpm,
                "temperature": 1.0,
                "audioFormat": "pcm16",
                "sampleRateHz": SAMPLE_RATE_HZ,
            }
        })

        temp_file = tempfile.NamedTemporaryFile(prefix="lyria-realtime-", suffix=".wav", delete=False)
        temp_path = temp_file.name
        temp_file.close()
        wav_file = wave.open(temp_path, "wb")
        wav_file.setnchannels(CHANNELS)
        wav_file.setsampwidth(SAMPLE_WIDTH_BYTES)
        wav_file.setframerate(SAMPLE_RATE_HZ)

        await session.play()
        session_ref.update({"status": "STREAMING"})
        await websocket.send_json({"type": "ready", "sessionId": session_id, "sampleRateHz": SAMPLE_RATE_HZ})

        async def receive_controls() -> None:
            nonlocal should_finalize
            while True:
                message = await websocket.receive_json()
                message_type = message.get("type")
                if message_type == "tweak":
                    tweak = _required_text(message.get("prompt"), "prompt")
                    await session.set_weighted_prompts({
                        "weightedPrompts": [
                            {"text": source_prompt, "weight": 1.0},
                            {"text": tweak, "weight": 1.0},
                        ]
                    })
                    await websocket.send_json({"type": "tweak_applied", "prompt": tweak})
                elif message_type == "pause":
                    await session.pause()
                    session_ref.update({"status": "PAUSED"})
                elif message_type == "play":
                    await session.play()
                    session_ref.update({"status": "STREAMING"})
                elif message_type == "stop":
                    should_finalize = True
                    await session.stop()
                    return
                else:
                    raise ValueError("Unsupported realtime control")

        async def stream_audio() -> None:
            async for message in session.receive():
                server_content = getattr(message, "server_content", None)
                chunks = getattr(server_content, "audio_chunks", None) if server_content else None
                if not chunks:
                    continue
                for chunk in chunks:
                    data = getattr(chunk, "data", None)
                    if not data:
                        continue
                    audio = base64.b64decode(data) if isinstance(data, str) else data
                    wav_file.writeframes(audio)
                    await websocket.send_json({"type": "audio", "data": base64.b64encode(audio).decode("ascii")})

        control_task = asyncio.create_task(receive_controls())
        audio_task = asyncio.create_task(stream_audio())
        done, pending = await asyncio.wait(
            {control_task, audio_task},
            return_when=asyncio.FIRST_COMPLETED,
        )
        for task in pending:
            task.cancel()
        for task in done:
            error = task.exception()
            if error and not isinstance(error, WebSocketDisconnect):
                raise error

        if should_finalize:
            wav_file.close()
            wav_file = None
            url = await _upload_variant(uid, session_id, temp_path)
            session_ref.update({"status": "COMPLETED", "audioUrl": url, "updatedAt": {".sv": "timestamp"}})
            await websocket.send_json({"type": "complete", "sessionId": session_id, "audioUrl": url})
        else:
            session_ref.update({"status": "CLOSED", "updatedAt": {".sv": "timestamp"}})

    except WebSocketDisconnect:
        if uid:
            db.reference(f"realtime_sessions/{session_id}").update({"status": "DISCONNECTED"})
    except Exception as error:
        if uid:
            db.reference(f"realtime_sessions/{session_id}").update({"status": "FAILED", "error": "Realtime session failed"})
        try:
            await websocket.send_json({"type": "error", "message": "Realtime session failed"})
        except Exception:
            pass
    finally:
        if wav_file is not None:
            wav_file.close()
        if session is not None:
            try:
                await session.stop()
            except Exception:
                pass
            try:
                await session.close()
            except Exception:
                pass
        if temp_path and os.path.exists(temp_path):
            os.remove(temp_path)
