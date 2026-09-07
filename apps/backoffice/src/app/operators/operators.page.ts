import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StaffAuthApi } from '../auth/staff-auth.api';
import { StaffProfile, StaffRole } from '../auth/staff.models';

const ALL_ROLES: readonly StaffRole[] =
  ['ADMIN', 'MERCHANDISER', 'INVENTORY', 'CUSTOMER_SERVICE', 'MARKETING_MANAGER',
   'FINANCE_MANAGER', 'REPORT_VIEWER'];

@Component({
  selector: 'app-operators-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './operators.page.html',
  styleUrl: './operators.page.scss',
})
export class OperatorsAdminPageComponent {

  private readonly api = inject(StaffAuthApi);

  protected readonly allRoles = ALL_ROLES;
  protected readonly operators = signal<StaffProfile[] | null>(null);
  protected readonly busy = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  // Draft editable role sets, keyed by operator id, so a checkbox toggle
  // doesn't mutate the confirmed list until "Save roles" is pressed.
  protected drafts = new Map<string, Set<StaffRole>>();

  protected newEmail = '';
  protected newPassword = '';
  protected newFirstName = '';
  protected newLastName = '';
  protected newRoles = new Set<StaffRole>();

  constructor() {
    void this.load();
  }

  protected draftFor(operator: StaffProfile): Set<StaffRole> {
    let draft = this.drafts.get(operator.id);
    if (!draft) {
      draft = new Set(operator.roles);
      this.drafts.set(operator.id, draft);
    }
    return draft;
  }

  protected toggleDraftRole(operator: StaffProfile, role: StaffRole, checked: boolean): void {
    const draft = this.draftFor(operator);
    checked ? draft.add(role) : draft.delete(role);
  }

  protected toggleNewRole(role: StaffRole, checked: boolean): void {
    checked ? this.newRoles.add(role) : this.newRoles.delete(role);
  }

  protected async saveRoles(operator: StaffProfile): Promise<void> {
    const roles = [...this.draftFor(operator)];
    if (roles.length === 0 || this.busy()) return;
    this.busy.set(operator.id);
    this.error.set(null);
    try {
      await this.api.setRoles(operator.id, roles);
      await this.load();
    } catch {
      this.error.set('Could not save roles.');
    } finally {
      this.busy.set(null);
    }
  }

  protected async suspend(operator: StaffProfile): Promise<void> {
    if (this.busy()) return;
    this.busy.set(operator.id);
    this.error.set(null);
    try {
      await this.api.suspend(operator.id);
      await this.load();
    } catch {
      this.error.set('Could not suspend that operator.');
    } finally {
      this.busy.set(null);
    }
  }

  protected async createOperator(): Promise<void> {
    if (!this.newEmail.trim() || !this.newPassword || !this.newFirstName.trim()
        || this.newRoles.size === 0 || this.busy()) return;
    this.busy.set('new');
    this.error.set(null);
    try {
      await this.api.createOperator(this.newEmail.trim(), this.newPassword,
        this.newFirstName.trim(), this.newLastName.trim(), [...this.newRoles]);
      this.newEmail = ''; this.newPassword = ''; this.newFirstName = ''; this.newLastName = '';
      this.newRoles.clear();
      await this.load();
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'Could not create that operator.');
    } finally {
      this.busy.set(null);
    }
  }

  private async load(): Promise<void> {
    this.drafts.clear();
    this.operators.set(await this.api.operators());
  }
}
