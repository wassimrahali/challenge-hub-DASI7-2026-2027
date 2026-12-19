import { Injectable, OnModuleInit, OnModuleDestroy } from '@nestjs/common';
import { Pool, PoolClient } from 'pg';

@Injectable()
export class Database implements OnModuleInit, OnModuleDestroy {
  readonly pool = new Pool({ connectionString: process.env.DATABASE_URL });
  async onModuleInit() {
    await this.pool.query(`
      CREATE TABLE IF NOT EXISTS classement_hackathons (
        hackathon_id text PRIMARY KEY, validated boolean NOT NULL DEFAULT false);
      CREATE TABLE IF NOT EXISTS classement_scores (
        hackathon_id text REFERENCES classement_hackathons(hackathon_id),
        equipe_id text NOT NULL, probleme_id text NOT NULL, soumission_id text NOT NULL,
        pourcentage numeric(5,2) NOT NULL CHECK(pourcentage BETWEEN 0 AND 100),
        points numeric(16,4) NOT NULL, atteint_le timestamptz NOT NULL DEFAULT now(),
        PRIMARY KEY(hackathon_id,equipe_id,probleme_id));
      CREATE TABLE IF NOT EXISTS classement_outbox (
        id bigserial PRIMARY KEY, target text NOT NULL, payload jsonb NOT NULL,
        attempts int NOT NULL DEFAULT 0, next_attempt timestamptz NOT NULL DEFAULT now());`);
  }
  async transaction<T>(fn: (client: PoolClient) => Promise<T>): Promise<T> {
    const client = await this.pool.connect();
    try {
      await client.query('BEGIN');
      const result = await fn(client);
      await client.query('COMMIT');
      return result;
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally { client.release(); }
  }
  async onModuleDestroy() { await this.pool.end(); }
}
