import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { MediaAdminApi, MediaAssetView, MediaAssignmentView, TargetType } from './media.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

const TARGET_TYPES: readonly TargetType[] = ['PRODUCT', 'CATEGORY', 'BRAND'];
const VARIANT_NAMES = ['thumbnail', 'small', 'medium', 'large', 'original'] as const;

/**
 * One asset: its metadata, every generated variant preview, and every
 * place it's assigned — combining what the spec sketches as separate
 * "Media Details" and "Media Assignment" screens, since an operator manages
 * both about the exact same object in the same sitting, and a stand-alone
 * assignment screen would just be this page's bottom half with nothing above it.
 */
@Component({
  selector: 'app-media-details-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, FormsModule, DatePipe, LoadingIndicatorComponent],
  templateUrl: './media-details.page.html',
  styleUrl: './media-details.page.scss',
})
export class MediaDetailsPageComponent {

  private readonly api = inject(MediaAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id')!;

  protected readonly asset = signal<MediaAssetView | null>(null);
  protected readonly assignments = signal<readonly MediaAssignmentView[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly replacing = signal(false);

  protected readonly targetTypes = TARGET_TYPES;
  protected readonly variantNames = VARIANT_NAMES;

  protected altText = '';
  protected title = '';
  protected assignTargetType: TargetType = 'PRODUCT';
  protected assignTargetId = '';
  protected assignUsage = 'GALLERY';

  constructor() {
    void this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    const asset = await this.api.get(this.id);
    this.asset.set(asset);
    this.altText = asset.altText ?? '';
    this.title = asset.title ?? '';
    this.loading.set(false);
  }

  /** Assignments are only meaningfully groupable by one target at a time — this loads the gallery for whatever the operator is currently assigning to. */
  protected async loadAssignmentsFor(targetType: TargetType, targetId: string): Promise<void> {
    if (!targetId.trim()) return;
    this.assignments.set(await this.api.assignmentsFor(targetType, targetId.trim()));
  }

  protected async saveMetadata(): Promise<void> {
    this.saving.set(true);
    try {
      const updated = await this.api.updateMetadata(this.id, this.altText.trim() || null, this.title.trim() || null);
      this.asset.set(updated);
      this.notifications.success('Saved.');
    } finally {
      this.saving.set(false);
    }
  }

  protected async onReplaceSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;

    const confirmed = await this.confirmation.confirm({
      title: 'Replace this file?',
      message: 'Every existing variant is regenerated from the new file. Existing URLs keep working once regeneration finishes.',
      confirmLabel: 'Replace',
      tone: 'danger',
    });
    if (!confirmed) return;

    this.replacing.set(true);
    try {
      const updated = await this.api.replace(this.id, file);
      this.asset.set(updated);
      this.notifications.success('Replaced. Variants regenerate in the background.');
    } finally {
      this.replacing.set(false);
    }
  }

  protected async deleteAsset(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Delete this asset?',
      message: 'It disappears from every product, category and brand gallery immediately.',
      confirmLabel: 'Delete',
      tone: 'danger',
    });
    if (!confirmed) return;

    await this.api.delete(this.id);
    this.notifications.success('Deleted.');
    void this.router.navigate(['/media']);
  }

  protected async assign(): Promise<void> {
    if (!this.assignTargetId.trim()) return;
    await this.api.assign(this.id, this.assignTargetType, this.assignTargetId.trim(), { usage: this.assignUsage });
    this.notifications.success('Assigned.');
    await this.loadAssignmentsFor(this.assignTargetType, this.assignTargetId);
  }

  protected async unassign(assignment: MediaAssignmentView): Promise<void> {
    await this.api.unassign(assignment.assignmentId);
    await this.loadAssignmentsFor(assignment.targetType, assignment.targetId);
  }

  protected async setPrimary(assignment: MediaAssignmentView): Promise<void> {
    await this.api.setPrimary(assignment.assignmentId);
    await this.loadAssignmentsFor(assignment.targetType, assignment.targetId);
  }

  protected async move(assignment: MediaAssignmentView, direction: -1 | 1): Promise<void> {
    const current = this.assignments();
    const index = current.findIndex(a => a.assignmentId === assignment.assignmentId);
    const swapWith = index + direction;
    if (swapWith < 0 || swapWith >= current.length) return;

    const reordered = [...current];
    [reordered[index], reordered[swapWith]] = [reordered[swapWith], reordered[index]];
    await this.api.reorder(assignment.targetType, assignment.targetId, reordered.map(a => a.assignmentId));
    await this.loadAssignmentsFor(assignment.targetType, assignment.targetId);
  }

  protected downloadUrl(): string {
    return this.api.downloadUrl(this.id);
  }
}
