'use strict';
const $=id=>document.getElementById(id);
const issuer='http://localhost:8180/realms/challengehub';
const redirect=location.origin+'/callback';
const clientId='execution-swagger';
let token=null,expires=0,demo=null,selected=null,busy=false;
const results={};
const labels={ms3:'Problèmes et inputs · PostgreSQL',ms6:'Meilleur score et classement · PostgreSQL',ms7:'Portfolio et participation · MongoDB',mail:'Candidature et état du contact · MongoDB'};
function message(text,error=false){$('message').textContent=text;$('message').className=error?'error':'';}
const b64=bytes=>btoa(String.fromCharCode(...bytes)).replaceAll('+','-').replaceAll('/','_').replace(/=+$/,'');
async function login(){
 const verifier=b64(crypto.getRandomValues(new Uint8Array(48)));
 const state=b64(crypto.getRandomValues(new Uint8Array(24)));
 sessionStorage.setItem('challengehub-oauth',JSON.stringify({verifier,state,created:Date.now()}));
 const challenge=b64(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(verifier))));
 const params=new URLSearchParams({client_id:clientId,response_type:'code',redirect_uri:redirect,scope:'openid',state,code_challenge:challenge,code_challenge_method:'S256',login_hint:'organisateur-demo',prompt:'login'});
 location.assign(issuer+'/protocol/openid-connect/auth?'+params);
}
async function finishLogin(){
 const params=new URLSearchParams(location.search);
 if(!params.has('code')&&!params.has('error'))return;
 const saved=JSON.parse(sessionStorage.getItem('challengehub-oauth')||'null');
 sessionStorage.removeItem('challengehub-oauth');history.replaceState({},'', '/');
 if(params.has('error'))throw new Error('Connexion annulée ou refusée par Keycloak.');
 if(!saved||saved.state!==params.get('state')||Date.now()-saved.created>600000)throw new Error('La connexion a expiré. Recommencez la connexion Keycloak.');
 const response=await fetch(issuer+'/protocol/openid-connect/token',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({grant_type:'authorization_code',client_id:clientId,redirect_uri:redirect,code:params.get('code'),code_verifier:saved.verifier})});
 if(!response.ok)throw new Error('Connexion Keycloak impossible. Vérifier le client public et le retour localhost:3000/callback.');
 const body=await response.json();token=body.access_token;expires=Date.now()+body.expires_in*1000;
 // Decode only to display identity. Every API verifies the signed token and its permissions.
 const segment=token.split('.')[1].replaceAll('-','+').replaceAll('_','/');
 const claims=JSON.parse(atob(segment));
 $('login').textContent=(claims.preferred_username||'Compte connecté')+' · Changer de compte';
 if(!claims.realm_access?.roles?.some(role=>['ORGANISATEUR','ADMIN'].includes(role)))message('Connectez-vous avec organisateur-demo pour lire le portfolio et la candidature de démonstration.',true);
 else message('Connexion réussie. Vous pouvez vérifier le parcours enregistré.');
}
async function api(service,path){
 const start=performance.now();
 const response=await fetch('/services/'+service+path,{headers:token?{Authorization:'Bearer '+token}:{}});
 const body=await response.json().catch(()=>({detail:'Réponse non JSON'}));
 if(!response.ok){
  const error=new Error(response.status===401?'Le jeton a expiré. Reconnectez-vous avec Keycloak.':response.status===403?'Accès refusé. Utilisez organisateur-demo ; les données privées restent protégées.':body.detail||body.message||'Microservice indisponible.');
  error.status=response.status;error.trace={service,method:'GET',path,status:response.status,donnees:body};throw error;
 }
 return {service,method:'GET',path,status:response.status,dureeMs:Math.round(performance.now()-start),donnees:body};
}
function show(id){
 selected=id;$('inspector-title').textContent=labels[id];
 $('inspector-meta').textContent=results[id]?'Réponses réelles reçues pendant cette vérification. Les écritures initiales ne sont pas relancées.':'Cette étape n’a pas encore été vérifiée.';
 $('response').textContent=JSON.stringify(results[id]||{etat:'non vérifié'},null,2);
}
function requireResult(condition,text){if(!condition)throw new Error(text);}
async function stage(id,read){
 const card=$('step-'+id);card.className='step running';card.querySelector('.state').textContent='Lecture en cours…';
 try{
  const {traces,proof}=await read();results[id]={base:labels[id],lectures:traces};
  card.className='step done';card.querySelector('.state').textContent='✓ Vérifié';$('proof-'+id).textContent=proof;
  const done=document.querySelectorAll('.step.done').length;$('progress').textContent=done+' / 4 vérifications';show(id);
 }catch(error){
  results[id]={erreur:error.message,...(error.trace?{lecture:error.trace}:{})};card.className='step failed';card.querySelector('.state').textContent='Échec';$('proof-'+id).textContent=error.message;show(id);throw error;
 }
}
async function run(){
 if(busy)return;
 if(!token||Date.now()>=expires){sessionStorage.setItem('challengehub-run-after-login','1');return login();}
 busy=true;$('run').disabled=true;message('Vérification en cours : lectures API uniquement.');
 for(const id of Object.keys(labels)){
  delete results[id];$('step-'+id).className='step';$('step-'+id).querySelector('.state').textContent='À vérifier';$('proof-'+id).textContent='En attente de lecture…';
 }
 $('progress').textContent='0 / 4 vérifications';
 try{
  await stage('ms3',async()=>{
   const traces=await Promise.all([api('ms3',`/api/problemes/${demo.problemeId}`),api('ms3',`/api/problemes/${demo.problemeId}/exemples`),api('ms2',`/api/hackathons/${demo.hackathonId}`)]);
   requireResult(traces[0].donnees.hackathonId===demo.hackathonId,'Le problème et le hackathon ne correspondent pas.');
   requireResult(traces[1].donnees.every(test=>test.visible===true),'Des tests non visibles sont présents dans la réponse publique.');
   return {traces,proof:`Problème #${demo.problemeId} enregistré · ${traces[1].donnees.length} input(s) visible(s).`};
  });
  await stage('ms6',async()=>{
   const traces=await Promise.all([api('ms6',`/api/classements/scores?hackathonId=${demo.hackathonId}&equipeId=${demo.equipeId}&problemeId=${demo.problemeId}`),api('ms6',`/api/classements/${demo.hackathonId}`)]);
   const score=traces[0].donnees.find(row=>row.soumissionId===demo.soumissionId);
   const ranking=traces[1].donnees.find(row=>String(row.equipeId)===String(demo.equipeId));
   requireResult(score&&ranking,'Le score de démonstration n’est plus la meilleure ligne enregistrée.');
   requireResult(ranking.valide===true,'Le classement n’est pas encore validé.');
   return {traces,proof:`${score.points} points enregistrés · rang ${ranking.rang} · classement validé.`};
  });
  await stage('ms7',async()=>{
   const traces=await Promise.all([api('ms7',`/api/portfolios/${demo.userId}`),api('ms7',`/api/recrutements/candidats?hackathonId=${demo.hackathonId}&top=1&problemeId=${demo.problemeId}`)]);
   const participation=traces[0].donnees.participations.find(p=>p.hackathonId===demo.hackathonId);
   requireResult(participation,'La participation n’a pas encore été enregistrée dans Talent.');
   requireResult(traces[1].donnees.some(c=>c.userId===demo.userId),'Le candidat n’apparaît pas dans le filtre top/résolveurs.');
   return {traces,proof:`Participation #${demo.hackathonId} en MongoDB · score ${participation.score} · candidat retrouvé via MS6.`};
  });
  await stage('mail',async()=>{
   const traces=[await api('ms7',`/api/recrutements/${demo.candidatureId}`)];const row=traces[0].donnees;
   requireResult(row.statut==='CONTACTE'&&row.dateContact,'La candidature n’a pas encore été contactée.');
   return {traces,proof:`CONTACTE · ${row.dateContact.replace('T',' ')} (serveur) · email initial consultable dans Mailpit.`};
  });
  message('4 / 4 vérifications réussies. Les données enregistrées correspondent au scénario ; aucun nouvel email n’a été envoyé.');
 }catch(error){message(error.message,true);}finally{busy=false;$('run').disabled=false;}
}
$('login').addEventListener('click',()=>login().catch(e=>message(e.message,true)));
$('run').addEventListener('click',()=>run().catch(e=>message(e.message,true)));
for(const button of document.querySelectorAll('[data-detail]'))button.addEventListener('click',()=>{show(button.dataset.detail);$('response').scrollIntoView({behavior:'smooth',block:'nearest'});});
$('copy').addEventListener('click',async()=>{try{await navigator.clipboard.writeText($('response').textContent);$('copy').textContent='JSON copié ✓';setTimeout(()=>$('copy').textContent='Copier le JSON',1800);}catch{message('Copiez le JSON directement dans le panneau de réponse.',true);}});
setInterval(()=>{
 if(!token)return;const seconds=Math.max(0,Math.floor((expires-Date.now())/1000));
 $('auth-status').textContent=seconds?`Session active · ${Math.floor(seconds/60)}:${String(seconds%60).padStart(2,'0')}`:'Session expirée · reconnectez-vous';
},1000);
(async()=>{
 try{
  const response=await fetch('/demo.json');if(!response.ok)throw new Error('Scénario de démonstration indisponible.');demo=await response.json();
  $('hack-id').textContent=demo.hackathonId;$('problem-id').textContent=demo.problemeId;$('team-id').textContent=demo.equipeId;
  await finishLogin();
  if(token&&sessionStorage.getItem('challengehub-run-after-login')){sessionStorage.removeItem('challengehub-run-after-login');await run();}
 }catch(error){message(error.message,true);}
})();

fetch('/teacher.json').then(response=>{if(!response.ok)throw new Error();return response.json();}).then(info=>{
 $('teacher-meta').textContent=`Préparé : hackathon ${info.hackathonId}, problème ${info.problemeId}, équipe ${info.equipeId}. Statut lors de la préparation : ${info.statut}. Aucune soumission n’avait été lancée ; le statut actuel reste à vérifier dans l’application.`;
 $('teacher-body').textContent=JSON.stringify(info.bodySoumission,null,2);
}).catch(()=>{$('teacher-meta').textContent='Prérequis de soutenance indisponibles. Consulter le guide.';});
