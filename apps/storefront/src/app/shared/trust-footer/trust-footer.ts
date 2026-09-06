import { Component, ChangeDetectionStrategy } from '@angular/core';

/**
 * The reassurance strip under the bag and checkout pages.
 *
 * <p>Payment marks are set as wordmarks rather than brand logo files. A logo
 * would have to be an inlined asset under the storefront's CSP, and shipping
 * third-party brand artwork is a licensing question, not a styling one. The
 * strip's job — showing that the familiar ways to pay are accepted — is done
 * either way, and only lists methods this store can actually take.
 */
@Component({
  selector: 'app-trust-footer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './trust-footer.html',
  styleUrl: './trust-footer.scss',
})
export class TrustFooterComponent {
  protected readonly marks = [
    'UPI', 'RuPay', 'VISA', 'Mastercard', 'Amex',
    'Net banking', 'Wallets', 'Cash on delivery',
  ];
}
