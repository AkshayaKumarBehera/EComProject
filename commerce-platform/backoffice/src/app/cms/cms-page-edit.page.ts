import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CmsAdminApi, CmsComponent, CmsPageInput } from './cms.api';
import { StoresAdminApi, StoreView } from '../stores/stores.api';
import { NotificationService } from '../core/notification.service';

@Component({selector:'app-cms-page-edit',changeDetection:ChangeDetectionStrategy.OnPush,imports:[FormsModule,RouterLink],templateUrl:'./cms-page-edit.page.html',styleUrl:'./cms.page.scss'})
export class CmsPageEditComponent {
  private readonly api=inject(CmsAdminApi); private readonly storesApi=inject(StoresAdminApi); private readonly router=inject(Router); private readonly notices=inject(NotificationService); private readonly route=inject(ActivatedRoute);
  protected readonly code=this.route.snapshot.paramMap.get('code'); protected readonly isNew=this.code===null;
  protected readonly stores=signal<readonly StoreView[]>([]); protected readonly busy=signal(false); protected readonly status=signal('DRAFT'); protected readonly error=signal<string|null>(null);
  protected newCode=''; protected storeId=this.route.snapshot.queryParamMap.get('storeId')??''; protected pageId=this.route.snapshot.queryParamMap.get('pageId')??''; protected title=''; protected locale='en-IN'; protected pageType='CONTENT'; protected validFrom=''; protected validTo=''; protected components:{type:string;name:string;slot:string;position:number;fieldsText:string}[]=[];
  constructor(){void this.storesApi.list({size:100,sort:'name',direction:'asc'}).then(p=>{this.stores.set(p.data);if(this.isNew&&!this.storeId&&p.data.length)this.storeId=p.data[0].id;});if(this.code&&this.storeId)void this.load();}
  protected add(){this.components.push({type:'banner',name:'New component',slot:'main',position:this.components.length,fieldsText:'{\n  "headline": ""\n}'});}
  protected remove(i:number){this.components.splice(i,1);}
  protected async save(){if(this.busy())return;this.busy.set(true);this.error.set(null);try{const page=this.input();if(this.isNew){const p=await this.api.create(this.newCode,page);this.notices.success('Content page created.');void this.router.navigate(['/cms/pages',p.code],{queryParams:{storeId:this.storeId,pageId:p.id}});}else{await this.api.update(this.code!,this.pageId,page);this.status.set('DRAFT');this.notices.success('Content page saved as draft.');}}catch(e){this.fail(e);}finally{this.busy.set(false);}}
  protected async transition(action:'publish'|'unpublish'|'archive'){try{await this.api.transition(this.code!,this.pageId,this.storeId,action);this.status.set(action==='publish'?'PUBLISHED':action==='archive'?'ARCHIVED':'DRAFT');this.notices.success(`Page ${action}ed.`);}catch(e){this.fail(e);}}
  private input():CmsPageInput{return {storeId:this.storeId,title:this.title.trim(),locale:this.locale,pageType:this.pageType,validFrom:this.validFrom?new Date(this.validFrom).toISOString():null,validTo:this.validTo?new Date(this.validTo).toISOString():null,externalProvider:null,externalId:null,components:this.components.map((c,i):CmsComponent=>({type:c.type,name:c.name,slot:c.slot,position:i,fields:JSON.parse(c.fieldsText)}))};}
  private async load(){const p=await this.api.one(this.code!,this.storeId,this.pageId||undefined);this.pageId=p.id;this.title=p.title;this.locale=p.locale;this.pageType=p.pageType;this.validFrom=p.validFrom?.slice(0,16)??'';this.validTo=p.validTo?.slice(0,16)??'';this.status.set(p.status);this.components=p.components.map(c=>({type:c.type,name:c.name,slot:c.slot,position:c.position,fieldsText:JSON.stringify(c.fields,null,2)}));}
  private fail(e:unknown){const x=e as {error?:{detail?:string}};this.error.set(x.error?.detail??(e instanceof SyntaxError?'A component contains invalid JSON.':'That action failed.'));this.notices.error(this.error()!);}
}
