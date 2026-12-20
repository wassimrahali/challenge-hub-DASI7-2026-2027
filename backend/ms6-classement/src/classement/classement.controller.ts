import { Body, DefaultValuePipe, ParseIntPipe, Controller, Delete, Get, Headers, Param, Post, Query, ServiceUnavailableException } from '@nestjs/common';
import { ApiOAuth2, ApiBearerAuth, ApiSecurity, ApiTags, ApiOperation, ApiParam, ApiQuery } from '@nestjs/swagger';
import { ClassementService } from './classement.service';
import { ScoreDto } from './dto/score.dto';
import { Access } from '../auth';
import { Database } from '../database';

@ApiTags('Classements')
@Controller('api/classements')
export class ClassementController {
  constructor(private scores: ClassementService, private access: Access) {}
  @ApiOperation({summary:'MS5 → MS6 → MS3 : recevoir un score', description:'MS5 transmet le pourcentage. MS6 appelle MS3 via Eureka pour lire les points et vérifier le hackathon, puis conserve le meilleur score par équipe et problème. Autorisation par X-Internal-Token ou JWT MS5/ADMIN. Publie score.updated sur RabbitMQ via une table de reprise. Exemple : problème 2 à 100 points, pourcentage 50 donne 50 points.'})
  @Post('scores') @ApiBearerAuth() @ApiOAuth2(['openid'],'keycloak-login') @ApiSecurity('internal')
  async receive(@Body() body: ScoreDto, @Headers('x-internal-token') token?: string, @Headers('authorization') auth?: string) {
    await this.access.score(token,auth);
    return this.scores.receive(body);
  }
  @ApiOperation({summary:'Base PostgreSQL : lister les hackathons ayant un classement', description:'Lecture locale des tables classement_hackathons et classement_scores : identifiants, validation et nombres de scores/équipes. Aucun appel distant.'})
  @Get()
  listHackathons() { return this.scores.listHackathons(); }

  @ApiOperation({summary:'Base PostgreSQL : lister les meilleurs scores enregistrés', description:'JWT ADMIN, ORGANISATEUR, MS5 ou EXECUTION_OPERATOR avec audience classement-service requis. Filtrer par soumissionId pour retrouver la ligne reçue de MS5. Une seule meilleure soumission est conservée par équipe/problème : les tentatives inférieures ou égales ne remplacent pas cette ligne. Historique complet dans MS5. Lecture seule, sans recalcul ni appel distant.'})
  @ApiBearerAuth() @ApiOAuth2(['openid'],'keycloak-login')
  @ApiQuery({name:'hackathonId',required:false,example:'1'})
  @ApiQuery({name:'equipeId',required:false,example:'99051'})
  @ApiQuery({name:'problemeId',required:false,example:'2'})
  @ApiQuery({name:'soumissionId',required:false})
  @ApiQuery({name:'limit',required:false,example:50})
  @ApiQuery({name:'offset',required:false,example:0})
  @Get('scores')
  async listScores(@Headers('authorization') auth?: string,
      @Query('hackathonId') hackathonId?: string, @Query('equipeId') equipeId?: string,
      @Query('problemeId') problemeId?: string, @Query('soumissionId') soumissionId?: string,
      @Query('limit',new DefaultValuePipe(50),ParseIntPipe) limit?: number,
      @Query('offset',new DefaultValuePipe(0),ParseIntPipe) offset?: number) {
    await this.access.readScores(auth);
    return this.scores.listScores({hackathonId,equipeId,problemeId,soumissionId},limit,offset);
  }
  @ApiOperation({summary:'Consulter les points et le rang des équipes', description:'Lecture PostgreSQL locale. Utiliser après la route MS5 evaluate/{probleme_id}/score pour constater la transmission automatique.'})
  @ApiParam({name:'hackathonId',example:'1'})
  @Get(':hackathonId')
  ranking(@Param('hackathonId') id: string) { return this.scores.ranking(id); }
  @ApiOperation({summary:'MS7 → MS6 : consulter les équipes ayant résolu un problème', description:'Contrat disponible pour le client Feign de MS7. Retourne les identifiants des équipes à 100 %. Le filtre problemeId de MS7 déclenche cet appel Feign et associe les équipes aux participations visibles.'})
  @ApiParam({name:'hackathonId',example:'1'})
  @ApiQuery({name:'problemeId',example:'2',required:true})
  @Get(':hackathonId/resolveurs')
  resolvers(@Param('hackathonId') id: string, @Query('problemeId') problem: string) {
    return this.scores.resolvers(id,problem);
  }
  @ApiOperation({summary:'MS6 → MS2 puis MS7 : valider le classement final', description:'JWT ADMIN ou ORGANISATEUR propriétaire requis. Appelle MS2 pour vérifier un hackathon clôturé, l’équipe, son inscription et ses membres réels. Fige le classement et programme les participations vers MS7 POST /api/portfolios/participations avec un compte Keycloak MS6. Le planificateur retente les envois échoués. Les contrats MS2 sont disponibles ; une équipe absente, non inscrite ou sans membres bloque la validation sans figer le classement. Aucun corps JSON requis.'})
  @ApiParam({name:'hackathonId',example:'1'})
  @Post(':hackathonId/validation') @ApiBearerAuth() @ApiOAuth2(['openid'],'keycloak-login')
  validate(@Param('hackathonId') id: string, @Headers('authorization') auth?: string) {
    return this.scores.validate(id,auth);
  }
  @ApiOperation({summary:'MS6 → MS2 : supprimer un score avant validation', description:'Vérifie le propriétaire du hackathon auprès de MS2 avec un JWT ADMIN ou ORGANISATEUR. Refuse les classements déjà validés.'})
  @Delete(':hackathonId/equipes/:equipeId/problemes/:problemeId') @ApiBearerAuth() @ApiOAuth2(['openid'],'keycloak-login')
  remove(@Param('hackathonId') id: string, @Param('equipeId') team: string,
         @Param('problemeId') problem: string, @Headers('authorization') auth?: string) {
    return this.scores.remove(id,team,problem,auth);
  }
}
@Controller()
export class HealthController {
  constructor(private db: Database) {}
  @Get('health')
  async health() {
    try { await this.db.pool.query('SELECT 1'); return {status:'UP'}; }
    catch { throw new ServiceUnavailableException({status:'DOWN'}); }
  }
}
