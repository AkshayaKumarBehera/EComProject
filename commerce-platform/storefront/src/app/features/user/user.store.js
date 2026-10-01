import { Injectable, inject, signal, computed } from '@angular/core';
import { UserApi } from './user.api';
import { AuthStore } from './auth.store';
import * as i0 from "@angular/core";
/**
 * Session and sign-in state.
 *
 * <p>Holds the flow, not just the result: OTP sign-in is two requests with a
 * code in between, and the page needs to know which half it is in. Keeping that
 * here rather than in the component means the same flow can be reused by a
 * checkout sign-in step without lifting anything.
 */
export class UserStore {
    api = inject(UserApi);
    auth = inject(AuthStore);
    _step = signal('phone', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_step" }] : /* istanbul ignore next */ []));
    _phone = signal('', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_phone" }] : /* istanbul ignore next */ []));
    _busy = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_busy" }] : /* istanbul ignore next */ []));
    _error = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_error" }] : /* istanbul ignore next */ []));
    _profile = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_profile" }] : /* istanbul ignore next */ []));
    step = this._step.asReadonly();
    phone = this._phone.asReadonly();
    busy = this._busy.asReadonly();
    error = this._error.asReadonly();
    profile = this._profile.asReadonly();
    isSignedIn = this.auth.isSignedIn;
    displayName = computed(() => this._profile()?.firstName ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "displayName" }] : /* istanbul ignore next */ []));
    useOtp() { this._step.set('phone'); this._error.set(null); }
    // ------------------------------------------------------------- sign up
    _signUpStep = signal('phone', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_signUpStep" }] : /* istanbul ignore next */ []));
    _verifiedOtp = signal('', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_verifiedOtp" }] : /* istanbul ignore next */ []));
    signUpStep = this._signUpStep.asReadonly();
    async sendRegistrationOtp(phone) {
        await this.run(async () => {
            await this.api.requestRegistrationOtp(phone);
            this._phone.set(phone);
            // Advances regardless: the endpoint is silent about whether the number is
            // already registered, and branching here would leak exactly that.
            this._signUpStep.set('otp');
        });
    }
    /**
     * Holds the code and moves to the details step.
     *
     * <p>The code is not verified separately — registration consumes it in the
     * same call that creates the account, because an OTP is single-use and
     * checking it first would burn it before the details were submitted.
     */
    captureOtp(otp) {
        this._verifiedOtp.set(otp);
        this._signUpStep.set('details');
        this._error.set(null);
    }
    async completeSignUp(input) {
        return this.run(async () => {
            this.auth.signIn(await this.api.register({
                phone: this._phone(), otp: this._verifiedOtp(),
                email: input.email, firstName: input.firstName, lastName: input.lastName,
            }));
            await this.loadProfile();
        });
    }
    restartSignUp() {
        this._signUpStep.set('phone');
        this._verifiedOtp.set('');
        this._error.set(null);
    }
    usePassword() { this._step.set('password'); this._error.set(null); }
    async sendOtp(phone) {
        await this.run(async () => {
            await this.api.requestLoginOtp(phone);
            this._phone.set(phone);
            // Advances whether or not the number is registered — the endpoint is
            // deliberately silent about that, and branching here would leak it.
            this._step.set('otp');
        });
    }
    async verifyOtp(otp) {
        return this.run(async () => {
            this.auth.signIn(await this.api.loginWithOtp(this._phone(), otp));
            await this.loadProfile();
        });
    }
    async signInWithPassword(email, password) {
        return this.run(async () => {
            this.auth.signIn(await this.api.loginWithPassword(email, password));
            await this.loadProfile();
        });
    }
    async loadProfile() {
        if (!this.auth.isSignedIn())
            return;
        try {
            this._profile.set(await this.api.profile());
        }
        catch {
            // A profile that will not load is not a reason to appear signed out.
        }
    }
    async updateProfile(input) {
        return this.run(async () => {
            this._profile.set(await this.api.updateProfile(input));
        });
    }
    /**
     * Sends a reset link to the address on file, rather than taking a current
     * password here — this account may have signed up with an OTP and never
     * set one, and "change" implies knowing one already.
     */
    async requestPasswordReset() {
        const email = this._profile()?.email;
        if (!email)
            return false;
        return this.run(() => this.api.forgotPassword(email));
    }
    signOut() {
        this.auth.signOut();
        this._profile.set(null);
        this._step.set('phone');
    }
    async run(operation) {
        this._busy.set(true);
        this._error.set(null);
        try {
            await operation();
            return true;
        }
        catch (failure) {
            this._error.set(messageFrom(failure));
            return false;
        }
        finally {
            this._busy.set(false);
        }
    }
    static ɵfac = function UserStore_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || UserStore)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: UserStore, factory: UserStore.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(UserStore, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
/**
 * Turns a failure into something a customer can act on.
 *
 * <p>The backend returns RFC 9457 problem+json with a stable `code` and a
 * deliberately vague `detail` for auth failures — it must not reveal whether an
 * account exists. That vagueness is preserved here rather than "improved".
 */
function messageFrom(failure) {
    const problem = failure;
    const code = problem?.error?.code;
    if (code === 'otp.too_many_requests') {
        return 'Too many codes requested. Please wait a few minutes and try again.';
    }
    if (code === 'otp.invalid') {
        return 'That code is not valid. Check it and try again, or request a new one.';
    }
    if (code === 'auth.failed') {
        return 'Email or password is incorrect.';
    }
    if (code === 'registration.phone_taken' || code === 'registration.email_taken') {
        return problem?.error?.detail ?? 'That account already exists. Try signing in instead.';
    }
    if (code === 'auth.account_disabled') {
        return 'This account is not active. Please contact support.';
    }
    if (problem?.status === 0) {
        return 'We could not reach the server. Check your connection and try again.';
    }
    return problem?.error?.detail ?? 'Something went wrong. Please try again.';
}
