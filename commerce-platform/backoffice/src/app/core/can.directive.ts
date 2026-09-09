import { Directive, Input, TemplateRef, ViewContainerRef, inject } from '@angular/core';
import { PermissionService } from './permission.service';
import { StaffRole } from '../auth/staff.models';

/**
 * Hides an element an operator's role does not cover — a button, a nav
 * entry, a whole panel — without the template ever naming a role directly.
 *
 * <p>`*appCan="'PRODUCT_PUBLISH'"` reads like a permission check, which is
 * the point: the day the backend's real permission model replaces role
 * membership as the source of truth, only `PermissionService.canAccess`
 * changes — every one of these template usages stays exactly as written.
 *
 * <p>This is UX only. The route guard is the real gate for a whole page, and
 * the backend's own `SecurityConfig` is the one that actually matters — see
 * the "never trust frontend authorization" principle in the RBAC brief.
 */
@Directive({ selector: '[appCan]' })
export class CanDirective {
  private readonly permissions = inject(PermissionService);
  private readonly templateRef = inject(TemplateRef<unknown>);
  private readonly viewContainer = inject(ViewContainerRef);
  private inserted = false;

  @Input() set appCan(roles: StaffRole | readonly StaffRole[] | undefined) {
    const list = roles == null ? undefined : Array.isArray(roles) ? roles : [roles];
    const allowed = this.permissions.canAccess(list);

    if (allowed && !this.inserted) {
      this.viewContainer.createEmbeddedView(this.templateRef);
      this.inserted = true;
    } else if (!allowed && this.inserted) {
      this.viewContainer.clear();
      this.inserted = false;
    }
  }
}
