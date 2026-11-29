import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { finalize } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
interface SignatoryVersion {id:string;name:string;createdAt:string;current:boolean}
@Component({imports:[FormsModule,DatePipe],styleUrls:['../management.css','./signatory.css'],template:`
<section class="signature-page"><header class="signature-header"><img src="/armp-logo.webp" alt="ARMP"/><div><h1>Président et signature</h1><p>Autorité de Régulation de la Commande Publique</p></div></header><div class="signature-content"><p>Le nom et la signature seront intégrés aux nouveaux certificats. Les documents déjà émis conservent leur signataire.</p>
<form (ngSubmit)="save()"><label><span>Nom du président <span class="required">*</span></span><input name="name" [(ngModel)]="name" maxlength="200" required [disabled]="busy()" /></label>
@if(id()){<p>Signature actuellement enregistrée</p><img [src]="'/api/v1/certificate-signatory/signature?v='+id()" alt="Signature du président"/>}
<label>Signature PNG ou JPEG (2 Mo maximum) <input type="file" accept="image/png,image/jpeg" (change)="pick($event)" [disabled]="busy()" required/></label>
<p>Pour changer le président, indiquez son nom et chargez sa signature.</p><div class="paired-actions"><button class="armp-button" [disabled]="busy()||!file||!name.trim()">Enregistrer</button><button type="button" class="armp-button secondary" [disabled]="busy()" (click)="load()">Annuler</button></div></form><p role="status">{{message()}}</p>
<section class="signature-history" aria-labelledby="history-title"><h2 id="history-title">Historique des présidents et signatures</h2>
<p>Chaque enregistrement conserve le nom et la signature précédents.</p>
@if(historyError()){<p role="alert">{{historyError()}}</p><button type="button" class="armp-button secondary" (click)="loadHistory()">Réessayer</button>}
@if(historyBusy()){<p role="status">Chargement de l’historique…</p>}
<div class="history-table"><table><thead><tr><th>Président</th><th>Enregistré le</th><th>Statut</th><th>Signature</th></tr></thead><tbody>
@for(version of versions();track version.id){<tr><td>{{version.name}}</td><td>{{version.createdAt | date:'dd/MM/yyyy à HH:mm'}}</td><td><span class="history-status" [class.current]="version.current">{{version.current?'Actuel':'Archivé'}}</span></td><td><button type="button" class="armp-button secondary" [attr.aria-expanded]="preview()?.id===version.id" (click)="preview.set(preview()?.id===version.id?null:version)">Consulter</button></td></tr>}
@empty{ @if(!historyBusy()&&!historyError()){<tr><td colspan="4">Aucun président enregistré.</td></tr>} }
</tbody></table></div>
<nav class="history-pagination" aria-label="Pagination de l’historique"><button type="button" class="armp-button secondary" [disabled]="page()===0||historyBusy()" (click)="loadHistory(page()-1)">Précédent</button><span>{{total()}} enregistrement(s) · Page {{page()+1}}</span><button type="button" class="armp-button secondary" [disabled]="(page()+1)*10>=total()||historyBusy()" (click)="loadHistory(page()+1)">Suivant</button></nav>
@if(preview();as selected){<div class="history-preview"><h3>Signature — {{selected.name}}</h3><img [src]="'/api/v1/certificate-signatory/history/'+selected.id+'/signature'" [alt]="'Signature de '+selected.name" (error)="previewError.set(true)"/>@if(previewError()){<p role="alert">La signature n’a pas pu être chargée.</p>}<button type="button" class="armp-button secondary" (click)="preview.set(null);previewError.set(false)">Fermer</button></div>}
</section></div></section>`})
export class Signatory {
 private http=inject(HttpClient);private auth=inject(AuthApi);protected id=signal<string|null>(null);protected name='';protected file:File|null=null;protected busy=signal(false);protected message=signal('');
 protected versions=signal<SignatoryVersion[]>([]);protected total=signal(0);protected page=signal(0);protected historyBusy=signal(false);protected historyError=signal('');protected preview=signal<SignatoryVersion|null>(null);protected previewError=signal(false);
 constructor(){this.load();this.loadHistory();}
 protected loadHistory(page=0){this.historyBusy.set(true);this.historyError.set('');this.preview.set(null);this.previewError.set(false);this.http.get<{items:SignatoryVersion[];total:number}>('/api/v1/certificate-signatory/history',{params:{page,size:10}}).pipe(finalize(()=>this.historyBusy.set(false))).subscribe({next:v=>{this.versions.set(v.items);this.total.set(v.total);this.page.set(page);},error:()=>this.historyError.set('Historique indisponible. Veuillez réessayer.')});}
 protected load(){this.busy.set(true);this.http.get<{id:string|null;name:string}>('/api/v1/certificate-signatory').pipe(finalize(()=>this.busy.set(false))).subscribe({next:v=>{this.id.set(v.id);this.name=v.name;this.file=null;},error:()=>this.message.set('Chargement impossible.')});}
 protected pick(e:Event){this.file=(e.target as HTMLInputElement).files?.[0]||null;}
 protected save(){if(!this.file||this.busy())return;const data=new FormData();data.set('name',this.name);data.set('expectedId',this.id()||'');data.set('file',this.file);this.busy.set(true);this.auth.postWithCsrf<{id:string;name:string}>('/api/v1/certificate-signatory',data).pipe(finalize(()=>this.busy.set(false))).subscribe({next:v=>{this.id.set(v.id);this.name=v.name;this.file=null;this.message.set('Président et signature enregistrés. L’ancienne version est conservée dans l’historique.');this.loadHistory();},error:()=>this.message.set('Enregistrement refusé. Vérifiez le fichier ou actualisez si la configuration a changé.')});}
}
