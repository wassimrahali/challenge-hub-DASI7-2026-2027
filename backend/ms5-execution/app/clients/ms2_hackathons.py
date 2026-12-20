from app.clients.base import BaseClient


class HackathonsClient(BaseClient):
    discovery_name = "hackathon-service"
    service_name = "MS2 Hackathons"

    async def get_hackathon(self, hackathon_id: str) -> dict:
        response = await self._request("GET", f"/api/hackathons/{hackathon_id}")
        return response.json()
