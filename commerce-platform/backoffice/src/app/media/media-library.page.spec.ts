import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideRouter } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { MediaLibraryPageComponent } from './media-library.page';
import { MediaAdminApi, MediaAssetView } from './media.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';

/** The Media Library, through the DOM — search, upload, and the grid it renders into. */
describe('media library page', () => {

  const asset = (overrides: Partial<MediaAssetView> = {}): MediaAssetView => ({
    id: 'm1', fileName: 'shirt.jpg', mimeType: 'image/jpeg', mediaType: 'PRODUCT_IMAGE',
    status: 'READY', width: 800, height: 1200, sizeBytes: 204800, altText: null, title: null,
    uploadedBy: null, createdAt: '2026-09-01T10:00:00Z', storageProvider: 'local',
    variantUrls: { original: 'https://cdn.example.com/media/original/shirt.jpg' },
    variantDimensions: {}, ...overrides,
  });

  let api: { search: ReturnType<typeof vi.fn>; upload: ReturnType<typeof vi.fn>; delete: ReturnType<typeof vi.fn> };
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
    const fixture = TestBed.createComponent(MediaLibraryPageComponent);
    await fixture.whenStable();
    return fixture;
  };

  const el = (fixture: { nativeElement: HTMLElement }) => fixture.nativeElement;

  beforeEach(() => {
    api = {
      search: vi.fn(async () => ({ items: [asset()], totalCount: 1, page: 0, size: 24 })),
      upload: vi.fn(async () => asset()),
      delete: vi.fn(async () => undefined),
    };
    notifications = { success: vi.fn(), error: vi.fn() };
  });

  it('lists whatever the library search returns', async () => {
    const fixture = await build();

    expect(el(fixture).textContent).toContain('shirt.jpg');
    expect(api.search).toHaveBeenCalledWith(
      { query: undefined, mediaType: undefined, status: undefined }, 0, 24);
  });

  it('shows an empty state rather than a blank grid when nothing matches', async () => {
    api.search.mockResolvedValue({ items: [], totalCount: 0, page: 0, size: 24 });
    const fixture = await build();

    expect(el(fixture).textContent).toContain('No media yet');
  });

  it('resets to the first page when a new search is submitted', async () => {
    const fixture = await build();
    const component = fixture.componentInstance as unknown as { query: string };
    component.query = 'blue kurta';

    el(fixture).querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(api.search).toHaveBeenLastCalledWith(
      { query: 'blue kurta', mediaType: undefined, status: undefined }, 0, 24);
  });

  it('reports a failed upload without ever calling it a success', async () => {
    api.upload.mockRejectedValue({ error: { detail: "'application/x-msdownload' is not an allowed media type" } });
    const fixture = await build();

    const input = el(fixture).querySelector<HTMLInputElement>('input[type="file"]')!;
    const file = new File(['x'], 'virus.exe', { type: 'application/x-msdownload' });
    Object.defineProperty(input, 'files', { value: [file] });
    input.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(notifications.error).toHaveBeenCalledWith(
      "'application/x-msdownload' is not an allowed media type");
    expect(notifications.success).not.toHaveBeenCalled();
  });

  it('confirms before deleting a selected asset', async () => {
    const confirm = vi.fn(async () => false);
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        { provide: MediaAdminApi, useValue: api },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmationService, useValue: { confirm } },
      ],
    });
    const fixture = TestBed.createComponent(MediaLibraryPageComponent);
    await fixture.whenStable();
    const component = fixture.componentInstance as unknown as { deleteSelected: (rows: MediaAssetView[]) => Promise<void> };

    await component.deleteSelected([asset()]);

    expect(confirm).toHaveBeenCalled();
    expect(api.delete).not.toHaveBeenCalled(); // declined
  });
});
