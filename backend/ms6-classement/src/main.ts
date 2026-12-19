import 'reflect-metadata';
import { NestFactory } from '@nestjs/core';
import { ValidationPipe } from '@nestjs/common';
import { SwaggerModule, DocumentBuilder } from '@nestjs/swagger';
import { AppModule } from './app.module';

async function main() {
  const app = await NestFactory.create(AppModule);
  app.useGlobalPipes(new ValidationPipe({transform:true,whitelist:true,forbidNonWhitelisted:true}));
  app.enableShutdownHooks();
  const document = SwaggerModule.createDocument(app,new DocumentBuilder().setTitle('MS6 Classement')
    .setDescription('Communications : reçoit les scores de MS5, lit les points dans MS3, vérifie le hackathon et ses membres dans MS2, transmet les participations à MS7. Eureka pour la découverte, RabbitMQ et reprise PostgreSQL pour les événements.').setVersion('1.0').addBearerAuth()
    .addApiKey({type:'apiKey',in:'header',name:'X-Internal-Token'},'internal').build());
  SwaggerModule.setup('docs',app,document,{jsonDocumentUrl:'/openapi.json'});
  await app.listen(Number(process.env.PORT || 8086),'0.0.0.0');
}
void main();
