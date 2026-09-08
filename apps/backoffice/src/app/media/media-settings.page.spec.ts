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

  it('never renders a credential or a filesystem path — there is nothing here to mask', async () => {
    const fixture = await build();

    const text = el(fixture).textContent ?? '';
    expect(text.toLowerCase()).not.toContain('secret');
    expect(text.toLowerCase()).not.toContain('access key');
    expect(text).not.toMatch(/\/Users\/|C:\\/);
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
