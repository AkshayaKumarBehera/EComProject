import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideRouter } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { MediaSettingsPageComponent } from './media-settings.page';
import { MediaAdminApi, MediaConfigurationView } from './media.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';

/** The Media Settings screen — effective-vs-override display, required reason, and optimistic-lock conflicts. */
describe('media settings page', () => {

  const config = (overrides: Partial<MediaConfigurationView> = {}): MediaConfigurationView => ({
    version: 3, storageProvider: 'local', baseUrl: 'http://localhost:8080/media', cdnUrl: '',
    publicBaseUrl: 'http://localhost:8080/media', originalPath: 'original', thumbnailPath: 'thumbnail',
    smallPath: 'small', mediumPath: 'medium', largePath: 'large', maxFileSizeBytes: 52428800,
    allowedMimeTypes: ['image/jpeg', 'image/png'], variantSettings: {
      thumbnail: { width: 150, height: 150 }, small: { width: 320, height: 320 },
      medium: { width: 768, height: 768 }, large: { width: 1440, height: 1440 },
    },
    localRootDirectory: './media-storage', s3Bucket: '', s3Region: '', s3EndpointOverride: '',
    overriddenFields: [], lastUpdatedBy: null, lastUpdatedAt: null, ...overrides,
  });

  let api: { effectiveConfiguration: ReturnType<typeof vi.fn>; updateConfiguration: ReturnType<typeof vi.fn>;
             validateConfiguration: ReturnType<typeof vi.fn>; testConnection: ReturnType<typeof vi.fn> };
  let notifications: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

  const build = async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        { provide: MediaAdminApi, useValue: api },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmationService, useValue: { confirm: vi.fn(async () => true) } },
      ],
    });
    const fixture = TestBed.createComponent(MediaSettingsPageComponent);
    await fixture.whenStable();
    return fixture;
  };

  const el = (fixture: { nativeElement: HTMLElement }) => fixture.nativeElement;

  beforeEach(() => {
    api = {
      effectiveConfiguration: vi.fn(async () => config()),
      updateConfiguration: vi.fn(async () => config({ version: 4, baseUrl: 'https://cdn.example.com/media' })),
      validateConfiguration: vi.fn(async () => ({ valid: true, errors: [], warnings: [] })),
      testConnection: vi.fn(async () => ({ healthy: true, message: 'ok' })),
    };
    notifications = { success: vi.fn(), error: vi.fn() };
  });

  it('marks an untouched field as a platform default', async () => {
    const fixture = await build();

    const badges = [...el(fixture).querySelectorAll('.badge')].map(b => b.textContent?.trim());
    expect(badges).toContain('Default');
    expect(badges).not.toContain('Override');
  });

  it('marks an administrator-set field as an override', async () => {
    api.effectiveConfiguration.mockResolvedValue(config({ overriddenFields: ['baseUrl'] }));
    const fixture = await build();

    const badges = [...el(fixture).querySelectorAll('.badge')].map(b => b.textContent?.trim());
    expect(badges).toContain('Override');
  });

  it('never renders a credential — S3 auth always comes from the environment, not this screen', async () => {
    const fixture = await build();

    const text = el(fixture).textContent ?? '';
    expect(text.toLowerCase()).not.toContain('secret key');
    expect(text.toLowerCase()).not.toContain('access key');
    expect(el(fixture).querySelector('input[type="password"]')).toBeNull();
  });

  it('shows the local storage directory field for the local provider, hidden for s3', async () => {
    const fixture = await build();

    expect(el(fixture).textContent).toContain('Local storage directory');
    expect(el(fixture).textContent).not.toContain('S3 bucket');
  });

  it('switching the provider to s3 reveals the bucket/region fields instead', async () => {
    const fixture = await build();
    const select = el(fixture).querySelector<HTMLSelectElement>('select')!;

    select.value = 's3';
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(el(fixture).textContent).toContain('S3 bucket');
    expect(el(fixture).textContent).toContain('S3 region');
    expect(el(fixture).textContent).not.toContain('Local storage directory');
  });

  it('saves the s3 bucket and region an administrator enters', async () => {
    const fixture = await build();
    const component = fixture.componentInstance as unknown as {
      storageProvider: string; s3Bucket: string; s3Region: string; reason: string;
    };
    component.storageProvider = 's3';
    component.s3Bucket = 'kala-product-media';
    component.s3Region = 'ap-south-1';
    component.reason = 'Moving to S3';

    el(fixture).querySelector<HTMLButtonElement>('.save-bar .btn')!.click();
    await fixture.whenStable();

    expect(api.updateConfiguration).toHaveBeenCalledWith(expect.objectContaining({
      storageProvider: 's3', s3Bucket: 'kala-product-media', s3Region: 'ap-south-1',
    }));
  });

  it('refuses to save without a reason', async () => {
    const fixture = await build();

    el(fixture).querySelector<HTMLButtonElement>('.save-bar .btn')!.click();
    await fixture.whenStable();

    expect(api.updateConfiguration).not.toHaveBeenCalled();
    expect(notifications.error).toHaveBeenCalledWith('A reason is required.');
  });

  it('saves once a reason is given and confirmed', async () => {
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { reason: string };
    component.reason = 'Switching to a CDN';

    el(fixture).querySelector<HTMLButtonElement>('.save-bar .btn')!.click();
    await fixture.whenStable();

    expect(api.updateConfiguration).toHaveBeenCalledWith(
      expect.objectContaining({ expectedVersion: 3, reason: 'Switching to a CDN' }));
    expect(notifications.success).toHaveBeenCalled();
  });

  it('shows a reload prompt on an optimistic-lock conflict instead of a generic error', async () => {
    api.updateConfiguration.mockRejectedValue({ status: 409, error: { detail: 'conflict' } });
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { reason: string };
    component.reason = 'Trying to save';

    el(fixture).querySelector<HTMLButtonElement>('.save-bar .btn')!.click();
    await fixture.whenStable();

    expect(el(fixture).querySelector('.banner.danger')?.textContent).toContain('Someone else');
  });
});
