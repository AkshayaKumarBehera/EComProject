import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export type ChannelStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';

/** Mirrors `StoreChannelService.ChannelView` — a sales surface, distinct from a Website. */
export interface ChannelView {
  readonly id: string;
  readonly storeId: string;
  readonly code: string;
  readonly name: string;
  readonly channelType: string;
  readonly domain: string | null;
  readonly baseUrl: string | null;
  readonly locale: string | null;
  readonly currency: string | null;
  readonly status: ChannelStatus;
  readonly primary: boolean;
  readonly customerFacing: boolean;
}

export interface ChannelFields {
  readonly code: string;
  readonly name: string;
  readonly channelType: string;
  readonly domain: string | null;
  readonly baseUrl: string | null;
  readonly locale: string | null;
  readonly currency: string | null;
  readonly customerFacing: boolean;
}

@Injectable({ providedIn: 'root' })
export class StoreChannelsAdminApi {

  private readonly http = inject(HttpClient);

  list(storeId: string): Promise<readonly ChannelView[]> {
    return firstValueFrom(this.http.get<readonly ChannelView[]>(`/admin/v1/stores/${storeId}/channels`));
  }

  create(storeId: string, fields: ChannelFields): Promise<ChannelView> {
    return firstValueFrom(this.http.post<ChannelView>(`/admin/v1/stores/${storeId}/channels`, fields));
  }

  changeStatus(storeId: string, channelId: string, status: ChannelStatus): Promise<ChannelView> {
    return firstValueFrom(this.http.patch<ChannelView>(
      `/admin/v1/stores/${storeId}/channels/${channelId}/status`, { status }));
  }

  setPrimary(storeId: string, channelId: string): Promise<ChannelView> {
    return firstValueFrom(this.http.patch<ChannelView>(
      `/admin/v1/stores/${storeId}/channels/${channelId}/primary`, {}));
  }

  delete(storeId: string, channelId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/admin/v1/stores/${storeId}/channels/${channelId}`));
  }
}
