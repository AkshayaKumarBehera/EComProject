import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CmsAdminApi, CmsPageSummary } from './cms.api';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

@Component({selector:'app-cms-pages',changeDetection:ChangeDetectionStrategy.OnPush,imports:[RouterLink,DataGridComponent,LoadingIndicatorComponent],templateUrl:'./cms-pages.page.html',styleUrl:'./cms.page.scss'})
export class CmsPagesComponent {
  private readonly api=inject(CmsAdminApi); private readonly router=inject(Router);
  protected readonly pages=signal<readonly CmsPageSummary[]>([]); protected readonly loading=signal(true);
  protected readonly columns:readonly DataGridColumn<CmsPageSummary>[]=[
    {key:'code',label:'Page'}, {key:'title',label:'Title'}, {key:'storeCode',label:'Store'},
    {key:'source',label:'Source'}, {key:'status',label:'Status',cellClass:()=> 'pill'}];
  protected readonly rowKey=(p:CmsPageSummary)=>p.id;
  constructor(){void this.api.list().then(p=>this.pages.set(p)).finally(()=>this.loading.set(false));}
  protected open(p:CmsPageSummary){void this.router.navigate(['/cms/pages',p.code],{queryParams:{storeId:p.storeId,pageId:p.id}});}
}
