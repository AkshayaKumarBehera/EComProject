import { Component, ChangeDetectionStrategy, inject, signal, viewChild, afterNextRender } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { UserStore } from './user.store';
import { AddressBookComponent } from './address-book';
import { OrderHistoryComponent } from '../orders/order-history';
import * as i0 from "@angular/core";
import * as i1 from "@angular/forms";
const _forTrack0 = ($index, $item) => $item.label;
function AccountPageComponent_Conditional_41_Conditional_0_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 20);
    i0.ɵɵtext(1, "Verified");
    i0.ɵɵelementEnd();
} }
function AccountPageComponent_Conditional_41_Conditional_0_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 21);
    i0.ɵɵtext(1, "Not verified");
    i0.ɵɵelementEnd();
} }
function AccountPageComponent_Conditional_41_Conditional_0_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 22);
    i0.ɵɵtext(1, "Check your email for a reset link.");
    i0.ɵɵelementEnd();
} }
function AccountPageComponent_Conditional_41_Conditional_0_Conditional_11_Template(rf, ctx) { if (rf & 1) {
    const _r2 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 25);
    i0.ɵɵlistener("click", function AccountPageComponent_Conditional_41_Conditional_0_Conditional_11_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r2); const ctx_r2 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r2.changePassword()); });
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵproperty("disabled", ctx_r2.resettingPassword());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r2.resettingPassword() ? "Sending\u2026" : "Change Password", " ");
} }
function AccountPageComponent_Conditional_41_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 16)(1, "div", 18)(2, "strong", 19);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "p");
    i0.ɵɵtext(5);
    i0.ɵɵconditionalCreate(6, AccountPageComponent_Conditional_41_Conditional_0_Conditional_6_Template, 2, 0, "span", 20);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "p");
    i0.ɵɵtext(8);
    i0.ɵɵconditionalCreate(9, AccountPageComponent_Conditional_41_Conditional_0_Conditional_9_Template, 2, 0, "span", 21);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(10, AccountPageComponent_Conditional_41_Conditional_0_Conditional_10_Template, 2, 0, "p", 22)(11, AccountPageComponent_Conditional_41_Conditional_0_Conditional_11_Template, 2, 2, "button", 23);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(12, "button", 24);
    i0.ɵɵlistener("click", function AccountPageComponent_Conditional_41_Conditional_0_Template_button_click_12_listener() { i0.ɵɵrestoreView(_r1); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.startEdit()); });
    i0.ɵɵtext(13, "\u270E");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const profile_r4 = i0.ɵɵnextContext();
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate2("", profile_r4.firstName, " ", profile_r4.lastName);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", profile_r4.phone ?? "No phone on file", " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(profile_r4.phone && profile_r4.phoneVerified ? 6 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", profile_r4.email, " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(!profile_r4.emailVerified ? 9 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r2.resetSent() ? 10 : 11);
} }
function AccountPageComponent_Conditional_41_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "form", 26);
    i0.ɵɵlistener("ngSubmit", function AccountPageComponent_Conditional_41_Conditional_1_Template_form_ngSubmit_0_listener() { i0.ɵɵrestoreView(_r5); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.saveProfile()); });
    i0.ɵɵelementStart(1, "label");
    i0.ɵɵtext(2, "First name ");
    i0.ɵɵelementStart(3, "input", 27);
    i0.ɵɵtwoWayListener("ngModelChange", function AccountPageComponent_Conditional_41_Conditional_1_Template_input_ngModelChange_3_listener($event) { i0.ɵɵrestoreView(_r5); const ctx_r2 = i0.ɵɵnextContext(2); i0.ɵɵtwoWayBindingSet(ctx_r2.editFirstName, $event) || (ctx_r2.editFirstName = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "label");
    i0.ɵɵtext(5, "Last name ");
    i0.ɵɵelementStart(6, "input", 28);
    i0.ɵɵtwoWayListener("ngModelChange", function AccountPageComponent_Conditional_41_Conditional_1_Template_input_ngModelChange_6_listener($event) { i0.ɵɵrestoreView(_r5); const ctx_r2 = i0.ɵɵnextContext(2); i0.ɵɵtwoWayBindingSet(ctx_r2.editLastName, $event) || (ctx_r2.editLastName = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "label");
    i0.ɵɵtext(8, "Email ");
    i0.ɵɵelementStart(9, "input", 29);
    i0.ɵɵtwoWayListener("ngModelChange", function AccountPageComponent_Conditional_41_Conditional_1_Template_input_ngModelChange_9_listener($event) { i0.ɵɵrestoreView(_r5); const ctx_r2 = i0.ɵɵnextContext(2); i0.ɵɵtwoWayBindingSet(ctx_r2.editEmail, $event) || (ctx_r2.editEmail = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(10, "div", 30)(11, "button", 31);
    i0.ɵɵtext(12);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(13, "button", 32);
    i0.ɵɵlistener("click", function AccountPageComponent_Conditional_41_Conditional_1_Template_button_click_13_listener() { i0.ɵɵrestoreView(_r5); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.cancelEdit()); });
    i0.ɵɵtext(14, "Cancel");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(3);
    i0.ɵɵtwoWayProperty("ngModel", ctx_r2.editFirstName);
    i0.ɵɵcontrol();
    i0.ɵɵadvance(3);
    i0.ɵɵtwoWayProperty("ngModel", ctx_r2.editLastName);
    i0.ɵɵcontrol();
    i0.ɵɵadvance(3);
    i0.ɵɵtwoWayProperty("ngModel", ctx_r2.editEmail);
    i0.ɵɵcontrol();
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("disabled", ctx_r2.savingProfile());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r2.savingProfile() ? "Saving\u2026" : "Save", " ");
} }
function AccountPageComponent_Conditional_41_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, AccountPageComponent_Conditional_41_Conditional_0_Template, 14, 7, "div", 16)(1, AccountPageComponent_Conditional_41_Conditional_1_Template, 15, 5, "form", 17);
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵconditional(!ctx_r2.editing() ? 0 : 1);
} }
function AccountPageComponent_Conditional_42_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 12);
    i0.ɵɵtext(1, "Loading your details\u2026");
    i0.ɵɵelementEnd();
} }
function AccountPageComponent_For_45_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    const _r6 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 35);
    i0.ɵɵlistener("click", function AccountPageComponent_For_45_Conditional_0_Template_button_click_0_listener() { const target_r7 = i0.ɵɵrestoreView(_r6); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.select(target_r7)); });
    i0.ɵɵelementStart(1, "span", 36);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "span", 37);
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const card_r8 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(card_r8.label);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(card_r8.hint);
} }
function AccountPageComponent_For_45_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 34)(1, "span", 36);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "span", 37);
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "span", 38);
    i0.ɵɵtext(6, "Coming soon");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const card_r8 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(card_r8.label);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(card_r8.hint);
} }
function AccountPageComponent_For_45_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, AccountPageComponent_For_45_Conditional_0_Template, 5, 2, "button", 33)(1, AccountPageComponent_For_45_Conditional_1_Template, 7, 2, "div", 34);
} if (rf & 2) {
    let tmp_10_0;
    const card_r8 = ctx.$implicit;
    i0.ɵɵconditional((tmp_10_0 = card_r8.section) ? 0 : 1, tmp_10_0);
} }
const SECTION_TITLE = {
    profile: 'Update Personal Details',
    addresses: 'My Addresses',
    orders: 'My Orders',
};
/**
 * The account landing page.
 *
 * <p>Everything on it is per-customer and behind a token, so it renders on the
 * client only — there is nothing to prerender and nothing a crawler should see.
 *
 * <p>A tab per section, not a route per section: addresses and orders already
 * have their own components, and giving each a URL would mean routing,
 * guarding and SSR-excluding three pages instead of one for no reader-visible
 * benefit. Sections stay mounted and are shown or hidden with `[hidden]`
 * rather than `@if`, so switching tabs never re-fetches what a customer
 * already loaded once. A few sidebar items (Fabfamily, saved payment methods,
 * unsubscribe, account deletion) have no backing feature yet and are shown
 * disabled rather than as dead tabs, so the page matches the reference layout
 * without pretending those exist.
 */
