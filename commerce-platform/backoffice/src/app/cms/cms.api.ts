import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface CmsPageSummary { id:string; code:string; title:string; status:string; pageType:string; source:string; storeId:string; storeCode:string; updatedAt:string; }
export interface CmsComponent { id?:string; type:string; name:string; slot:string; position:number; fields:Record<string,unknown>; }
export interface CmsPageDetail extends CmsPageSummary { locale:string; storeId:string; validFrom:string|null; validTo:string|null; externalProvider:string|null; externalId:string|null; components:readonly CmsComponent[]; }
export interface CmsPageInput { storeId:string; title:string; locale:string; pageType:string; validFrom:string|null; validTo:string|null; components:readonly CmsComponent[]; externalProvider:string|null; externalId:string|null; }

@Injectable({providedIn:'root'})
export class CmsAdminApi {
  private readonly http=inject(HttpClient); private readonly base='/admin/v1/cms/pages';
  list(){return firstValueFrom(this.http.get<readonly CmsPageSummary[]>(this.base));}
  one(code:string,storeId:string,pageId?:string){return firstValueFrom(this.http.get<CmsPageDetail>(`${this.base}/${code}`,{params:pageId?{storeId,pageId}:{storeId}}));}
  create(code:string,page:CmsPageInput){return firstValueFrom(this.http.post<CmsPageSummary>(this.base,{code,page}));}
  update(code:string,pageId:string,page:CmsPageInput){return firstValueFrom(this.http.put<void>(`${this.base}/${code}`,page,{params:pageId?{pageId}:{}}));}
  transition(code:string,pageId:string,storeId:string,action:'publish'|'unpublish'|'archive'){return firstValueFrom(this.http.post<void>(`${this.base}/${code}/${action}`,pageId?{pageId,storeId}:{storeId}));}
}
