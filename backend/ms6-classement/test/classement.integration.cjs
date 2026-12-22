const { test } = require('node:test');
const assert = require('node:assert/strict');
const { Database } = require('../dist/database');
const { ClassementService } = require('../dist/classement/classement.service');

test('meilleur score concurrent, total, resolveurs et gel du classement', async () => {
  if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL doit pointer vers une base de test PostgreSQL');
  const db = new Database();
  await db.onModuleInit();
  const id = String(Date.now());
  let teamHackathon=id;
  const clients = { request: async (service, path) => {
    if (path.includes('/inscriptions')) return [{hackathonId:id,equipeId:'1'}];
    if (path.startsWith('/api/equipes/') && !path.endsWith('/membres')) return {hackathonId:teamHackathon};
    if (path.includes('/membres')) return [{ utilisateurId: "ca6d1162-993f-4b46-a70f-98225dccb000" }];
    if (service === 'probleme-service') return { hackathonId: id, points: 200 };
    return { titre: 'Test', organisateurId: 12, statut: 'CLOTURE' };
  }};
  const service = new ClassementService(db, clients, { organizer: async () => {} });
  const score = { hackathonId: id, equipeId: '1', problemeId: '2', soumissionId: 's1', pourcentage: 50 };
  try {
    await service.receive(score);
    assert.equal((await service.listScores({hackathonId:id,soumissionId:'s1'}))[0].points,100);
    await Promise.all([100,75,90,50].map(value => service.receive({ ...score, pourcentage:value, soumissionId:'s'+value })));
    const [row] = await service.ranking(id);
    assert.equal(row.totalPoints,200);
    assert.equal(row.rang,1);
    const persisted=await service.listScores({hackathonId:id,equipeId:'1',problemeId:'2'});
    assert.equal(persisted.length,1);
    assert.equal(persisted[0].soumissionId,'s100');
    assert.equal(persisted[0].pourcentage,100);
    assert.deepEqual(await service.listScores({hackathonId:id,soumissionId:'s1'}),[]);
    assert.deepEqual(await service.listScores({hackathonId:id},1,1),[]);
    await assert.rejects(service.listScores({},101,0),/limit/);
    assert.equal((await service.listHackathons()).find(row=>row.hackathonId===id).nombreScores,1);
    assert.deepEqual(await service.resolvers(id,'2'),[1]);
    teamHackathon='another-hackathon';
    await assert.rejects(service.validate(id),/Équipe non inscrite/);
    assert.equal((await service.ranking(id))[0].valide,false);
    teamHackathon=id;
    const [validated] = await service.validate(id);
    assert.equal(validated.valide,true);
    const delivered = await db.pool.query("SELECT payload FROM classement_outbox WHERE target='talent' AND payload->>'hackathonId'=$1",[id]);
    assert.equal(delivered.rows.length,1);
    assert.equal(delivered.rows[0].payload.userId,"ca6d1162-993f-4b46-a70f-98225dccb000");
    assert.equal(delivered.rows[0].payload.equipeId,1);
    await assert.rejects(service.receive({ ...score, pourcentage:25 }), /Classement validé/);
    await assert.rejects(service.remove(id,'1','2'), /Classement validé/);
  } finally {
    await db.pool.query('DELETE FROM classement_outbox WHERE payload->\'data\'->>\'hackathonId\'=$1 OR payload->>\'hackathonId\'=$1',[id]);
    await db.pool.query('DELETE FROM classement_scores WHERE hackathon_id=$1',[id]);
    await db.pool.query('DELETE FROM classement_hackathons WHERE hackathon_id=$1',[id]);
    await db.onModuleDestroy();
  }
});
