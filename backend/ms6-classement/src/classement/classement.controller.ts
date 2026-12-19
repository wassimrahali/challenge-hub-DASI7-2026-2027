import { Body, Controller, Delete, Get, Headers, Param, Post, Query, ServiceUnavailableException } from '@nestjs/common';
import { ApiBearerAuth, ApiSecurity, ApiTags, ApiOperation, ApiParam, ApiQuery } from '@nestjs/swagger';
import { ClassementService } from './classement.service';
import { ScoreDto } from './dto/score.dto';
import { Access } from '../auth';
import { Database } from '../database';

@ApiTags('Classements')
@Controller('api/classements')
export class ClassementController {
  constructor(private scores: ClassementService, private access: Access) {}
  @ApiOperation({summary:'MS5 → MS6 → MS3 : recevoir un score', description:'MS5 transmet le pourcentage. MS6 appelle MS3 via Eureka pour lire les points et vérifier le hackathon, puis conserve le meilleur score par équipe et problème. Autorisation par X-Internal-Token ou JWT MS5/ADMIN. Publie score.updated sur RabbitMQ via une table de reprise. Exemple : problème 2 à 100 points, pourcentage 50 donne 50 points.'})
  @Post('scores') @ApiBearerAuth() @ApiSecurity('internal')
  async receive(@Body() body: ScoreDto, @Headers('x-internal-token') token?: string, @Headers('authorization') auth?: string) {
    await this.access.score(token,auth);
    return this.scores.receive(body);
  }
  @ApiOperation({summary:'Consulter les points et le rang des équipes', description:'Lecture PostgreSQL locale. Utiliser après la route MS5 evaluate/{probleme_id}/score pour constater la transmission automatique.'})
  @ApiParam({name:'hackathonId',example:'1'})
  @Get(':hackathonId')
  ranking(@Param('hackathonId') id: string) { return this.scores.ranking(id); }
  @ApiOperation({summary:'MS7 → MS6 : consulter les équipes ayant résolu un problème', description:'Contrat disponible pour le client Feign de MS7. Retourne les identifiants des équipes à 100 %. Le service de recherche de candidats MS7 actuel filtre ses participations locales et ne déclenche pas cet appel.'})
  @ApiParam({name:'hackathonId',example:'1'})
  @ApiQuery({name:'problemeId',example:'2',required:true})
  @Get(':hackathonId/resolveurs')
  resolvers(@Param('hackathonId') id: string, @Query('problemeId') problem: string) {
    return this.scores.resolvers(id,problem);
  }
  @ApiOperation({summary:'MS6 → MS2 puis MS7 : valider le classement final', description:'JWT ADMIN ou ORGANISATEUR propriétaire requis. Appelle MS2 pour vérifier un hackathon clôturé et obtenir GET /api/equipes/{equipeId}/membres. Fige le classement et programme les participations vers MS7 POST /api/portfolios/participations avec un compte Keycloak MS6. Le planificateur retente les envois échoués. La route des membres manque dans MS2 actuel : la validation finale reste bloquée. Aucun corps JSON requis.'})
  @ApiParam({name:'hackathonId',example:'1'})
  @Post(':hackathonId/validation') @ApiBearerAuth()
  validate(@Param('hackathonId') id: string, @Headers('authorization') auth?: string) {
    return this.scores.validate(id,auth);
  }
  @ApiOperation({summary:'MS6 → MS2 : supprimer un score avant validation', description:'Vérifie le propriétaire du hackathon auprès de MS2 avec un JWT ADMIN ou ORGANISATEUR. Refuse les classements déjà validés.'})
  @Delete(':hackathonId/equipes/:equipeId/problemes/:problemeId') @ApiBearerAuth()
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
