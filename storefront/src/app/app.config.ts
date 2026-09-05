import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { storeContextInterceptor } from './core/store-context.interceptor';
import { authInterceptor } from './features/user/auth.interceptor';
import { staffAuthInterceptor } from './backoffice/auth/staff-auth.interceptor';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { provideClientHydration } from '@angular/platform-browser';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    // withFetch is required for SSR: the XHR backend has no server implementation.
    provideHttpClient(withFetch(),
      withInterceptors([storeContextInterceptor, authInterceptor, staffAuthInterceptor])),
    provideClientHydration()
  ]
};
