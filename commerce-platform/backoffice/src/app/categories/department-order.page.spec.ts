import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideRouter } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { DepartmentOrderPageComponent } from './department-order.page';
import { CatalogAdminApi, AdminCategoryView } from '../catalog/catalog.api';
import { NotificationService } from '../core/notification.service';

/**
 * Reordering the storefront's main menu.
 *
 * <p>The API takes a whole ordering and rejects anything that is not a
 * permutation of the active departments, so what matters here is that the screen
 * offers exactly that set — in the server's own order — and sends all of it.
 * Sending a subset would be rejected; showing the wrong set would make the first
 * save fail with nothing the merchandiser could do about it.
 */
describe('department order page', () => {

  const category = (code: string, position: number,
                    over: Partial<AdminCategoryView> = {}): AdminCategoryView => ({
    id: code, code, name: over.name ?? code, description: null,
    status: over.status ?? 'ACTIVE', position,
    parentCodes: over.parentCodes ?? [],
  });

  let api: { listCategories: ReturnType<typeof vi.fn>; orderDepartments: ReturnType<typeof vi.fn> };
  let notifications: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

  const render = async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        { provide: CatalogAdminApi, useValue: api },
        { provide: NotificationService, useValue: notifications },
      ],
    });
    const fixture = TestBed.createComponent(DepartmentOrderPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };

  const rows = (fixture: Awaited<ReturnType<typeof render>>): string[] =>
    [...(fixture.nativeElement as HTMLElement).querySelectorAll('.order-list .name')]
      .map(el => el.textContent!.trim().split(/\s+/)[0]);

  beforeEach(() => {
    api = {
      listCategories: vi.fn().mockResolvedValue([
        category('sale', 30, { name: 'Sale' }),
        category('women', 10, { name: 'Women' }),
        category('men', 20, { name: 'Men' }),
      ]),
      orderDepartments: vi.fn().mockResolvedValue(undefined),
    };
    notifications = { success: vi.fn(), error: vi.fn() };
  });

  it('lists departments in the order the storefront renders them', async () => {
    // By position, not by the order the list endpoint happened to return — which
    // is alphabetical by code.
    expect(rows(await render())).toEqual(['Women', 'Men', 'Sale']);
  });

  it('leaves out archived categories and anything with a parent', async () => {
    api.listCategories.mockResolvedValue([
      category('women', 10, { name: 'Women' }),
      category('retired', 20, { name: 'Retired', status: 'ARCHIVED' }),
      category('kurtas', 30, { name: 'Kurtas', parentCodes: ['women'] }),
    ]);

    // The server orders active roots and rejects any other set, so offering one
    // here would make the first save fail with nothing the user could do.
    expect(rows(await render())).toEqual(['Women']);
  });

  it('sends the whole ordering, not the row that moved', async () => {
    const fixture = await render();
    const down = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('[aria-label="Move Women down"]')!;

    down.click();
    fixture.detectChanges();
    expect(rows(fixture)).toEqual(['Men', 'Women', 'Sale']);

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.actions .btn')!.click();
    await fixture.whenStable();

    expect(api.orderDepartments).toHaveBeenCalledWith(['men', 'women', 'sale']);
  });

  it('saves nothing until asked', async () => {
    const fixture = await render();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('[aria-label="Move Sale up"]')!.click();
    fixture.detectChanges();

    // Reordering is a sequence of small moves; saving each would write
    // half-finished orderings to a menu customers are looking at.
    expect(api.orderDepartments).not.toHaveBeenCalled();
  });

  it('cannot move the first row up or the last row down', async () => {
    const fixture = await render();
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector<HTMLButtonElement>('[aria-label="Move Women up"]')!.disabled).toBe(true);
    expect(el.querySelector<HTMLButtonElement>('[aria-label="Move Sale down"]')!.disabled).toBe(true);
    expect(el.querySelector<HTMLButtonElement>('[aria-label="Move Men up"]')!.disabled).toBe(false);
  });

  it('offers nothing to save until something moves', async () => {
    const fixture = await render();
    const save = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.actions .btn')!;
    expect(save.disabled).toBe(true);

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('[aria-label="Move Sale up"]')!.click();
    fixture.detectChanges();

    expect(save.disabled).toBe(false);
  });

  it('puts the rows back when changes are discarded', async () => {
    const fixture = await render();
    const el = fixture.nativeElement as HTMLElement;
    el.querySelector<HTMLButtonElement>('[aria-label="Move Sale up"]')!.click();
    fixture.detectChanges();
    expect(rows(fixture)).toEqual(['Women', 'Sale', 'Men']);

    el.querySelector<HTMLButtonElement>('.actions .btn.ghost')!.click();
    fixture.detectChanges();

    expect(rows(fixture)).toEqual(['Women', 'Men', 'Sale']);
  });

  it('shows what the server said when it refuses the ordering', async () => {
    api.orderDepartments.mockRejectedValue(
      { error: { detail: 'The ordering leaves out sale' } });
    const fixture = await render();
    const el = fixture.nativeElement as HTMLElement;
    el.querySelector<HTMLButtonElement>('[aria-label="Move Women down"]')!.click();
    fixture.detectChanges();

    el.querySelector<HTMLButtonElement>('.actions .btn')!.click();
    await fixture.whenStable();
    fixture.detectChanges();

    // "You left out sale" is something the merchandiser can act on; a generic
    // failure is not.
    expect(el.querySelector('.error')!.textContent).toContain('leaves out sale');
    expect(notifications.error).toHaveBeenCalled();
  });

  it('keeps the moved order after a save so a second move builds on it', async () => {
    const fixture = await render();
    const el = fixture.nativeElement as HTMLElement;
    el.querySelector<HTMLButtonElement>('[aria-label="Move Women down"]')!.click();
    fixture.detectChanges();
    el.querySelector<HTMLButtonElement>('.actions .btn')!.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rows(fixture)).toEqual(['Men', 'Women', 'Sale']);
    // Saved, so there is nothing left to save.
    expect(el.querySelector<HTMLButtonElement>('.actions .btn')!.disabled).toBe(true);
    expect(notifications.success).toHaveBeenCalled();
  });
});
