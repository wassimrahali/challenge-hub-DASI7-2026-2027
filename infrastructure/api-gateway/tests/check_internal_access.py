"""Read-only regression: an MS4 token works internally, but cannot bypass Gateway.

Run from the repository root with the local stack running. Uses only stdlib;
credentials are read from infrastructure/.env and never printed.
"""
import json
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, urlopen


def request(url, data=None, headers=None):
    try:
        with urlopen(Request(url, data=data, headers=headers or {}), timeout=20) as response:
            return response.status, response.read()
    except HTTPError as error:
        return error.code, b""


def main():
    root = Path(__file__).resolve().parents[3]
    values = {}
    for line in (root / "infrastructure/.env").read_text().splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip().strip("\"'")
    status, body = request(
        "http://localhost:8180/realms/challengehub/protocol/openid-connect/token",
        urlencode({"grant_type": "client_credentials", "client_id": "ms4-execution-client",
                   "client_secret": values["MS4_EXECUTION_CLIENT_SECRET"]}).encode(),
    )
    assert status == 200, f"MS4 authentication failed: HTTP {status}"
    headers = {"Authorization": "Bearer " + json.loads(body)["access_token"]}
    path = "/api/executions/meilleures?problemeId=9"
    status, _ = request("http://localhost:8085" + path, headers=headers)
    assert status == 200, f"Direct internal read failed: HTTP {status}"
    for internal in [path, "/api/problemes/9/tests"]:
        status, _ = request("http://localhost:8080" + internal, headers=headers)
        assert status == 403, f"Gateway must block {internal}: HTTP {status}"
    print("MS4 internal read: 200; Gateway internal reads: 403.")


if __name__ == "__main__":
    main()
