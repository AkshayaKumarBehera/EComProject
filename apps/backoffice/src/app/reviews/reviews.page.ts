import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReviewsAdminApi, AdminReviewView } from './reviews.api';

@Component({
  selector: 'app-reviews-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './reviews.page.html',
  styleUrl: './reviews.page.scss',
})
export class ReviewsAdminPageComponent {

  private readonly api = inject(ReviewsAdminApi);

  protected readonly reviews = signal<AdminReviewView[] | null>(null);
  protected readonly busy = signal<string | null>(null);
  protected rejectNotes = new Map<string, string>();

  constructor() {
    void this.load();
  }

  protected noteFor(id: string): string {
    return this.rejectNotes.get(id) ?? '';
  }

  protected setNote(id: string, value: string): void {
    this.rejectNotes.set(id, value);
  }

  protected async approve(id: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(id);
    await this.api.approve(id);
    await this.load();
    this.busy.set(null);
  }

  protected async reject(id: string): Promise<void> {
    const note = this.noteFor(id).trim();
    if (!note || this.busy()) return;
    this.busy.set(id);
    await this.api.reject(id, note);
    await this.load();
    this.busy.set(null);
  }

  private async load(): Promise<void> {
    this.reviews.set(await this.api.pending());
  }
}
