"""Vérification des jetons Keycloak pour les routes métier."""
import logging
from functools import lru_cache

from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer, OAuth2AuthorizationCodeBearer

from app.api.deps import get_container
from app.core.container import Container
from app.core.config import get_settings

bearer = HTTPBearer(auto_error=False)
issuer = get_settings().keycloak_issuer or "http://localhost:8180/realms/challengehub"
oauth_login = OAuth2AuthorizationCodeBearer(
    authorizationUrl=issuer + "/protocol/openid-connect/auth",
    tokenUrl=issuer + "/protocol/openid-connect/token",
    scopes={"openid": "Connexion Keycloak"}, scheme_name="KeycloakLogin", auto_error=False,
)


@lru_cache(maxsize=4)
def signing_keys(url: str):
    from jwt import PyJWKClient

    return PyJWKClient(url, timeout=5)


def identity(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer),
    container: Container = Depends(get_container),
    oauth_token: str | None = Depends(oauth_login),
) -> dict | None:
    settings = container.settings
    if not settings.keycloak_issuer:
        return None

    import jwt

    unauthorized = HTTPException(
        status_code=401, detail="Jeton Keycloak requis ou invalide",
        headers={"WWW-Authenticate": "Bearer"},
    )
    token = credentials.credentials if credentials else oauth_token
    if token is None:
        raise unauthorized

    issuer = settings.keycloak_issuer
    jwks_url = settings.keycloak_jwks_url or f"{issuer}/protocol/openid-connect/certs"
    try:
        key = signing_keys(jwks_url).get_signing_key_from_jwt(token)
        return jwt.decode(
            token,
            key.key,
            algorithms=["RS256"],
            audience=settings.keycloak_audience,
            issuer=issuer,
            options={"require": ["exp", "sub"]},
        )
    except jwt.PyJWKClientConnectionError as exc:
        raise HTTPException(status_code=503, detail="Clés Keycloak indisponibles") from exc
    except jwt.PyJWTError as exc:
        logging.getLogger(__name__).info("JWT refusé (%s)", type(exc).__name__)
        raise unauthorized from exc


def has_role(claims: dict, *allowed: str) -> bool:
    realm_access = claims.get("realm_access")
    roles = realm_access.get("roles") if isinstance(realm_access, dict) else None
    return isinstance(roles, list) and any(role in roles for role in allowed)


def require_operator(claims: dict | None = Depends(identity)) -> None:
    if claims is not None and not has_role(claims, "ADMIN", "EXECUTION_OPERATOR"):
        raise HTTPException(status_code=403, detail="Rôle ADMIN ou EXECUTION_OPERATOR requis")


def require_submission_service(claims: dict | None = Depends(identity)) -> None:
    if claims is not None and not has_role(claims, "ADMIN", "MS4", "EXECUTION_OPERATOR"):
        raise HTTPException(status_code=403, detail="Rôle MS4, ADMIN ou EXECUTION_OPERATOR requis")
