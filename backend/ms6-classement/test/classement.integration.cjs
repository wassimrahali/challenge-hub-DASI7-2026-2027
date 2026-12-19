const { test } = require('node:test');
const assert = require('node:assert/strict');
const { Database } = require('../dist/database');
const { ClassementService } = require('../dist/classement/classement.service');

test('meilleur score concurrent, total, resolveurs et gel du classement', async () => {
  if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL doit pointer vers une base de test PostgreSQL');
  const db = new Database();
  await db.onModuleInit();
  const id = String(Date.now());
  const clients = { request: async (service, path) => {
    if (path.includes('/membres')) return [{ utilisateurId: 42 }];
    if (service === 'probleme-service') return { hackathonId: id, points: 200 };
    return { titre: 'Test', organisateurId: 12, statut: 'CLOTURE' };
  }};
  const service = new ClassementService(db, clients, { organizer: async () => {} });
  const score = { hackathonId: id, equipeId: '1', problemeId: '2', soumissionId: 's1', pourcentage: 50 };
  try {
    await service.receive(score);
    await Promise.all([100,75,90,50].map(value => service.receive({ ...score, pourcentage:value, soumissionId:'s'+value })));
    const [row] = await service.ranking(id);
    assert.equal(row.totalPoints,200);
    assert.equal(row.rang,1);
    assert.deepEqual(await service.resolvers(id,'2'),[1]);
    const [validated] = await service.validate(id);
    assert.equal(validated.valide,true);
    await assert.rejects(service.receive({ ...score, pourcentage:25 }), /Classement validé/);
    await assert.rejects(service.remove(id,'1','2'), /Classement validé/);
  } finally {
    await db.pool.query('DELETE FROM classement_outbox WHERE payload->\'data\'->>\'hackathonId\'=$1 OR payload->>\'hackathonId\'=$1',[id]);
    await db.pool.query('DELETE FROM classement_scores WHERE hackathon_id=$1',[id]);
    await db.pool.query('DELETE FROM classement_hackathons WHERE hackathon_id=$1',[id]);
    await db.onModuleDestroy();
  }
});
