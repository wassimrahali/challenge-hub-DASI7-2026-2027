import { BadRequestException, ConflictException, Injectable, NotFoundException } from '@nestjs/common';
import { Pool, PoolClient } from 'pg';
import { randomUUID } from 'crypto';
import { Database } from '../database';
import { Clients } from '../clients';
import { Access } from '../auth';
import { ScoreDto } from './dto/score.dto';

@Injectable()
export class ClassementService {
  constructor(private db: Database, private clients: Clients, private access: Access) {}

  private async lock(client: PoolClient, id: string) {
    await client.query('INSERT INTO classement_hackathons(hackathon_id) VALUES($1) ON CONFLICT DO NOTHING', [id]);
    const { rows } = await client.query('SELECT * FROM classement_hackathons WHERE hackathon_id=$1 FOR UPDATE', [id]);
    return rows[0];
  }
  private async event(client: PoolClient, type: string, payload: unknown) {
    await client.query('INSERT INTO classement_outbox(target,payload) VALUES($1,$2)',
      ['rabbit', JSON.stringify({ eventId: randomUUID(), type, data: payload })]);
  }
  async receive(score: ScoreDto) {
    const problem = await this.clients.request('probleme-service', '/api/problemes/' + score.problemeId);
    if (String(problem.hackathonId) !== score.hackathonId) throw new BadRequestException('Problème hors du hackathon');
    if (!Number.isFinite(Number(problem.points)) || Number(problem.points) <= 0) throw new BadRequestException('Points du problème invalides');
    return this.db.transaction(async client => {
      const state = await this.lock(client, score.hackathonId);
      const previous = await client.query('SELECT * FROM classement_scores WHERE hackathon_id=$1 AND equipe_id=$2 AND probleme_id=$3',
        [score.hackathonId, score.equipeId, score.problemeId]);
      if (state.validated) {
        const row = previous.rows[0];
        if (row && row.soumission_id === score.soumissionId && Number(row.pourcentage) === score.pourcentage) return row;
        throw new ConflictException('Classement validé');
      }
      const result = await client.query(`INSERT INTO classement_scores
        (hackathon_id,equipe_id,probleme_id,soumission_id,pourcentage,points) VALUES($1,$2,$3,$4,$5,$6)
        ON CONFLICT(hackathon_id,equipe_id,probleme_id) DO UPDATE SET
        soumission_id=EXCLUDED.soumission_id,pourcentage=EXCLUDED.pourcentage,points=EXCLUDED.points,atteint_le=now()
        WHERE EXCLUDED.pourcentage > classement_scores.pourcentage RETURNING *`,
        [score.hackathonId,score.equipeId,score.problemeId,score.soumissionId,score.pourcentage,
         Number(problem.points)*score.pourcentage/100]);
      if (result.rows.length) await this.event(client, 'score.updated', score);
      return result.rows[0] || previous.rows[0];
    });
  }
  async ranking(id: string, client: Pool | PoolClient = this.db.pool): Promise<any[]> {
    const result = await client.query(`SELECT equipe_id AS "equipeId", SUM(points)::float8 AS "totalPoints",
      RANK() OVER(ORDER BY SUM(points) DESC, MAX(atteint_le) ASC)::int AS rang,
      h.validated AS valide, COUNT(*) FILTER(WHERE pourcentage=100)::int AS "problemesResolus"
      FROM classement_scores s JOIN classement_hackathons h USING(hackathon_id)
      WHERE hackathon_id=$1 GROUP BY equipe_id,h.validated ORDER BY rang,equipe_id`, [id]);
    return result.rows;
  }
  async listScores(filters: {hackathonId?: string; equipeId?: string; problemeId?: string; soumissionId?: string}, limit=50, offset=0) {
    if (!Number.isInteger(limit) || limit<1 || limit>100 || !Number.isInteger(offset) || offset<0)
      throw new BadRequestException('limit doit être entre 1 et 100 ; offset positif ou nul');
    const values: any[] = [];
    const clauses: string[] = [];
    for (const [key,column] of Object.entries({hackathonId:'hackathon_id', equipeId:'equipe_id', problemeId:'probleme_id', soumissionId:'soumission_id'})) {
      const value=filters[key as keyof typeof filters];
      if (value!==undefined) {
        if (!value.length || value.length>64) throw new BadRequestException('Identifiant invalide');
        values.push(value);clauses.push(`s.${column}=$${values.length}`);
      }
    }
    values.push(limit,offset);
    const result=await this.db.pool.query(`SELECT s.hackathon_id AS "hackathonId", s.equipe_id AS "equipeId",
      s.probleme_id AS "problemeId", s.soumission_id AS "soumissionId", s.pourcentage::float8 AS pourcentage,
      s.points::float8 AS points, s.atteint_le AS "atteintLe", h.validated AS valide
      FROM classement_scores s JOIN classement_hackathons h USING(hackathon_id)
      ${clauses.length ? 'WHERE '+clauses.join(' AND ') : ''}
      ORDER BY s.atteint_le DESC,s.hackathon_id,s.equipe_id,s.probleme_id LIMIT $${values.length-1} OFFSET $${values.length}`,values);
    return result.rows;
  }
  async listHackathons() {
    const result=await this.db.pool.query(`SELECT h.hackathon_id AS "hackathonId",h.validated AS valide,
      COUNT(s.probleme_id)::int AS "nombreScores",COUNT(DISTINCT s.equipe_id)::int AS "nombreEquipes"
      FROM classement_hackathons h LEFT JOIN classement_scores s USING(hackathon_id)
      GROUP BY h.hackathon_id,h.validated ORDER BY h.hackathon_id`);
    return result.rows;
  }
  async resolvers(id: string, problem: string) {
    const result = await this.db.pool.query('SELECT equipe_id FROM classement_scores WHERE hackathon_id=$1 AND probleme_id=$2 AND pourcentage=100 ORDER BY equipe_id', [id,problem]);
    return result.rows.map(row => Number(row.equipe_id));
  }
  async validate(id: string, authorization?: string) {
    const serviceAuthorization = await this.clients.serviceToken();
    const hackathon = await this.clients.request('hackathon-service','/api/hackathons/'+id, undefined, serviceAuthorization);
    await this.access.organizer(hackathon.organisateurSub, authorization);
    if (!['TERMINE','TERMINEE','TERMINÉ','TERMINÉE','CLOTURE'].includes(hackathon.statut))
      throw new ConflictException('Le hackathon doit être terminé');
    return this.db.transaction(async client => {
      const state = await this.lock(client,id);
      if (state.validated) return this.ranking(id,client);
      const ranking = await this.ranking(id,client);
      if (!ranking.length) throw new NotFoundException('Classement vide');
      // Memberships are resolved before validating, so an absent MS2 leaves the board editable.
      for (const row of ranking) {
        const team = await this.clients.request('hackathon-service','/api/equipes/'+row.equipeId, undefined, serviceAuthorization);
        const registration = await this.clients.request('hackathon-service','/api/inscriptions?equipeId='+encodeURIComponent(row.equipeId)
          +'&hackathonId='+encodeURIComponent(id), undefined, serviceAuthorization);
        if (!team || String(team.id)!==String(row.equipeId) || !registration
            || String(registration.hackathonId)!==id || String(registration.equipeId)!==String(row.equipeId))
          throw new ConflictException('Équipe non inscrite au hackathon');
        const members = await this.clients.request('hackathon-service','/api/equipes/'+row.equipeId+'/membres', undefined, serviceAuthorization);
        if (!Array.isArray(members) || !members.length) throw new ConflictException('Membres de l’équipe indisponibles');
        for (const member of members) {
          const userId = String(member.utilisateurId ?? member.userId ?? "");
          if (!/^(?:[1-9][0-9]*|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$/i.test(userId)) throw new ConflictException('Identifiant de membre invalide');
          await client.query('INSERT INTO classement_outbox(target,payload) VALUES($1,$2)', ['talent', JSON.stringify({
            userId, equipeId: Number(row.equipeId), hackathonId: Number(id), titreHackathon: hackathon.titre, rang: row.rang,
            score: row.totalPoints, problemesResolus: row.problemesResolus,
          })]);
        }
      }
      await client.query('UPDATE classement_hackathons SET validated=true WHERE hackathon_id=$1',[id]);
      await this.event(client,'classement.validated',{ hackathonId:id });
      return this.ranking(id,client);
    });
  }
  async remove(id: string, team: string, problem: string, authorization?: string) {
    const hackathon = await this.clients.request('hackathon-service','/api/hackathons/'+id, undefined, await this.clients.serviceToken());
    await this.access.organizer(hackathon.organisateurSub,authorization);
    return this.db.transaction(async client => {
      if ((await this.lock(client,id)).validated) throw new ConflictException('Classement validé');
      const deleted = await client.query('DELETE FROM classement_scores WHERE hackathon_id=$1 AND equipe_id=$2 AND probleme_id=$3 RETURNING *',[id,team,problem]);
      if (!deleted.rowCount) throw new NotFoundException();
      await this.event(client,'score.deleted',{hackathonId:id,equipeId:team,problemeId:problem});
    });
  }
}
