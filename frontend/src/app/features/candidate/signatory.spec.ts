import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Signatory } from './signatory';

describe('Signatory history',()=>{
 it('shows archived names and loads the signature only when requested, with pagination',()=>{
  TestBed.configureTestingModule({imports:[Signatory],providers:[provideHttpClient(),provideHttpClientTesting()]});
  const f=TestBed.createComponent(Signatory),h=TestBed.inject(HttpTestingController),el=f.nativeElement as HTMLElement;
  h.expectOne('/api/v1/certificate-signatory').flush({id:'new',name:'PRÉSIDENT FICTIF'});
  h.expectOne('/api/v1/certificate-signatory/history?page=0&size=10').flush({items:[{id:'old',name:'ANCIEN PRÉSIDENT FICTIF',createdAt:'2026-11-01T12:00:00Z',current:false}],total:11});
  f.detectChanges();
  expect(el.textContent).toContain('ANCIEN PRÉSIDENT FICTIF');expect(el.textContent).toContain('Archivé');
  expect(el.querySelector('.history-preview')).toBeNull();
  el.querySelector<HTMLButtonElement>('tbody button')!.click();f.detectChanges();
  expect(el.querySelector('.history-preview img')!.getAttribute('src')).toBe('/api/v1/certificate-signatory/history/old/signature');
  Array.from(el.querySelectorAll<HTMLButtonElement>('nav button')).find(b=>b.textContent==='Suivant')!.click();
  h.expectOne('/api/v1/certificate-signatory/history?page=1&size=10').flush({items:[],total:11});f.detectChanges();
  expect(el.textContent).toContain('Page 2');expect(el.querySelector('.history-preview')).toBeNull();
  h.verify();f.destroy();
 });
});
