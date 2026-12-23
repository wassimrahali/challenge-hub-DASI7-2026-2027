const environmentNames: Record<string, string> = {
  'server.port': 'PORT',
  'eureka.client.service-url.defaultZone': 'EUREKA_SERVER',
  'eureka.client.enabled': 'EUREKA_ENABLED',
};

export async function loadConfigServer(): Promise<void> {
  const baseUrl = process.env.CONFIG_SERVER_URL?.replace(/\/+$/, '');
  if (!baseUrl) return;

  const app = encodeURIComponent(process.env.APP_NAME || 'classement-service');
  const profile = encodeURIComponent(process.env.APP_PROFILE || 'default');
  let lastError: Error | undefined;
  for (let attempt = 0; attempt < 3; attempt++) {
    try {
      const response = await fetch(`${baseUrl}/${app}/${profile}`, {
        signal: AbortSignal.timeout(3000),
      });
      if (!response.ok) throw new Error(`Config Server HTTP ${response.status}`);
      const config = await response.json() as { propertySources?: Array<{ source?: Record<string, unknown> }> };
      for (const propertySource of config.propertySources || []) {
        for (const [key, value] of Object.entries(propertySource.source || {})) {
          const name = environmentNames[key];
          if (name && process.env[name] === undefined && value != null) {
            process.env[name] = String(value);
          }
        }
      }
      return;
    } catch (error) {
      lastError = error as Error;
      if (attempt < 2) await new Promise(resolve => setTimeout(resolve, 500 * (attempt + 1)));
    }
  }
  console.warn(`Config Server indisponible; configuration locale utilisée: ${lastError?.message}`);
}
