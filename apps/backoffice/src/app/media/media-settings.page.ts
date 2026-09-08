import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import {
  MediaAdminApi, MediaConfigurationView, MediaConfigurationUpdate,
  ValidationResult, ConnectivityResult,
} from './media.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

const VARIANTS = ['thumbnail', 'small', 'medium', 'large'] as const;

interface VariantForm { width: number; height: number; }

/**
 * Administrator-configurable media storage/URL settings. Every field this
 * screen edits is either a URL, a path segment, a size limit or a MIME
 * allowlist — never a credential or a filesystem path, since the backend
 * itself never returns one (see MediaConfigurationView's own javadoc), so
 * there is nothing here that needs masking.
 */
@Component({
  selector: 'app-media-settings-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, FormsModule, DatePipe, LoadingIndicatorComponent],
  templateUrl: './media-settings.page.html',
  styleUrl: './media-settings.page.scss',
})
export class MediaSettingsPageComponent {

  private readonly api = inject(MediaAdminApi);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly variants = VARIANTS;
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly testing = signal(false);
  protected readonly conflict = signal(false);
  protected readonly validation = signal<ValidationResult | null>(null);
  protected readonly connectivity = signal<ConnectivityResult | null>(null);
  protected readonly effective = signal<MediaConfigurationView | null>(null);

  protected readonly clearedFields = new Set<string>();

  protected storageProvider = '';
  protected baseUrl = '';
  protected cdnUrl = '';
  protected publicBaseUrl = '';
  protected originalPath = '';
  protected thumbnailPath = '';
  protected smallPath = '';
  protected mediumPath = '';
  protected largePath = '';
  protected maxFileSizeMb = 0;
  protected allowedMimeTypesText = '';
  protected variantForms: Record<string, VariantForm> = {};
  protected reason = '';

  constructor() {
    void this.load();
  }

  protected isOverridden(field: string): boolean {
    return this.effective()?.overriddenFields.includes(field) ?? false;
  }

  protected isCleared(field: string): boolean {
    return this.clearedFields.has(field);
  }

  protected toggleReset(field: string): void {
    if (this.clearedFields.has(field)) this.clearedFields.delete(field);
    else this.clearedFields.add(field);
  }

  protected async validate(): Promise<void> {
    this.validation.set(await this.api.validateConfiguration(this.buildUpdate()));
  }

  protected async testConnection(): Promise<void> {
    this.testing.set(true);
    try {
      this.connectivity.set(await this.api.testConnection());
    } finally {
      this.testing.set(false);
    }
  }

  protected async save(): Promise<void> {
    if (!this.reason.trim()) {
      this.notifications.error('A reason is required.');
      return;
    }
    const confirmed = await this.confirmation.confirm({
      title: 'Save media configuration?',
      message: 'This changes where every future upload is stored and how every media URL is built, platform-wide.',
      confirmLabel: 'Save',
      tone: 'danger',
    });
    if (!confirmed) return;

    this.saving.set(true);
    this.conflict.set(false);
    try {
      const updated = await this.api.updateConfiguration(this.buildUpdate());
      this.applyEffective(updated);
      this.clearedFields.clear();
      this.reason = '';
      this.validation.set(null);
      this.notifications.success('Saved. New uploads use this configuration immediately.');
    } catch (failure: unknown) {
      const problem = failure as { status?: number; error?: { detail?: string } };
      if (problem?.status === 409) {
        this.conflict.set(true);
        this.notifications.error('Someone else changed this since you loaded it — reload and reapply your changes.');
      } else {
        this.notifications.error(problem?.error?.detail ?? 'Save failed');
      }
    } finally {
      this.saving.set(false);
    }
  }

  protected async reload(): Promise<void> {
    await this.load();
    this.conflict.set(false);
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.applyEffective(await this.api.effectiveConfiguration());
    this.loading.set(false);
  }

  private applyEffective(view: MediaConfigurationView): void {
    this.effective.set(view);
    this.storageProvider = view.storageProvider;
    this.baseUrl = view.baseUrl;
    this.cdnUrl = view.cdnUrl;
    this.publicBaseUrl = view.publicBaseUrl;
    this.originalPath = view.originalPath;
    this.thumbnailPath = view.thumbnailPath;
    this.smallPath = view.smallPath;
    this.mediumPath = view.mediumPath;
    this.largePath = view.largePath;
    this.maxFileSizeMb = Math.round(view.maxFileSizeBytes / (1024 * 1024));
    this.allowedMimeTypesText = view.allowedMimeTypes.join(', ');
    this.variantForms = {};
    for (const name of VARIANTS) {
      const dims = view.variantSettings[name];
      this.variantForms[name] = dims ? { ...dims } : { width: 0, height: 0 };
    }
  }

  private buildUpdate(): MediaConfigurationUpdate {
    const cleared = [...this.clearedFields];
    const variantSettings: Record<string, VariantForm> = {};
    for (const name of VARIANTS) {
      if (!this.clearedFields.has('variantSettings')) variantSettings[name] = this.variantForms[name];
    }
    return {
      expectedVersion: this.effective()?.version ?? 0,
      storageProvider: this.clearedFields.has('storageProvider') ? null : this.storageProvider,
      baseUrl: this.clearedFields.has('baseUrl') ? null : this.baseUrl,
      cdnUrl: this.clearedFields.has('cdnUrl') ? null : this.cdnUrl,
      publicBaseUrl: this.clearedFields.has('publicBaseUrl') ? null : this.publicBaseUrl,
      originalPath: this.clearedFields.has('originalPath') ? null : this.originalPath,
      thumbnailPath: this.clearedFields.has('thumbnailPath') ? null : this.thumbnailPath,
      smallPath: this.clearedFields.has('smallPath') ? null : this.smallPath,
      mediumPath: this.clearedFields.has('mediumPath') ? null : this.mediumPath,
      largePath: this.clearedFields.has('largePath') ? null : this.largePath,
      maxFileSizeBytes: this.clearedFields.has('maxFileSizeBytes') ? null : this.maxFileSizeMb * 1024 * 1024,
      allowedMimeTypes: this.clearedFields.has('allowedMimeTypes') ? null
        : this.allowedMimeTypesText.split(',').map(s => s.trim()).filter(Boolean),
      variantSettings: this.clearedFields.has('variantSettings') ? null : variantSettings,
      clearedFields: cleared,
      reason: this.reason.trim(),
    };
  }
}
