import { Injectable, Logger, OnModuleInit, OnModuleDestroy } from '@nestjs/common';
import { connect, ChannelModel, ConfirmChannel } from 'amqplib';
import { Database } from './database';
import { Clients } from './clients';

@Injectable()
export class Runtime implements OnModuleInit, OnModuleDestroy {
  private readonly logger = new Logger(Runtime.name);
  private timer?: NodeJS.Timeout;
  private busy = false;
  private connection?: ChannelModel;
  private channel?: ConfirmChannel;
  private registered = false;
  private readonly instanceId = (process.env.INSTANCE_HOST || 'classement-service') + ':8086';
  private readonly registry = process.env.EUREKA_SERVER || 'http://eureka-server:8761/eureka/';
  constructor(private db: Database, private clients: Clients) {}
  async onModuleInit() {
    this.timer = setInterval(() => void this.tick(), Number(process.env.RETRY_INTERVAL_MS || 5000));
    void this.tick();
  }
  private async discovery() {
    if (process.env.EUREKA_ENABLED === 'false') return;
    const hostname = process.env.INSTANCE_HOST || 'classement-service';
    const url = this.registry + 'apps/CLASSEMENT-SERVICE';
    const response = this.registered
      ? await fetch(url + '/' + this.instanceId, {method:'PUT',signal:AbortSignal.timeout(3000)})
      : await fetch(url, {method:'POST', headers:{'Content-Type':'application/json'},signal:AbortSignal.timeout(3000),body:JSON.stringify({instance:{
          instanceId:this.instanceId,hostName:hostname,app:'CLASSEMENT-SERVICE',ipAddr:hostname,status:'UP',
          port:{$:8086,'@enabled':'true'},vipAddress:'classement-service',secureVipAddress:'classement-service',
          homePageUrl:'http://'+hostname+':8086/',healthCheckUrl:'http://'+hostname+':8086/health',
          dataCenterInfo:{'@class':'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',name:'MyOwn'},
        }})});
    this.registered = response.ok;
  }
  private async publish(payload: any) {
    if (!this.channel) {
      if (!process.env.RABBITMQ_URL) throw new Error('RabbitMQ non configuré');
      const connection = await connect(process.env.RABBITMQ_URL, {timeout:3000});
      connection.on('error', () => { this.channel = undefined; });
      connection.on('close', () => { this.channel = undefined; this.connection = undefined; });
      this.connection = connection;
      this.channel = await connection.createConfirmChannel();
      await this.channel.assertExchange('challengehub.rankings','topic',{durable:true});
      await this.channel.assertQueue('classements.events',{durable:true});
      await this.channel.bindQueue('classements.events','challengehub.rankings','#');
    }
    await new Promise<void>((resolve,reject) => {
      const timeout = setTimeout(() => reject(new Error('Confirmation RabbitMQ expirée')),4000);
      this.channel!.publish('challengehub.rankings',payload.type,Buffer.from(JSON.stringify(payload)),
        {persistent:true,contentType:'application/json',messageId:payload.eventId}, error => {
          clearTimeout(timeout);
          if (error) reject(error); else resolve();
        });
    });
  }
  async tick() {
    if (this.busy) return;
    this.busy = true;
    try {
      try { await this.discovery(); }
      catch (error) {
        this.registered = false;
        this.logger.warn('Enregistrement Eureka indisponible: '+(error as Error).message);
      }
      for (let i=0;i<20;i++) {
        const found = await this.db.transaction(async client => {
          const {rows} = await client.query('SELECT * FROM classement_outbox WHERE next_attempt<=now() ORDER BY id FOR UPDATE SKIP LOCKED LIMIT 1');
          if (!rows.length) return false;
          const event = rows[0];
          try {
            if (event.target === 'talent') {
              await this.clients.request('talent-service','/api/portfolios/participations',event.payload,await this.clients.serviceToken());
            } else await this.publish(event.payload);
            await client.query('DELETE FROM classement_outbox WHERE id=$1',[event.id]);
          } catch (error) {
            this.logger.warn('Événement '+event.id+' reporté: '+(error as Error).message);
            await client.query("UPDATE classement_outbox SET attempts=attempts+1,next_attempt=now()+($2 * interval '1 second') WHERE id=$1",
              [event.id,Math.min(300,5*2**Math.min(event.attempts,6))]);
          }
          return true;
        });
        if (!found) break;
      }
    } catch (error) { this.logger.error((error as Error).message); }
    finally { this.busy = false; }
  }
  async onModuleDestroy() {
    clearInterval(this.timer);
    while (this.busy) await new Promise(resolve=>setTimeout(resolve,100));
    if (this.connection) await this.connection.close();
    if (this.registered) await fetch(this.registry+'apps/CLASSEMENT-SERVICE/'+this.instanceId,{method:'DELETE',signal:AbortSignal.timeout(3000)}).catch(()=>{});
  }
}
