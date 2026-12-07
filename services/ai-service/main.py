"""
AI Service — FastAPI (Python 3.12)
Provides:
  - Clinical note drafting (discharge summaries, referral letters)
  - Automation rule evaluation
  - Drug interaction checks
  - Diagnostic decision support (non-autonomous; always requires clinician review)
  - Report generation triggers
"""

import asyncio
import json
import logging
import os
from contextlib import asynccontextmanager
from typing import Any, Optional

import aio_pika
import redis.asyncio as aioredis
from fastapi import FastAPI, HTTPException, Header, Depends, BackgroundTasks
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field
from pydantic_settings import BaseSettings
from prometheus_fastapi_instrumentator import Instrumentator
import openai
import google.generativeai as genai

# ── Settings ──────────────────────────────────────────────────────────────────
class Settings(BaseSettings):
    mysql_url: str = ""
    redis_url: str = ""
    rabbitmq_url: str = ""
    openai_api_key: Optional[str] = None
    gemini_api_key: Optional[str] = None
    model_provider: str = "gemini"  # "openai" | "gemini"
    frontend_url: str = ""
    node_env: str = "production"
    enable_docs: bool = False

    class Config:
        env_file = ".env"

settings = Settings()
logger = logging.getLogger("ai-service")
logging.basicConfig(level=logging.INFO)

# ── Redis ─────────────────────────────────────────────────────────────────────
redis_client: Optional[aioredis.Redis] = None

# ── RabbitMQ ──────────────────────────────────────────────────────────────────
rabbitmq_conn: Optional[aio_pika.abc.AbstractRobustConnection] = None

@asynccontextmanager
async def lifespan(app: FastAPI):
    global redis_client, rabbitmq_conn
    if settings.redis_url:
        redis_client = aioredis.from_url(settings.redis_url, decode_responses=True)
    if settings.rabbitmq_url:
        rabbitmq_conn = await aio_pika.connect_robust(settings.rabbitmq_url)
        asyncio.create_task(consume_automation_events())
    if settings.gemini_api_key:
        genai.configure(api_key=settings.gemini_api_key)
    if settings.openai_api_key:
        openai.api_key = settings.openai_api_key
    yield
    if redis_client:
        await redis_client.close()
    if rabbitmq_conn:
        await rabbitmq_conn.close()

_docs_enabled = settings.enable_docs and settings.node_env != "production"
app = FastAPI(
    title="ZAQSA AI Service",
    version="1.0.0",
    description="Clinical AI drafts & automation — all outputs require clinician review",
    lifespan=lifespan,
    docs_url="/docs" if _docs_enabled else None,
    redoc_url="/redoc" if _docs_enabled else None,
    openapi_url="/openapi.json" if _docs_enabled else None,
)

_allowed_origins = [o.strip() for o in [settings.frontend_url] if o.strip()]
if settings.node_env != "production":
    _allowed_origins.extend(["http://localhost:3001", "http://localhost:5173"])
app.add_middleware(
    CORSMiddleware,
    allow_origins=list(dict.fromkeys(_allowed_origins)),
    allow_credentials=True,
    allow_methods=["GET", "POST"],
    allow_headers=["Authorization", "Content-Type"],
)

Instrumentator().instrument(app).expose(app)

# ── Models ────────────────────────────────────────────────────────────────────
class DischargeSummaryRequest(BaseModel):
    patient_name: str
    uhid: str
    admission_date: str
    discharge_date: str
    primary_diagnosis: str
    secondary_diagnoses: list[str] = []
    procedures: list[str] = []
    medications: list[dict] = []
    vitals_at_discharge: dict = {}
    clinical_notes_summary: str = ""

class DischargeSummaryResponse(BaseModel):
    draft: str
    requires_review: bool = True
    model_used: str

class DrugInteractionRequest(BaseModel):
    medications: list[str] = Field(..., min_length=2)

class AutomationEvalRequest(BaseModel):
    rule_id: int
    trigger_event: str
    payload: dict[str, Any]

