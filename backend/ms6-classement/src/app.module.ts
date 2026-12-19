import { Module } from '@nestjs/common';
import { Database } from './database';
import { Clients } from './clients';
import { Access } from './auth';
import { Runtime } from './runtime';
import { ClassementService } from './classement/classement.service';
import { ClassementController, HealthController } from './classement/classement.controller';
@Module({controllers:[ClassementController,HealthController],providers:[Database,Clients,Access,ClassementService,Runtime]})
export class AppModule {}
