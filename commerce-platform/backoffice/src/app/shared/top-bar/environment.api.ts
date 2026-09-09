import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `EnvironmentAdminController.EnvironmentInfo` — read via DynamicConfigService server-side. */
export interface EnvironmentInfo {
  readonly name: string;
}

@Injectable({ providedIn: 'root' })
export class EnvironmentApi {

  private readonly http = inject(HttpClient);

  current(): Promise<EnvironmentInfo> {
    return firstValueFrom(this.http.get<EnvironmentInfo>('/admin/v1/environment'));
  }
}
