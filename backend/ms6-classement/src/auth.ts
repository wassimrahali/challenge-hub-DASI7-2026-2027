import { Injectable, UnauthorizedException, ForbiddenException } from '@nestjs/common';
import { createRemoteJWKSet, jwtVerify } from 'jose';
import { timingSafeEqual } from 'crypto';

@Injectable()
export class Access {
  private readonly keys = createRemoteJWKSet(new URL(process.env.KEYCLOAK_JWKS_URI ||
    'http://keycloak:8080/realms/challengehub/protocol/openid-connect/certs'));
  async claims(authorization?: string): Promise<any> {
    if (!authorization?.startsWith('Bearer ')) throw new UnauthorizedException();
    try {
      const { payload } = await jwtVerify(authorization.slice(7), this.keys, {
        issuer: process.env.KEYCLOAK_ISSUER_URI || 'http://localhost:8180/realms/challengehub',
        audience: 'classement-service', algorithms: ['RS256'], requiredClaims: ['exp', 'sub'],
      });
      return payload;
    } catch { throw new UnauthorizedException(); }
  }
  async readScores(authorization?: string) {
    const claims=await this.claims(authorization);
    if (!claims.realm_access?.roles?.some((role: string)=>['ADMIN','ORGANISATEUR','MS5','EXECUTION_OPERATOR'].includes(role)))
      throw new ForbiddenException();
  }
  async score(token?: string, authorization?: string) {
    if (token && process.env.CLASSEMENT_INTERNAL_TOKEN) {
      const supplied = Buffer.from(token), expected = Buffer.from(process.env.CLASSEMENT_INTERNAL_TOKEN);
      if (supplied.length === expected.length && timingSafeEqual(supplied, expected)) return;
    }
    const claims = await this.claims(authorization);
    if (!claims.realm_access?.roles?.some((role: string) => ['MS5', 'ADMIN'].includes(role)))
      throw new ForbiddenException();
  }
  async organizer(ownerSub: unknown, authorization?: string) {
    const claims = await this.claims(authorization);
    const roles = claims.realm_access?.roles || [];
    if (roles.includes('ADMIN')) return;
    if (!roles.includes('ORGANISATEUR') || claims.sub == null || ownerSub == null
        || String(claims.sub) !== String(ownerSub))
      throw new ForbiddenException();
  }
}
