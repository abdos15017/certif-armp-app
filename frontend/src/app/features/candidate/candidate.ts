import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize, Observable, timeout } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
import { ManagementDialog } from '../management-dialog';
interface Session {openEnded:boolean;id:string;title:string;status:string;scheduledAt:string;durationMinutes:number;admission:string|null;attemptId:string|null;attemptStatus:string|null;language:string|null;readyLanguage:string|null}
interface Question {id:string;position:number;prompt:string;options:{code:string;text:string}[];selectedCode:string|null;serverRevision:number}
interface Attempt {id:string;language:string;expiresAt:string;serverNow:string;questions:Question[]}
@Component({imports:[FormsModule,RouterLink,DatePipe,ManagementDialog],templateUrl:'./candidate.html',styleUrl:'./candidate.css'})
export class Candidate {
 private http=inject(HttpClient); private auth=inject(AuthApi); private destroy=inject(DestroyRef);
 protected sessions=signal<Session[]>([]); protected chosen=signal<Session|null>(null);
 protected attempt=signal<Attempt|null>(null); protected result=signal<{score_percent:number;status:string}|null>(null);
 protected step=signal(1); protected index=signal(0); protected busy=signal(false); protected error=signal(''); protected info=signal('');
 protected confirm=signal(false); protected waiting=signal(false); protected seconds=signal(0); protected marks=signal<Set<string>>(new Set());
 protected language='FR'; protected attemptId=signal(sessionStorage.getItem('armp-attempt')||'');
 protected question=computed(()=>this.attempt()?.questions[this.index()]);
 protected answered=computed(()=>this.attempt()?.questions.filter(q=>q.selectedCode!==null).length||0);
 protected clock=computed(()=>{const n=this.seconds();return [Math.floor(n/3600),Math.floor(n/60)%60,n%60].map(v=>String(v).padStart(2,'0')).join(':');});
 protected interrupted=signal(!!sessionStorage.getItem('armp-network-incident'));
 private pulsePending=false;
 private deadline=0; private ticks=0;
 constructor(){
  if(this.interrupted())this.reportIncident();else this.refresh();
  const offline=()=>this.networkLost();const online=()=>this.reportIncident();
  window.addEventListener('offline',offline);window.addEventListener('online',online);
  this.destroy.onDestroy(()=>{window.removeEventListener('offline',offline);window.removeEventListener('online',online);});
  const timer=setInterval(()=>{this.seconds.set(Math.max(0,Math.ceil((this.deadline-performance.now())/1000)));if(++this.ticks%5===0&&!this.busy()&&!this.result()) {
   if(this.attempt()&&this.seconds()===0) this.loadResult();
   else if(this.attempt()) this.pulse();
   else if(this.waiting()) this.refresh();
  }if(this.interrupted()&&this.ticks%5===0)this.reportIncident();},1000);
  this.destroy.onDestroy(()=>clearInterval(timer));
 }
 private run<T>(request:Observable<T>,next:(v:T)=>void,failed?:(e:HttpErrorResponse)=>void){
  if(this.busy())return;this.busy.set(true);this.error.set('');
  request.pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.busy.set(false))).subscribe({next,error:(e:HttpErrorResponse)=>{
   if(e.status===0 && this.attempt()){this.networkLost();return;}
   if(failed)failed(e);else this.error.set(e.status===401?'Session expirée ou remplacée. Reconnectez-vous.':e.status===409?'La session a changé. Actualisez avant de réessayer.':'Opération impossible. Réessayez, votre temps continue de s’écouler.');
  }});
 }
 protected refresh(){
  this.run(this.http.get<Session[]>('/api/v1/candidate/sessions'),rows=>{
   this.sessions.set(rows);const current=rows.find(s=>s.attemptStatus==='IN_PROGRESS');
   if(current){this.chosen.set(current);this.language=current.language||'FR';this.attemptId.set(current.attemptId!);sessionStorage.setItem('armp-attempt',current.attemptId!);setTimeout(()=>this.loadAttempt());return;}
   const selected=rows.find(s=>s.id===this.chosen()?.id);
   if(selected){this.chosen.set(selected);if(this.waiting()&&selected.status==='SCHEDULED')setTimeout(()=>this.ready());}
  },e=>{if(e.status===401&&this.attemptId())setTimeout(()=>this.loadResult());else this.error.set('Impossible de charger vos sessions. Reconnectez-vous si nécessaire.');});
 }
 protected choose(s:Session){this.chosen.set(s);this.language=s.language||s.readyLanguage||'FR';this.step.set(1);this.waiting.set(false);}
 protected ready(){const s=this.chosen();if(!s)return;this.run(this.auth.postWithCsrf(`/api/v1/sessions/${s.id}/ready`,{language:this.language}),()=>{this.waiting.set(true);this.info.set('Présence confirmée. En attente du lancement par le Manager.');});}
 protected start(){const s=this.chosen();if(!s)return;if(s.status==='SCHEDULED'){this.ready();return;}
  this.run(this.auth.postWithCsrf<{id:string}>(`/api/v1/sessions/${s.id}/enter`,{language:this.language}),a=>{this.attemptId.set(a.id);sessionStorage.setItem('armp-attempt',a.id);setTimeout(()=>this.loadAttempt());});
 }
 protected loadAttempt(){if(this.interrupted())return;this.run(this.http.get<Attempt>('/api/v1/attempts/me/current'),a=>{
  this.attempt.set(a);this.attemptId.set(a.id);sessionStorage.setItem('armp-attempt',a.id);this.deadline=performance.now()+Math.max(0,Date.parse(a.expiresAt)-Date.parse(a.serverNow));this.seconds.set(Math.max(0,Math.ceil((this.deadline-performance.now())/1000)));this.waiting.set(false);this.pulse();
 },e=>{if(e.status===401||e.status===404||e.status===409){this.attempt.set(null);setTimeout(()=>this.loadResult());}else this.error.set('Connexion interrompue. Réessayez pour reprendre.');});}
 private networkLost(){
  if(!this.attempt()&&!this.interrupted())return;
  const id=this.attempt()?.id||sessionStorage.getItem('armp-network-incident');if(!id)return;
  sessionStorage.setItem('armp-network-incident',id);this.interrupted.set(true);this.confirm.set(false);this.attempt.set(null);this.chosen.set(null);this.error.set('');this.info.set('');
  this.reportIncident();
 }
 private reportIncident(){
  const id=sessionStorage.getItem('armp-network-incident');if(!id||this.pulsePending)return;
  this.pulsePending=true;
  this.auth.postWithCsrf(`/api/v1/attempts/${id}/network-incident`,null).pipe(timeout(10000),takeUntilDestroyed(this.destroy),finalize(()=>this.pulsePending=false)).subscribe({next:()=>sessionStorage.removeItem('armp-network-incident'),error:()=>{/* Retried on reconnection; server presence lease also expires. */}});
 }
 private pulse(){
  const a=this.attempt();if(!a||this.pulsePending||this.interrupted())return;this.pulsePending=true;
  this.auth.postWithCsrf<{status:string;serverNow:string;expiresAt:string}>(`/api/v1/attempts/${a.id}/heartbeat`,null).pipe(timeout(10000),takeUntilDestroyed(this.destroy),finalize(()=>this.pulsePending=false)).subscribe({next:p=>{
   if(p.status==='CANCELLED'){this.interrupted.set(true);this.attempt.set(null);this.chosen.set(null);return;}
   if(p.status==='FINALIZED'){this.loadResult();return;}
   this.deadline=performance.now()+Math.max(0,Date.parse(p.expiresAt)-Date.parse(p.serverNow));
  },error:e=>{if(e.status===0||e.name==='TimeoutError')this.networkLost();else if(e.status===401)this.error.set('Session expirée ou remplacée. Reconnectez-vous.');}});
 }
 protected save(code:string){const a=this.attempt(),q=this.question();if(!a||!q)return;
  this.run(this.auth.writeWithCsrf<{serverRevision:number}>('PUT',`/api/v1/attempts/${a.id}/answers/${q.id}`,{selectedCode:code,clientRevision:q.serverRevision}),saved=>{
   this.attempt.update(v=>v?{...v,questions:v.questions.map(row=>row.id===q.id?{...row,selectedCode:code,serverRevision:saved.serverRevision}:row)}:v);this.info.set('Réponse enregistrée.');
  },()=>{this.error.set('Réponse non confirmée. Actualisez pour vérifier avant de réessayer.');});
 }
 protected mark(){const q=this.question();if(q)this.marks.update(old=>{const n=new Set(old);if(n.has(q.id))n.delete(q.id);else n.add(q.id);return n;});}
 protected finish(){this.run(this.auth.postWithCsrf(`/api/v1/attempts/${this.attemptId()}/submit`,{confirmed:true}),()=>{this.confirm.set(false);this.attempt.set(null);setTimeout(()=>this.loadResult());},()=>{this.confirm.set(false);setTimeout(()=>this.loadResult());});}
 protected loadResult(){if(!this.attemptId())return;this.run(this.http.get<{score_percent:number;status:string}>(`/api/v1/attempts/${this.attemptId()}/result`),r=>{this.result.set(r);this.attempt.set(null);this.error.set('');},()=>this.error.set('Résultat non disponible. La session peut être annulée, la finalisation en cours ou le délai de consultation expiré. Réessayez ou contactez le Manager.'));}
}
