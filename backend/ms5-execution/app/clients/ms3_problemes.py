from app.clients.base import BaseClient
from app.schemas.external import CasDeTestDTO


class ProblemesClient(BaseClient):
    discovery_name = "probleme-service"
    service_name = "MS3 Problèmes"

    async def get_problem(self, probleme_id: str) -> dict:
        response = await self._request("GET", f"/api/problemes/{probleme_id}")
        return response.json()

    async def get_tests(self, probleme_id: str) -> list[CasDeTestDTO]:
        """Lit les cas de test exposés par MS3, y compris les cas cachés."""
        headers = {}
        if not self._settings.feign_url and self._settings.ms3_access_token:
            headers["Authorization"] = f"Bearer {self._settings.ms3_access_token}"
        response = await self._request("GET", f"/api/problemes/{probleme_id}/cas-tests", headers=headers)
        return [CasDeTestDTO.model_validate(item) for item in response.json()]
