import logging
import os

import httpx

from .models import AdvisoryRequest, AdvisoryResponse

logger = logging.getLogger("sentinal.ai")

SYSTEM_PROMPT = (
    "You rewrite a Sentinal operator advisory summary in two short sentences. "
    "You must not invent shell commands, approve work, change targets, or suggest a new runbook. "
    "Return only the rewritten summary."
)


def llm_enabled() -> bool:
    return os.getenv("SENTINAL_AI_LLM_ENABLED", "false").lower() == "true" and bool(
        os.getenv("OPENAI_API_KEY")
    )


def polish_summary(request: AdvisoryRequest, advisory: AdvisoryResponse) -> AdvisoryResponse:
    if not llm_enabled():
        return advisory

    api_key = os.environ["OPENAI_API_KEY"]
    model = os.getenv("OPENAI_MODEL", "gpt-4o-mini")
    payload = {
        "model": model,
        "temperature": 0,
        "messages": [
            {"role": "system", "content": SYSTEM_PROMPT},
            {
                "role": "user",
                "content": (
                    f"Service: {request.serviceName}\n"
                    f"Status: {request.status}\n"
                    f"Approved runbook: {advisory.runbookKey}\n"
                    f"Existing summary: {advisory.summary}\n"
                    f"Existing recommendation: {advisory.recommendation}"
                ),
            },
        ],
    }

    try:
        response = httpx.post(
            "https://api.openai.com/v1/chat/completions",
            headers={"Authorization": f"Bearer {api_key}"},
            json=payload,
            timeout=8.0,
        )
        response.raise_for_status()
        summary = response.json()["choices"][0]["message"]["content"].strip()
        if not summary:
            return advisory
        return advisory.model_copy(update={"summary": summary, "source": "llm-summary"})
    except Exception as exception:
        logger.warning("LLM summary polish skipped: %s", exception)
        return advisory
