import http from 'node:http';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
const root=path.dirname(fileURLToPath(import.meta.url));
const services={ms2:8082,ms3:8083,ms5:8085,ms6:8086,ms7:8087};
const files={'/':'index.html','/callback':'index.html','/app.js':'app.js','/style.css':'style.css'};
const send=(res,status,body,type='application/json')=>{res.writeHead(status,{'Content-Type':type,'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer'});res.end(body);};
http.createServer(async(req,res)=>{
 try {
  const url=new URL(req.url,'http://localhost');
  if(req.method!=='GET') return send(res,405,JSON.stringify({detail:'Cette démonstration utilise uniquement des lectures.'}));
  if(url.pathname==='/teacher.json') return send(res,200,await readFile(path.join(root,'../documentation/technical/demo-soutenance.json')));
  if(url.pathname==='/teacher-guide') return send(res,200,await readFile(path.join(root,'../documentation/technical/soutenance-communications.md')),'text/plain; charset=utf-8');
  if(url.pathname==='/demo.json') return send(res,200,await readFile(path.join(root,'../documentation/technical/demo-communications.json')));
  if(url.pathname==='/guide') return send(res,200,await readFile(path.join(root,'../documentation/technical/communications-completes-swagger.md')),'text/plain; charset=utf-8');
  const match=url.pathname.match(/^\/services\/(ms2|ms3|ms5|ms6|ms7)(\/api\/.*)$/);
  if(match){
   const target=`http://127.0.0.1:${services[match[1]]}${match[2]}${url.search}`;
   const response=await fetch(target,{headers:{Accept:'application/json',...(req.headers.authorization?{Authorization:req.headers.authorization}:{})},signal:AbortSignal.timeout(15000),redirect:'error'});
   return send(res,response.status,await response.text());
  }
  if(files[url.pathname]){
   const type=url.pathname.endsWith('.js')?'text/javascript':url.pathname.endsWith('.css')?'text/css':'text/html';
   return send(res,200,await readFile(path.join(root,'public',files[url.pathname])),type+'; charset=utf-8');
  }
  send(res,404,JSON.stringify({detail:'Page introuvable'}));
 } catch(error){send(res,502,JSON.stringify({detail:error.name==='TimeoutError'?'Le microservice ne répond pas.':'Service indisponible. Vérifier Docker.'}));}
}).listen(3000,'127.0.0.1',()=>process.stdout.write('Démonstration : http://localhost:3000\n'));
