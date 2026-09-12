import os

import httpx


class SentinalClientError(RuntimeError):
    pass


class SentinalClient:
    def __init__(self, base_url: str | None = None, http: httpx.Client | None = None):
        self.base_url = (base_url or os.getenv("SENTINAL_API_BASE_URL", "http://localhost:8080")).rstrip("/")
        self.http = http

    def get_task(self, token: str | None, task_id: int) -> dict:
        return self._request("GET", f"/api/remediations/tasks/{task_id}", token)

    def get_incident(self, token: str | None, incident_id: int) -> dict:
        return self._request("GET", f"/api/incidents/{incident_id}", token)

    def approve_task(self, token: str | None, task_id: int, message: str) -> dict:
        return self._request("POST", f"/api/remediations/tasks/{task_id}/approve", token, {"message": message})

    def reject_task(self, token: str | None, task_id: int, message: str) -> dict:
        return self._request("POST", f"/api/remediations/tasks/{task_id}/reject", token, {"message": message})

    def cancel_task(self, token: str | None, task_id: int, message: str) -> dict:
        return self._request("POST", f"/api/remediations/tasks/{task_id}/cancel", token, {"message": message})

    def _request(self, method: str, path: str, token: str | None, body: dict | None = None) -> dict:
        if not token:
            raise SentinalClientError("Operator JWT is required for agent actions.")
        headers = {"Authorization": f"Bearer {token}", "Accept": "application/json"}
        try:
            if self.http is not None:
                response = self.http.request(method, path, json=body, headers=headers)
            else:
                response = httpx.request(method, f"{self.base_url}{path}", json=body, headers=headers, timeout=8.0)
        except httpx.HTTPError as exception:
            raise SentinalClientError(f"Sentinal API was unreachable: {exception}") from exception
        if response.status_code >= 400:
            raise SentinalClientError(self._error_message(response))
        return response.json()

    def _error_message(self, response: httpx.Response) -> str:
        try:
            payload = response.json()
        except ValueError:
            return f"Sentinal API returned {response.status_code}"
        if isinstance(payload, dict):
            return str(payload.get("message") or payload.get("error") or f"Sentinal API returned {response.status_code}")
        return f"Sentinal API returned {response.status_code}"