export class AccountPageComponent {
    store = inject(UserStore);
    context = inject(StoreContextService);
    addressBook = viewChild(AddressBookComponent, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "addressBook" }] : /* istanbul ignore next */ []));
    orderHistory = viewChild(OrderHistoryComponent, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "orderHistory" }] : /* istanbul ignore next */ []));
    section = signal('profile', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "section" }] : /* istanbul ignore next */ []));
    editing = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "editing" }] : /* istanbul ignore next */ []));
    editFirstName = '';
    editLastName = '';
    editEmail = '';
    savingProfile = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "savingProfile" }] : /* istanbul ignore next */ []));
    resetSent = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "resetSent" }] : /* istanbul ignore next */ []));
    resettingPassword = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "resettingPassword" }] : /* istanbul ignore next */ []));
    /** What's real, in the order the reference layout shows it. */
    cards = [
        { label: 'My Addresses', hint: 'Save addresses for a smooth checkout', section: 'addresses' },
        { label: 'Fabfamily', hint: 'Earn rewards as you shop and use them' },
        { label: 'My Orders', hint: 'Check your order status', section: 'orders' },
        { label: 'Saved Cards', hint: 'If you want to see your saved cards' },
        { label: 'Saved UPI', hint: 'Pay faster next time' },
        { label: 'Unsubscribe', hint: 'See more details if you want to unsubscribe' },
        { label: 'Delete my Account', hint: 'Permanently remove your account' },
    ];
    constructor() {
        afterNextRender(() => {
            // Each section owns its own failure. One dead call must not blank the page
            // a customer opened because something already went wrong with an order.
            void this.store.loadProfile();
            void this.addressBook()?.load();
            void this.orderHistory()?.load();
        });
    }
    link(path) {
        return this.context.path(path);
    }
    select(section) {
        this.section.set(section);
    }
    sectionTitle() {
        return SECTION_TITLE[this.section()];
    }
    startEdit() {
        const profile = this.store.profile();
        if (!profile)
            return;
        this.editFirstName = profile.firstName ?? '';
        this.editLastName = profile.lastName ?? '';
        this.editEmail = profile.email;
        this.editing.set(true);
    }
    cancelEdit() {
        this.editing.set(false);
    }
    async saveProfile() {
        if (!this.editFirstName.trim() || !this.editEmail.trim())
            return;
        this.savingProfile.set(true);
        const ok = await this.store.updateProfile({
            firstName: this.editFirstName.trim(),
            lastName: this.editLastName.trim(),
            email: this.editEmail.trim(),
        });
        this.savingProfile.set(false);
        if (ok)
            this.editing.set(false);
    }
    async changePassword() {
        if (this.resettingPassword())
            return;
        this.resettingPassword.set(true);
        const ok = await this.store.requestPasswordReset();
        this.resettingPassword.set(false);
        if (ok)
            this.resetSent.set(true);
    }
    signOut() {
        this.store.signOut();
        location.href = this.context.path();
    }
    static ɵfac = function AccountPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || AccountPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: AccountPageComponent, selectors: [["app-account-page"]], viewQuery: function AccountPageComponent_Query(rf, ctx) { if (rf & 1) {
            i0.ɵɵviewQuerySignal(ctx.addressBook, AddressBookComponent, 5)(ctx.orderHistory, OrderHistoryComponent, 5);
        } if (rf & 2) {
            i0.ɵɵqueryAdvance(2);
        } }, decls: 54, vars: 12, consts: [["id", "main", 1, "container"], ["aria-label", "Breadcrumb", 1, "crumbs"], [3, "href"], ["aria-current", "page"], [1, "account-layout"], ["aria-label", "Account sections", 1, "side-nav"], ["type", "button", 3, "click"], [1, "soon"], [1, "main-panel"], [3, "hidden"], ["aria-labelledby", "profile-h", 1, "profile-card"], ["id", "profile-h", 1, "visually-hidden"], [1, "muted"], [1, "cards-grid"], [1, "signout-row"], ["type", "button", 1, "btn-signout", 3, "click"], [1, "identity"], [1, "edit-form"], [1, "fields"], [1, "name"], [1, "ok"], [1, "warn"], [1, "reset-sent"], ["type", "button", 1, "link", 3, "disabled"], ["type", "button", "aria-label", "Edit profile", 1, "edit", 3, "click"], ["type", "button", 1, "link", 3, "click", "disabled"], [1, "edit-form", 3, "ngSubmit"], ["type", "text", "name", "firstName", "required", "", 3, "ngModelChange", "ngModel"], ["type", "text", "name", "lastName", 3, "ngModelChange", "ngModel"], ["type", "email", "name", "email", "required", "", 3, "ngModelChange", "ngModel"], [1, "edit-actions"], ["type", "submit", 1, "btn", 3, "disabled"], ["type", "button", 1, "btn", "ghost", 3, "click"], ["type", "button", 1, "feature-card"], ["aria-disabled", "true", 1, "feature-card", "disabled"], ["type", "button", 1, "feature-card", 3, "click"], [1, "card-label"], [1, "card-hint"], [1, "soon-badge"]], template: function AccountPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 0)(2, "nav", 1)(3, "a", 2);
            i0.ɵɵtext(4, "Home");
            i0.ɵɵelementEnd();
            i0.ɵɵtext(5, " / ");
            i0.ɵɵelementStart(6, "span", 3);
            i0.ɵɵtext(7);
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(8, "div", 4)(9, "aside", 5)(10, "button", 6);
            i0.ɵɵlistener("click", function AccountPageComponent_Template_button_click_10_listener() { return ctx.select("profile"); });
            i0.ɵɵtext(11, " My Profile ");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(12, "button", 6);
            i0.ɵɵlistener("click", function AccountPageComponent_Template_button_click_12_listener() { return ctx.select("addresses"); });
            i0.ɵɵtext(13, " My Addresses ");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(14, "span", 7);
            i0.ɵɵtext(15, "Fabfamily ");
            i0.ɵɵelementStart(16, "em");
            i0.ɵɵtext(17, "Coming soon");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(18, "button", 6);
            i0.ɵɵlistener("click", function AccountPageComponent_Template_button_click_18_listener() { return ctx.select("orders"); });
            i0.ɵɵtext(19, " My Orders ");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(20, "span", 7);
            i0.ɵɵtext(21, "Saved Cards ");
            i0.ɵɵelementStart(22, "em");
            i0.ɵɵtext(23, "Coming soon");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(24, "span", 7);
            i0.ɵɵtext(25, "Saved UPI ");
            i0.ɵɵelementStart(26, "em");
            i0.ɵɵtext(27, "Coming soon");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(28, "span", 7);
            i0.ɵɵtext(29, "Unsubscribe ");
            i0.ɵɵelementStart(30, "em");
            i0.ɵɵtext(31, "Coming soon");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(32, "span", 7);
            i0.ɵɵtext(33, "Delete my Account ");
            i0.ɵɵelementStart(34, "em");
            i0.ɵɵtext(35, "Coming soon");
            i0.ɵɵelementEnd()()();
            i0.ɵɵelementStart(36, "div", 8)(37, "div", 9)(38, "section", 10)(39, "h1", 11);
            i0.ɵɵtext(40, "My Profile");
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(41, AccountPageComponent_Conditional_41_Template, 2, 1)(42, AccountPageComponent_Conditional_42_Template, 2, 0, "p", 12);
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(43, "div", 13);
            i0.ɵɵrepeaterCreate(44, AccountPageComponent_For_45_Template, 2, 1, null, null, _forTrack0);
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(46, "div", 9);
            i0.ɵɵelement(47, "app-address-book");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(48, "div", 9);
            i0.ɵɵelement(49, "app-order-history");
            i0.ɵɵelementEnd()()();
            i0.ɵɵelementStart(50, "div", 14)(51, "button", 15);
            i0.ɵɵlistener("click", function AccountPageComponent_Template_button_click_51_listener() { return ctx.signOut(); });
            i0.ɵɵtext(52, "Sign Out");
            i0.ɵɵelementEnd()()();
            i0.ɵɵelement(53, "app-site-footer");
        } if (rf & 2) {
            let tmp_6_0;
            i0.ɵɵadvance(3);
            i0.ɵɵproperty("href", ctx.link(""), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(4);
            i0.ɵɵtextInterpolate(ctx.sectionTitle());
            i0.ɵɵadvance(3);
            i0.ɵɵclassProp("on", ctx.section() === "profile");
            i0.ɵɵadvance(2);
            i0.ɵɵclassProp("on", ctx.section() === "addresses");
            i0.ɵɵadvance(6);
            i0.ɵɵclassProp("on", ctx.section() === "orders");
            i0.ɵɵadvance(19);
            i0.ɵɵproperty("hidden", ctx.section() !== "profile");
            i0.ɵɵadvance(4);
            i0.ɵɵconditional((tmp_6_0 = ctx.store.profile()) ? 41 : 42, tmp_6_0);
            i0.ɵɵadvance(3);
            i0.ɵɵrepeater(ctx.cards);
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("hidden", ctx.section() !== "addresses");
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("hidden", ctx.section() !== "orders");
        } }, dependencies: [FormsModule, i1.ɵNgNoValidate, i1.DefaultValueAccessor, i1.NgControlStatus, i1.NgControlStatusGroup, i1.RequiredValidator, i1.NgModel, i1.NgForm, SiteHeaderComponent, SiteFooterComponent,
            AddressBookComponent, OrderHistoryComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.crumbs[_ngcontent-%COMP%] { padding-block: var(--%NS%s-5) var(--%NS%s-4); font-size: var(--%NS%t-xs);\n          color: var(--%NS%c-ink-muted); }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.crumbs[_ngcontent-%COMP%]   [aria-current][_ngcontent-%COMP%] { color: var(--%NS%c-ink); }\n\n.account-layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-6); grid-template-columns: 1fr; }\n@media (min-width: 860px) {\n  .account-layout[_ngcontent-%COMP%] { grid-template-columns: 220px 1fr; align-items: start; }\n}\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------------[_ngcontent-%COMP%]   sidebar\n.side-nav[_ngcontent-%COMP%] { display: grid; border: 1px solid var(--%NS%c-border); }\n.side-nav[_ngcontent-%COMP%]   button[_ngcontent-%COMP%], .side-nav[_ngcontent-%COMP%]   .soon[_ngcontent-%COMP%] {\n  display: block; width: 100%; text-align: start; padding: var(--%NS%s-4);\n  font: var(--%NS%t-sm) var(--%NS%f-sans); color: var(--%NS%c-ink); background: none; border: 0;\n  border-bottom: 1px solid var(--%NS%c-border); cursor: pointer;\n}\n.side-nav[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:last-child, .side-nav[_ngcontent-%COMP%]   .soon[_ngcontent-%COMP%]:last-child { border-bottom: 0; }\n.side-nav[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); background: var(--%NS%c-surface-warm); }\n.side-nav[_ngcontent-%COMP%]   button.on[_ngcontent-%COMP%] { color: var(--%NS%c-accent); font-weight: var(--%NS%w-semibold);\n                       background: var(--%NS%c-surface-warm); }\n.side-nav[_ngcontent-%COMP%]   .soon[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); cursor: default; }\n.side-nav[_ngcontent-%COMP%]   .soon[_ngcontent-%COMP%]   em[_ngcontent-%COMP%] { display: block; font-style: normal; font-size: 10px;\n                      text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n                      color: var(--%NS%c-ink-muted); margin-top: 2px; }\n\n//[_ngcontent-%COMP%]   ---------------------------------------------------------------[_ngcontent-%COMP%]   main[_ngcontent-%COMP%]   panel\n.main-panel[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-6); }\n\n.profile-card[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); border: 1px solid var(--%NS%c-border);\n                 padding: var(--%NS%s-8); }\n.identity[_ngcontent-%COMP%] { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--%NS%s-4); }\n.fields[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); font-size: var(--%NS%t-sm); }\n.name[_ngcontent-%COMP%] { font-size: var(--%NS%t-lg); font-weight: var(--%NS%w-semibold); }\n.fields[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { margin: 0; display: flex; align-items: center; gap: var(--%NS%s-2); }\n\n.ok[_ngcontent-%COMP%]   { font-size: 10px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n        color: var(--%NS%c-success); border: 1px solid var(--%NS%c-success); padding: 0 var(--%NS%s-2); }\n.warn[_ngcontent-%COMP%] { font-size: 10px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n        color: var(--%NS%c-urgent); border: 1px solid var(--%NS%c-urgent); padding: 0 var(--%NS%s-2); }\n.muted[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n\n.link[_ngcontent-%COMP%] { background: none; border: 0; padding: 0; cursor: pointer; font-size: var(--%NS%t-sm);\n        color: var(--%NS%c-accent); text-decoration: underline; text-underline-offset: 3px;\n        justify-self: start; margin-top: var(--%NS%s-1); }\n.link[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent-hover); }\n.link[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n.reset-sent[_ngcontent-%COMP%] { color: var(--%NS%c-success); font-size: var(--%NS%t-xs); margin-top: var(--%NS%s-1); }\n\n.edit[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border-strong);\n        width: 32px; height: 32px; border-radius: var(--%NS%radius-pill); cursor: pointer;\n        display: grid; place-items: center; flex: none; }\n.edit[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent); }\n\n.edit-form[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); max-width: 360px; }\n.edit-form[_ngcontent-%COMP%]   label[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-1); font-size: var(--%NS%t-xs);\n                    color: var(--%NS%c-ink-muted); text-transform: uppercase;\n                    letter-spacing: var(--%NS%track-wide); }\n.edit-form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { font: var(--%NS%t-sm) var(--%NS%f-sans); padding: var(--%NS%s-2) var(--%NS%s-3);\n                    border: 1px solid var(--%NS%c-border-strong); background: var(--%NS%c-surface);\n                    color: var(--%NS%c-ink); text-transform: none; letter-spacing: normal; }\n.edit-actions[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-3); margin-top: var(--%NS%s-1); }\n.btn[_ngcontent-%COMP%] { font: inherit; font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold);\n       padding: var(--%NS%s-2) var(--%NS%s-5); background: var(--%NS%c-accent); color: #fff;\n       border: 1px solid transparent; cursor: pointer; }\n.btn[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n.btn.ghost[_ngcontent-%COMP%] { background: transparent; border-color: var(--%NS%c-border-strong); color: var(--%NS%c-ink); }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------------[_ngcontent-%COMP%]   cards\n.cards-grid[_ngcontent-%COMP%] { display: grid; grid-template-columns: repeat(3, 1fr); gap: var(--%NS%s-5); }\n@media (max-width: 700px) { .cards-grid[_ngcontent-%COMP%] { grid-template-columns: 1fr 1fr; } }\n@media (max-width: 460px) { .cards-grid[_ngcontent-%COMP%] { grid-template-columns: 1fr; } }\n\n.feature-card[_ngcontent-%COMP%] { position: relative; display: grid; justify-items: center; text-align: center;\n                gap: var(--%NS%s-2); padding: var(--%NS%s-6) var(--%NS%s-4); border: 1px solid var(--%NS%c-border);\n                background: var(--%NS%c-surface); color: var(--%NS%c-ink); font-family: inherit; }\nbutton.feature-card[_ngcontent-%COMP%] { cursor: pointer; width: 100%; }\nbutton.feature-card[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); box-shadow: var(--%NS%shadow-sm); }\n.feature-card.disabled[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n\n.card-label[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold); }\n.card-hint[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.feature-card.disabled[_ngcontent-%COMP%]   .card-hint[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n\n.soon-badge[_ngcontent-%COMP%] { position: absolute; top: var(--%NS%s-3); inset-inline-end: var(--%NS%s-3);\n              font-size: 9px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n              color: var(--%NS%c-ink-muted); background: var(--%NS%c-surface-deep);\n              padding: 2px var(--%NS%s-2); border-radius: var(--%NS%radius-pill); }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------------[_ngcontent-%COMP%]   sign[_ngcontent-%COMP%]   out\n.signout-row[_ngcontent-%COMP%] { display: flex; justify-content: center; padding-block: var(--%NS%s-10); }\n.btn-signout[_ngcontent-%COMP%] { font: inherit; font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold);\n               padding: var(--%NS%s-3) var(--%NS%s-10); background: var(--%NS%c-accent); color: #fff;\n               border: none; border-radius: var(--%NS%radius-pill); cursor: pointer; }\n.btn-signout[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(AccountPageComponent, [{
        type: Component,
        args: [{ selector: 'app-account-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [FormsModule, SiteHeaderComponent, SiteFooterComponent,
                    AddressBookComponent, OrderHistoryComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  <nav class=\"crumbs\" aria-label=\"Breadcrumb\">\n    <a [href]=\"link('')\">Home</a> / <span aria-current=\"page\">{{ sectionTitle() }}</span>\n  </nav>\n\n  <div class=\"account-layout\">\n    <aside class=\"side-nav\" aria-label=\"Account sections\">\n      <button type=\"button\" [class.on]=\"section() === 'profile'\" (click)=\"select('profile')\">\n        My Profile\n      </button>\n      <button type=\"button\" [class.on]=\"section() === 'addresses'\" (click)=\"select('addresses')\">\n        My Addresses\n      </button>\n      <span class=\"soon\">Fabfamily <em>Coming soon</em></span>\n      <button type=\"button\" [class.on]=\"section() === 'orders'\" (click)=\"select('orders')\">\n        My Orders\n      </button>\n      <span class=\"soon\">Saved Cards <em>Coming soon</em></span>\n      <span class=\"soon\">Saved UPI <em>Coming soon</em></span>\n      <span class=\"soon\">Unsubscribe <em>Coming soon</em></span>\n      <span class=\"soon\">Delete my Account <em>Coming soon</em></span>\n    </aside>\n\n    <div class=\"main-panel\">\n      <div [hidden]=\"section() !== 'profile'\">\n        <section class=\"profile-card\" aria-labelledby=\"profile-h\">\n          <h1 id=\"profile-h\" class=\"visually-hidden\">My Profile</h1>\n\n          @if (store.profile(); as profile) {\n            @if (!editing()) {\n              <div class=\"identity\">\n                <div class=\"fields\">\n                  <strong class=\"name\">{{ profile.firstName }} {{ profile.lastName }}</strong>\n                  <p>\n                    {{ profile.phone ?? 'No phone on file' }}\n                    @if (profile.phone && profile.phoneVerified) { <span class=\"ok\">Verified</span> }\n                  </p>\n                  <p>\n                    {{ profile.email }}\n                    @if (!profile.emailVerified) { <span class=\"warn\">Not verified</span> }\n                  </p>\n\n                  @if (resetSent()) {\n                    <p class=\"reset-sent\">Check your email for a reset link.</p>\n                  } @else {\n                    <button type=\"button\" class=\"link\" [disabled]=\"resettingPassword()\"\n                            (click)=\"changePassword()\">\n                      {{ resettingPassword() ? 'Sending\u2026' : 'Change Password' }}\n                    </button>\n                  }\n                </div>\n                <button type=\"button\" class=\"edit\" aria-label=\"Edit profile\" (click)=\"startEdit()\">\u270E</button>\n              </div>\n            } @else {\n              <form class=\"edit-form\" (ngSubmit)=\"saveProfile()\">\n                <label>First name <input type=\"text\" name=\"firstName\" required [(ngModel)]=\"editFirstName\"></label>\n                <label>Last name <input type=\"text\" name=\"lastName\" [(ngModel)]=\"editLastName\"></label>\n                <label>Email <input type=\"email\" name=\"email\" required [(ngModel)]=\"editEmail\"></label>\n                <div class=\"edit-actions\">\n                  <button type=\"submit\" class=\"btn\" [disabled]=\"savingProfile()\">\n                    {{ savingProfile() ? 'Saving\u2026' : 'Save' }}\n                  </button>\n                  <button type=\"button\" class=\"btn ghost\" (click)=\"cancelEdit()\">Cancel</button>\n                </div>\n              </form>\n            }\n          } @else {\n            <p class=\"muted\">Loading your details\u2026</p>\n          }\n        </section>\n\n        <div class=\"cards-grid\">\n          @for (card of cards; track card.label) {\n            @if (card.section; as target) {\n              <button type=\"button\" class=\"feature-card\" (click)=\"select(target)\">\n                <span class=\"card-label\">{{ card.label }}</span>\n                <span class=\"card-hint\">{{ card.hint }}</span>\n              </button>\n            } @else {\n              <div class=\"feature-card disabled\" aria-disabled=\"true\">\n                <span class=\"card-label\">{{ card.label }}</span>\n                <span class=\"card-hint\">{{ card.hint }}</span>\n                <span class=\"soon-badge\">Coming soon</span>\n              </div>\n            }\n          }\n        </div>\n      </div>\n\n      <div [hidden]=\"section() !== 'addresses'\">\n        <app-address-book />\n      </div>\n\n      <div [hidden]=\"section() !== 'orders'\">\n        <app-order-history />\n      </div>\n    </div>\n  </div>\n\n  <div class=\"signout-row\">\n    <button type=\"button\" class=\"btn-signout\" (click)=\"signOut()\">Sign Out</button>\n  </div>\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.crumbs { padding-block: var(--s-5) var(--s-4); font-size: var(--t-xs);\n          color: var(--c-ink-muted); }\n.crumbs a { color: var(--c-ink-muted); }\n.crumbs a:hover { color: var(--c-accent); }\n.crumbs [aria-current] { color: var(--c-ink); }\n\n.account-layout { display: grid; gap: var(--s-6); grid-template-columns: 1fr; }\n@media (min-width: 860px) {\n  .account-layout { grid-template-columns: 220px 1fr; align-items: start; }\n}\n\n// ------------------------------------------------------------------ sidebar\n.side-nav { display: grid; border: 1px solid var(--c-border); }\n.side-nav button, .side-nav .soon {\n  display: block; width: 100%; text-align: start; padding: var(--s-4);\n  font: var(--t-sm) var(--f-sans); color: var(--c-ink); background: none; border: 0;\n  border-bottom: 1px solid var(--c-border); cursor: pointer;\n}\n.side-nav button:last-child, .side-nav .soon:last-child { border-bottom: 0; }\n.side-nav button:hover { color: var(--c-accent); background: var(--c-surface-warm); }\n.side-nav button.on { color: var(--c-accent); font-weight: var(--w-semibold);\n                       background: var(--c-surface-warm); }\n.side-nav .soon { color: var(--c-ink-muted); cursor: default; }\n.side-nav .soon em { display: block; font-style: normal; font-size: 10px;\n                      text-transform: uppercase; letter-spacing: var(--track-wide);\n                      color: var(--c-ink-muted); margin-top: 2px; }\n\n// --------------------------------------------------------------- main panel\n.main-panel { display: grid; gap: var(--s-6); }\n\n.profile-card { background: var(--c-surface-sunk); border: 1px solid var(--c-border);\n                 padding: var(--s-8); }\n.identity { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--s-4); }\n.fields { display: grid; gap: var(--s-2); font-size: var(--t-sm); }\n.name { font-size: var(--t-lg); font-weight: var(--w-semibold); }\n.fields p { margin: 0; display: flex; align-items: center; gap: var(--s-2); }\n\n.ok   { font-size: 10px; text-transform: uppercase; letter-spacing: var(--track-wide);\n        color: var(--c-success); border: 1px solid var(--c-success); padding: 0 var(--s-2); }\n.warn { font-size: 10px; text-transform: uppercase; letter-spacing: var(--track-wide);\n        color: var(--c-urgent); border: 1px solid var(--c-urgent); padding: 0 var(--s-2); }\n.muted { color: var(--c-ink-muted); }\n\n.link { background: none; border: 0; padding: 0; cursor: pointer; font-size: var(--t-sm);\n        color: var(--c-accent); text-decoration: underline; text-underline-offset: 3px;\n        justify-self: start; margin-top: var(--s-1); }\n.link:hover { color: var(--c-accent-hover); }\n.link:disabled { opacity: 0.6; cursor: default; }\n.reset-sent { color: var(--c-success); font-size: var(--t-xs); margin-top: var(--s-1); }\n\n.edit { background: var(--c-surface); border: 1px solid var(--c-border-strong);\n        width: 32px; height: 32px; border-radius: var(--radius-pill); cursor: pointer;\n        display: grid; place-items: center; flex: none; }\n.edit:hover { border-color: var(--c-accent); color: var(--c-accent); }\n\n.edit-form { display: grid; gap: var(--s-3); max-width: 360px; }\n.edit-form label { display: grid; gap: var(--s-1); font-size: var(--t-xs);\n                    color: var(--c-ink-muted); text-transform: uppercase;\n                    letter-spacing: var(--track-wide); }\n.edit-form input { font: var(--t-sm) var(--f-sans); padding: var(--s-2) var(--s-3);\n                    border: 1px solid var(--c-border-strong); background: var(--c-surface);\n                    color: var(--c-ink); text-transform: none; letter-spacing: normal; }\n.edit-actions { display: flex; gap: var(--s-3); margin-top: var(--s-1); }\n.btn { font: inherit; font-size: var(--t-sm); font-weight: var(--w-semibold);\n       padding: var(--s-2) var(--s-5); background: var(--c-accent); color: #fff;\n       border: 1px solid transparent; cursor: pointer; }\n.btn:hover { background: var(--c-accent-hover); }\n.btn:disabled { opacity: 0.6; cursor: default; }\n.btn.ghost { background: transparent; border-color: var(--c-border-strong); color: var(--c-ink); }\n\n// ----------------------------------------------------------------- cards\n.cards-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: var(--s-5); }\n@media (max-width: 700px) { .cards-grid { grid-template-columns: 1fr 1fr; } }\n@media (max-width: 460px) { .cards-grid { grid-template-columns: 1fr; } }\n\n.feature-card { position: relative; display: grid; justify-items: center; text-align: center;\n                gap: var(--s-2); padding: var(--s-6) var(--s-4); border: 1px solid var(--c-border);\n                background: var(--c-surface); color: var(--c-ink); font-family: inherit; }\nbutton.feature-card { cursor: pointer; width: 100%; }\nbutton.feature-card:hover { border-color: var(--c-accent); box-shadow: var(--shadow-sm); }\n.feature-card.disabled { color: var(--c-ink-muted); }\n\n.card-label { font-size: var(--t-sm); font-weight: var(--w-semibold); }\n.card-hint { font-size: var(--t-xs); color: var(--c-ink-muted); }\n.feature-card.disabled .card-hint { color: var(--c-ink-muted); }\n\n.soon-badge { position: absolute; top: var(--s-3); inset-inline-end: var(--s-3);\n              font-size: 9px; text-transform: uppercase; letter-spacing: var(--track-wide);\n              color: var(--c-ink-muted); background: var(--c-surface-deep);\n              padding: 2px var(--s-2); border-radius: var(--radius-pill); }\n\n// ------------------------------------------------------------------ sign out\n.signout-row { display: flex; justify-content: center; padding-block: var(--s-10); }\n.btn-signout { font: inherit; font-size: var(--t-sm); font-weight: var(--w-semibold);\n               padding: var(--s-3) var(--s-10); background: var(--c-accent); color: #fff;\n               border: none; border-radius: var(--radius-pill); cursor: pointer; }\n.btn-signout:hover { background: var(--c-accent-hover); }\n"] }]
    }], () => [], { addressBook: [{ type: i0.ViewChild, args: [i0.forwardRef(() => AddressBookComponent), { isSignal: true }] }], orderHistory: [{ type: i0.ViewChild, args: [i0.forwardRef(() => OrderHistoryComponent), { isSignal: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(AccountPageComponent, { className: "AccountPageComponent", filePath: "src/app/features/user/account.page.ts", lineNumber: 48 }); })();
