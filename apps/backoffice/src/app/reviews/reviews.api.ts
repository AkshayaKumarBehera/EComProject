import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface AdminReviewView {
  readonly id: string;
  readonly productCode: string;
  readonly rating: number;
  readonly title: string;
  readonly body: string;
  readonly authorName: string;
  readonly verifiedPurchase: boolean;
  readonly fitFeedback: string | null;
  readonly status: string;
  readonly helpfulCount: number;
  readonly createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class ReviewsAdminApi {

  private readonly http = inject(HttpClient);

  pending(): Promise<AdminReviewView[]> {
    return firstValueFrom(this.http.get<AdminReviewView[]>('/admin/v1/reviews/pending'));
  }

  approve(id: string): Promise<AdminReviewView> {
    return firstValueFrom(this.http.post<AdminReviewView>(`/admin/v1/reviews/${id}/approve`, {}));
  }

  reject(id: string, note: string): Promise<AdminReviewView> {
    return firstValueFrom(this.http.post<AdminReviewView>(`/admin/v1/reviews/${id}/reject`, { note }));
  }
}
