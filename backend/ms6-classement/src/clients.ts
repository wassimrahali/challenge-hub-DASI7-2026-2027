import { Injectable, ServiceUnavailableException, NotFoundException } from '@nestjs/common';

@Injectable()
export class Clients {
  private token?: { value: string; expires: number };

  async request(service: string, path: string, body?: unknown, authorization?: string): Promise<any> {
    const explicit = process.env[service.replace(/-/g, '_').toUpperCase() + '_URL'];
    for (let attempt = 0; attempt < 3; attempt++) {
      try {
        let base = explicit;
        if (!base) {
          const registry = await fetch((process.env.EUREKA_SERVER || 'http://eureka-server:8761/eureka/') + 'apps/' + service.toUpperCase(), {
            headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(3000),
          });
          if (!registry.ok) throw new Error('Service absent du registre');
          const data: any = await registry.json();
          const nodes = [data.application.instance].flat().filter((node: any) => node.status === 'UP');
          if (!nodes.length) throw new Error('Aucune instance UP');
          base = nodes[attempt % nodes.length].homePageUrl;
        }
        const response = await fetch(base!.replace(/\/$/, '') + path, {
          method: body === undefined ? 'GET' : 'POST',
          headers: { 'Content-Type': 'application/json', ...(authorization ? { Authorization: authorization } : {}) },
          body: body === undefined ? undefined : JSON.stringify(body), signal: AbortSignal.timeout(4000),
        });
        if (response.status === 404) throw new NotFoundException('Ressource absente de ' + service);
        if (!response.ok) throw new Error(service + ' HTTP ' + response.status);
        return response.status === 204 ? undefined : await response.json();
      } catch (error) {
        if (error instanceof NotFoundException) throw error;
        await new Promise(resolve => setTimeout(resolve, attempt * 200));
      }
    }
    throw new ServiceUnavailableException('Service indisponible: ' + service);
  }

  async serviceToken(): Promise<string> {
    if (this.token && this.token.expires > Date.now()) return 'Bearer ' + this.token.value;
    if (!process.env.MS6_CLIENT_SECRET) throw new ServiceUnavailableException('Compte de service MS6 non configuré');
    const response = await fetch(process.env.MS6_TOKEN_URI ||
      'http://keycloak:8080/realms/challengehub/protocol/openid-connect/token', {
      method: 'POST', body: new URLSearchParams({ grant_type: 'client_credentials',
        client_id: process.env.MS6_CLIENT_ID || 'classement-service', client_secret: process.env.MS6_CLIENT_SECRET }),
      signal: AbortSignal.timeout(4000),
    });
    if (!response.ok) throw new ServiceUnavailableException('Jeton MS6 indisponible');
    const data: any = await response.json();
    this.token = { value: data.access_token, expires: Date.now() + Math.max(0, data.expires_in - 30) * 1000 };
    return 'Bearer ' + this.token.value;
  }
}
