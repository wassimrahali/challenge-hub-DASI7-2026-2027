from app.clients.base import BaseClient
from app.core.config import Settings
from app.schemas.external import ScorePayload


class ClassementClient(BaseClient):
    discovery_name = "classement-service"
    service_name = "MS6 Classement"

    def __init__(self, base_url: str, settings: Settings) -> None:
        super().__init__(base_url, settings)
        if not settings.feign_url and settings.classement_internal_token:
            self._http.headers["X-Internal-Token"] = settings.classement_internal_token

    async def send_score(self, payload: ScorePayload) -> None:
        """POST /api/classements/scores (interne)."""
        body = payload.model_dump(mode="json", by_alias=True)
        await self._request("POST", "/api/classements/scores", json=body)

    async def get_ranking(self, hackathon_id: str) -> list[dict]:
        response = await self._request("GET", f"/api/classements/{hackathon_id}")
        return response.json()