# ── LLM helper ────────────────────────────────────────────────────────────────
async def call_llm(prompt: str, system: str = "") -> str:
    """Call configured LLM and return text. Always requires human review."""
    if settings.model_provider == "gemini" and settings.gemini_api_key:
        model = genai.GenerativeModel("gemini-1.5-flash")
        full = f"{system}\n\n{prompt}" if system else prompt
        response = model.generate_content(full)
        return response.text
    elif settings.openai_api_key:
        messages = []
        if system:
            messages.append({"role": "system", "content": system})
        messages.append({"role": "user", "content": prompt})
        resp = await openai.chat.completions.acreate(
            model="gpt-4o-mini",
            messages=messages,
            temperature=0.3,
        )
        return resp.choices[0].message.content
    else:
        raise HTTPException(status_code=503, detail="No LLM provider configured")

# ── Endpoints ─────────────────────────────────────────────────────────────────
@app.get("/health")
async def health():
    return {"status": "UP", "service": "ai-service"}

@app.post("/ai/discharge-summary", response_model=DischargeSummaryResponse)
async def draft_discharge_summary(
    req: DischargeSummaryRequest,
    x_user_id: str = Header(...),
    x_tenant_id: str = Header(...),
):
    """
    Generate a DRAFT discharge summary. ALWAYS requires clinician sign-off.
    Never auto-finalise; flag is_draft=True in DB.
    """
    system = (
        "You are a clinical documentation assistant. "
        "Generate a structured discharge summary in professional medical language. "
        "This is a DRAFT only — a licensed clinician must review and sign before it is official. "
        "Do not make diagnostic conclusions not supported by the data provided."
    )
    prompt = f"""
Patient: {req.patient_name} (UHID: {req.uhid})
Admission: {req.admission_date} → Discharge: {req.discharge_date}
Primary Diagnosis: {req.primary_diagnosis}
Secondary Diagnoses: {', '.join(req.secondary_diagnoses) or 'None'}
Procedures: {', '.join(req.procedures) or 'None'}
Discharge Vitals: {json.dumps(req.vitals_at_discharge)}
Medications at Discharge: {json.dumps(req.medications)}
Clinical Notes Summary: {req.clinical_notes_summary}

Please write a structured discharge summary with sections:
1. Presenting Complaint  2. Hospital Course  3. Investigations  
4. Procedures  5. Medications at Discharge  6. Condition at Discharge  
7. Follow-up Instructions  8. Warnings/Red Flags
"""
    draft = await call_llm(prompt, system)
    provider = "gemini" if settings.model_provider == "gemini" else "openai"
    return DischargeSummaryResponse(draft=draft, requires_review=True, model_used=provider)

@app.post("/ai/drug-interactions")
async def check_drug_interactions(req: DrugInteractionRequest):
    """Check potential interactions — advisory only, pharmacist must verify."""
    system = (
        "You are a clinical pharmacology assistant. "
        "List potential drug interactions concisely. This is advisory only; "
        "a licensed pharmacist must review. Do not recommend treatment changes."
    )
    prompt = f"Check interactions between: {', '.join(req.medications)}. List any significant interactions, severity, and clinical advice."
    result = await call_llm(prompt, system)
    return {"interactions_draft": result, "requires_pharmacist_review": True}

@app.post("/ai/evaluate-automation-rule")
async def evaluate_rule(req: AutomationEvalRequest):
    """
    Evaluate whether automation conditions are met given payload.
    Returns recommended action — a human must approve before execution.
    """
    system = "You are a healthcare workflow automation assistant. Evaluate if conditions are met."
    prompt = f"""
Rule ID: {req.rule_id}
Trigger: {req.trigger_event}
Payload: {json.dumps(req.payload, indent=2)}

Should this automation trigger? Reply JSON: 
{{"should_trigger": bool, "reason": "...", "recommended_action": "..."}}
"""
    raw = await call_llm(prompt, system)
    try:
        return json.loads(raw.strip().strip("```json").strip("```"))
    except Exception:
        return {"raw_response": raw, "parse_error": True}

# ── RabbitMQ automation consumer ──────────────────────────────────────────────
async def consume_automation_events():
    if not rabbitmq_conn:
        return
    channel = await rabbitmq_conn.channel()
    await channel.set_qos(prefetch_count=5)
    queue = await channel.declare_queue("ai.automation.evaluate", durable=True)
    async with queue.iterator() as q:
        async for message in q:
            async with message.process():
                payload = json.loads(message.body.decode())
                logger.info(f"AI evaluating automation event: {payload.get('trigger_event')}")
                # In production: persist result for human review
