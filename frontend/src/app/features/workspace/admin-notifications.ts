import { Component, DestroyRef, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { timer, switchMap, catchError, EMPTY } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
interface Notice { kind?:string;decision?:string|null; id:number; message:string; readAt:string|null; createdAt:string }
@Component({selector:'app-admin-notifications',imports:[DatePipe],template:`
<details><summary [attr.aria-label]="'Notifications : '+unread()+' non lues'" title="Notifications">
<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"/></svg>
@if(unread()>0){<span class="badge" aria-hidden="true">{{unread() > 99 ? '99+' : unread()}}</span>}
</summary>
<div class="notices" role="region" aria-label="Alertes administrateur">
@for(n of notices();track n.id){<article><time>{{n.createdAt | date:'dd/MM/yyyy HH:mm':'UTC'}} UTC</time><p>{{n.message}}</p>@if(n.kind==='CANDIDATE_REACTIVATION_REQUEST'&&!n.decision){<div class="paired-actions"><button type="button" [disabled]="deciding()" (click)="decide(n.id,true)">Approuver</button><button type="button" [disabled]="deciding()" (click)="decide(n.id,false)">Refuser</button></div>}@if(n.decision){<p>{{n.decision==='APPROVED'?'Réactivation approuvée':'Demande refusée'}}</p>}@if(!n.readAt){<button type="button" (click)="read(n.id)">Marquer comme lue</button>}</article>}@empty{<p>Aucune alerte.</p>}
@if(error()){<p role="alert">{{error()}}</p>}
</div></details>`,styles:`:host{position:relative} summary{position:relative;display:grid;place-items:center;width:42px;height:42px;cursor:pointer;border-radius:50%;list-style:none}summary::-webkit-details-marker{display:none}summary:hover{background:#ffffff50}summary:focus-visible{outline:2px solid #165c36}summary svg{width:25px;height:25px;fill:none;stroke:currentColor;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}.badge{position:absolute;top:-2px;right:-4px;min-width:18px;height:18px;padding:0 3px;border-radius:12px;background:#b52626;color:white;font-size:11px;line-height:18px;text-align:center;font-weight:700;border:2px solid #fff}.notices{position:absolute;right:0;top:2rem;width:min(28rem,80vw);max-height:65vh;overflow:auto;background:white;color:#163b29;border:1px solid #cbded0;border-radius:8px;padding:1rem;z-index:20;box-shadow:0 8px 24px #0003}article{padding:.75rem 0;border-bottom:1px solid #ddd}p{overflow-wrap:anywhere}button{padding:.5rem;cursor:pointer}`})
export class AdminNotifications {
 protected deciding=signal(false);
 protected decide(id:number,approved:boolean){if(this.deciding())return;this.deciding.set(true);this.auth.postWithCsrf('/api/v1/admin/notifications/'+id+'/decision',{approved}).pipe(takeUntilDestroyed(this.destroy)).subscribe({next:()=>{this.deciding.set(false);this.notices.update(rows=>rows.map(n=>n.id===id?{...n,decision:approved?'APPROVED':'REJECTED',readAt:new Date().toISOString()}:n));},error:()=>{this.deciding.set(false);this.error.set('Décision impossible. Actualisez les notifications.');}});}
 private readonly http=inject(HttpClient);private readonly auth=inject(AuthApi);private readonly destroy=inject(DestroyRef);
 protected readonly notices=signal<Notice[]>([]);protected readonly error=signal('');
 protected unread(){return this.notices().filter(n=>!n.readAt).length;}
 constructor(){timer(0,30000).pipe(switchMap(()=>this.http.get<Notice[]>('/api/v1/admin/notifications').pipe(catchError(()=>{this.error.set('Impossible de charger les alertes.');return EMPTY;}))),takeUntilDestroyed(this.destroy)).subscribe(rows=>{this.notices.set(rows);this.error.set('');});}
 protected read(id:number){this.auth.postWithCsrf('/api/v1/admin/notifications/'+id+'/read',null).pipe(takeUntilDestroyed(this.destroy)).subscribe({next:()=>this.notices.update(rows=>rows.map(n=>n.id===id?{...n,readAt:new Date().toISOString()}:n)),error:()=>this.error.set('Impossible de marquer cette alerte comme lue.')});}
}
