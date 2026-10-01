import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * Authentication and profile endpoints.
 *
 * <p>The OTP endpoints return 202 whether or not the identifier is registered,
 * which is deliberate on the server side — so this client must not treat a
 * success as proof an account exists, and the UI never says "no such number".
 */
export class UserApi {
    http = inject(HttpClient);
    requestLoginOtp(phone) {
        return firstValueFrom(this.http.post('/auth/otp/request', { phone }));
    }
    loginWithOtp(phone, otp) {
        return firstValueFrom(this.http.post('/auth/otp/verify', { phone, otp }));
    }
    loginWithPassword(email, password) {
        return firstValueFrom(this.http.post('/auth/login', { email, password }));
    }
    requestRegistrationOtp(phone) {
        return firstValueFrom(this.http.post('/auth/register/otp', { phone }));
    }
    register(input) {
        return firstValueFrom(this.http.post('/auth/register', input));
    }
    forgotPassword(email) {
        return firstValueFrom(this.http.post('/auth/password/forgot', { email }));
    }
    profile() {
        return firstValueFrom(this.http.get('/account/profile'));
    }
    updateProfile(input) {
        return firstValueFrom(this.http.put('/account/profile', input));
    }
    addresses() {
        return firstValueFrom(this.http.get('/account/addresses'));
    }
    addAddress(input) {
        return firstValueFrom(this.http.post('/account/addresses', input));
    }
    updateAddress(id, input) {
        return firstValueFrom(this.http.put(`/account/addresses/${id}`, input));
    }
    deleteAddress(id) {
        return firstValueFrom(this.http.delete(`/account/addresses/${id}`));
    }
    setDefaultShipping(id) {
        return firstValueFrom(this.http.put(`/account/addresses/${id}/default-shipping`, {}));
    }
    setDefaultBilling(id) {
        return firstValueFrom(this.http.put(`/account/addresses/${id}/default-billing`, {}));
    }
    logout(refreshToken) {
        return firstValueFrom(this.http.post('/auth/logout', { refreshToken }));
    }
    static ɵfac = function UserApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || UserApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: UserApi, factory: UserApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(UserApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
