"""Vérification des jetons Keycloak pour les routes métier."""
from functools import lru_cache

from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.api.deps import get_container
from app.core.container import Container

bearer = HTTPBearer(auto_error=False)


@lru_cache(maxsize=4)
def signing_keys(url: str):
    from jwt import PyJWKClient

    return PyJWKClient(url, timeout=5)


def identity(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer),
    container: Container = Depends(get_container),
) -> dict | None:
    settings = container.settings
    if not settings.keycloak_issuer:
        return None

    import jwt

    unauthorized = HTTPException(
        status_code=401, detail="Jeton Keycloak requis ou invalide",
        headers={"WWW-Authenticate": "Bearer"},
    )
    if credentials is None:
        raise unauthorized

    issuer = settings.keycloak_issuer
    jwks_url = settings.keycloak_jwks_url or f"{issuer}/protocol/openid-connect/certs"
    try:
        key = signing_keys(jwks_url).get_signing_key_from_jwt(credentials.credentials)
        return jwt.decode(
            credentials.credentials,
            key.key,
            algorithms=["RS256"],
            audience=settings.keycloak_audience,
            issuer=issuer,
            options={"require": ["exp", "sub"]},
        )
    except jwt.PyJWKClientConnectionError as exc:
        raise HTTPException(status_code=503, detail="Clés Keycloak indisponibles") from exc
    except jwt.PyJWTError as exc:
        raise unauthorized from exc


def has_role(claims: dict, *allowed: str) -> bool:
    realm_access = claims.get("realm_access")
    roles = realm_access.get("roles") if isinstance(realm_access, dict) else None
    return isinstance(roles, list) and any(role in roles for role in allowed)


def require_operator(claims: dict | None = Depends(identity)) -> None:
    if claims is not None and not has_role(claims, "ADMIN"):
        raise HTTPException(status_code=403, detail="Rôle ADMIN requis")


def require_submission_service(claims: dict | None = Depends(identity)) -> None:
    if claims is not None and not has_role(claims, "ADMIN", "MS4"):
        raise HTTPException(status_code=403, detail="Rôle ADMIN ou MS4 requis")
