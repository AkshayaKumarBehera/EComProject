import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import * as i0 from "@angular/core";
export class App {
    static ɵfac = function App_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || App)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: App, selectors: [["app-root"]], decls: 3, vars: 0, consts: [["href", "#main", 1, "skip"]], template: function App_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelementStart(0, "a", 0);
            i0.ɵɵtext(1, "Skip to content");
            i0.ɵɵelementEnd();
            i0.ɵɵelement(2, "router-outlet");
        } }, dependencies: [RouterOutlet], styles: [".skip[_ngcontent-%COMP%] { position: absolute; left: -9999px; top: 0; background: var(--%NS%c-ink);\n            color: #fff; padding: var(--%NS%s-3) var(--%NS%s-4); z-index: 100; }\n    .skip[_ngcontent-%COMP%]:focus { left: 0; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(App, [{
        type: Component,
        args: [{ selector: 'app-root', changeDetection: ChangeDetectionStrategy.OnPush, imports: [RouterOutlet], template: `
    <a class="skip" href="#main">Skip to content</a>
    <router-outlet />
  `, styles: ["\n    .skip { position: absolute; left: -9999px; top: 0; background: var(--c-ink);\n            color: #fff; padding: var(--s-3) var(--s-4); z-index: 100; }\n    .skip:focus { left: 0; }\n  "] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(App, { className: "App", filePath: "src/app/app.ts", lineNumber: 18 }); })();
