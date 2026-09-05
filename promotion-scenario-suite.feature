# ============================================================================
# Promotion & Coupon Scenario Suite
#
# Executes action 4 of the build roadmap: written BEFORE the rule interpreter
# exists, so it acts as that component's specification rather than its
# after-the-fact test. Mitigates risk R1 (the interpreter replaces Drools with
# bespoke code and is the highest-risk component in the build).
#
# Every mechanic below was found in the SAP source analysis and MUST be
# expressible as data (a seeded rule_action_definition + parameters) with no
# code change per mechanic. If a scenario here requires a new Java class to
# pass, the definition catalog is wrong.
#
# Currency: INR. Prices are gross (MRP-incl-GST) per the store default.
# ============================================================================

Feature: Cart-total and order-level discounts

  Background:
    Given a store "flagship-in" with currency "INR"
    And a customer "asha" in segment "RETAIL"

  Scenario: Order percentage discount applies above threshold
    Given a promotion "SAVE10" that gives 10% off the order when cart total is at least 3000
    And a cart containing:
      | sku          | qty | unit price |
      | KURTA-RED-M  | 2   | 1800       |
    When the cart is calculated
    Then the discount total should be 360.00
    And the grand total should be 3240.00
    And promotion "SAVE10" should have fired once

  Scenario: Order discount does not apply below threshold
    Given a promotion "SAVE10" that gives 10% off the order when cart total is at least 3000
    And a cart containing:
      | sku          | qty | unit price |
      | KURTA-RED-M  | 1   | 1800       |
    When the cart is calculated
    Then no promotion should have fired
    And the grand total should be 1800.00

  # Boundary trio - the classic off-by-one surface
  Scenario Outline: Threshold boundary behaviour
    Given a promotion "SAVE10" that gives 10% off the order when cart total is at least 3000
    And a cart with a single line totalling <cart total>
    When the cart is calculated
    Then promotion "SAVE10" should have fired <times> time(s)

    Examples:
      | cart total | times |
      | 2999       | 0     |
      | 3000       | 1     |
      | 3001       | 1     |

  Scenario: Fixed-amount order discount never exceeds the cart total
    Given a promotion "FLAT500" that gives 500 off the order when cart total is at least 400
    And a cart with a single line totalling 450
    When the cart is calculated
    Then the discount total should be 450.00
    And the grand total should be 0.00
    # Guards against negative totals - a real defect class in discount engines


Feature: Product and line-level mechanics

  Background:
    Given a store "flagship-in" with currency "INR"

  Scenario: BOGO - buy one get one free on the same SKU
    Given a promotion "BOGO-TEE" that for every 2 of "TEE-BLK-L" makes 1 free
    And a cart containing:
      | sku       | qty | unit price |
      | TEE-BLK-L | 2   | 900        |
    When the cart is calculated
    Then the discount total should be 900.00
    And 2 units of "TEE-BLK-L" should be recorded as consumed

  Scenario: BOGO applies twice when quantity allows
    Given a promotion "BOGO-TEE" that for every 2 of "TEE-BLK-L" makes 1 free
    And a cart containing:
      | sku       | qty | unit price |
      | TEE-BLK-L | 4   | 900        |
    When the cart is calculated
    Then the discount total should be 1800.00

  Scenario: BOGO ignores the unpaired remainder
    Given a promotion "BOGO-TEE" that for every 2 of "TEE-BLK-L" makes 1 free
    And a cart containing:
      | sku       | qty | unit price |
      | TEE-BLK-L | 3   | 900        |
    When the cart is calculated
    Then the discount total should be 900.00
    And 2 units of "TEE-BLK-L" should be recorded as consumed
    # The 3rd unit must remain unconsumed and available to other promotions

  Scenario: Multi-buy - 3 for a fixed bundle price
    Given a promotion "3FOR2000" that prices any 3 of category "tees" at 2000
    And a cart containing:
      | sku       | qty | unit price |
      | TEE-BLK-L | 2   | 900        |
      | TEE-WHT-M | 1   | 900        |
    When the cart is calculated
    Then the grand total should be 2000.00

  Scenario: Stepped multi-buy picks the best qualifying tier
    Given a promotion "STEPPED" with tiers:
      | qty | bundle price |
      | 3   | 2400         |
      | 5   | 3500         |
    And a cart containing 5 units of "TEE-BLK-L" at 900 each
    When the cart is calculated
    Then the grand total should be 3500.00
    # Must select the 5-tier, not apply the 3-tier plus 2 at full price

  Scenario: Fixed price on a specific SKU
    Given a promotion "FIXED-799" that sets the price of "KURTA-RED-M" to 799
    And a cart containing 2 units of "KURTA-RED-M" at 1800 each
    When the cart is calculated
    Then the grand total should be 1598.00

  Scenario: Percentage discount scoped to a category
    Given a promotion "ETHNIC20" that gives 20% off items in category "ethnic-wear"
    And "KURTA-RED-M" is in category "ethnic-wear"
    And "TEE-BLK-L" is not in category "ethnic-wear"
    And a cart containing:
      | sku         | qty | unit price |
      | KURTA-RED-M | 1   | 1800       |
      | TEE-BLK-L   | 1   | 900        |
    When the cart is calculated
    Then the discount total should be 360.00
    And no discount should be applied to line "TEE-BLK-L"

  Scenario: Excluded products are honoured within a qualifying category
    Given a promotion "ETHNIC20" that gives 20% off category "ethnic-wear" excluding "KURTA-LTD-M"
    And a cart containing 1 unit of "KURTA-LTD-M" at 4000
    When the cart is calculated
    Then no promotion should have fired


Feature: Partner and bundle mechanics

  Scenario: Perfect partner - qualifying product unlocks a discount on the target
    Given a promotion "SHOE-SOCKS" that when category "footwear" is in the cart gives 50% off category "socks"
    And a cart containing:
      | sku          | qty | unit price | category |
      | SHOE-RUN-9   | 1   | 3500       | footwear |
      | SOCK-WHT-STD | 1   | 400        | socks    |
    When the cart is calculated
    Then the discount total should be 200.00
    And no discount should be applied to line "SHOE-RUN-9"

  Scenario: Perfect partner does not fire without the qualifying product
    Given a promotion "SHOE-SOCKS" that when category "footwear" is in the cart gives 50% off category "socks"
    And a cart containing 1 unit of "SOCK-WHT-STD" at 400 in category "socks"
    When the cart is calculated
    Then no promotion should have fired

  Scenario: Bundle target price across a qualifying set
    Given a promotion "OUTFIT" that prices 1 of category "tops" plus 1 of category "bottoms" at 2500
    And a cart containing:
      | sku         | qty | unit price | category |
      | SHIRT-BLU-M | 1   | 1600       | tops     |
      | JEANS-IND-32| 1   | 2200       | bottoms  |
    When the cart is calculated
    Then the grand total should be 2500.00


Feature: Threshold rewards

  Scenario: Threshold free gift adds a zero-priced line
    Given a promotion "GIFT3000" that adds a free "TOTE-CANVAS" when cart total is at least 3000
    And a cart containing 1 unit of "KURTA-RED-M" at 3200
    When the cart is calculated
    Then the cart should contain a gift line for "TOTE-CANVAS"
    And the gift line total should be 0.00
    And the grand total should be 3200.00

  Scenario: Free gift is removed when the cart drops below threshold
    Given a promotion "GIFT3000" that adds a free "TOTE-CANVAS" when cart total is at least 3000
    And a cart containing 1 unit of "KURTA-RED-M" at 3200
    And the cart has been calculated
    When the quantity of "KURTA-RED-M" is changed to 0
    And the cart is calculated
    Then the cart should not contain a gift line
    # Re-evaluation on mutation - a classic source of orphaned gift lines

  Scenario: Threshold free shipping
    Given a delivery mode "standard" costing 99 for store "flagship-in"
    And a promotion "FREESHIP" that makes delivery free when cart total is at least 1500
    And a cart containing 1 unit of "KURTA-RED-M" at 1800
    When the cart is calculated
    Then the delivery cost should be 0.00

  Scenario: Potential-promotion message when just below threshold
    Given a promotion "FREESHIP" that makes delivery free when cart total is at least 1500
    And a cart containing 1 unit of "TEE-BLK-L" at 1400
    When the cart is calculated
    Then a potential-promotion message should be present for "FREESHIP"
    And the delivery cost should be 99.00


Feature: Stacking, priority, exclusivity and run limits

  Scenario: Higher-priority promotion is evaluated first
    Given a promotion "P-HIGH" with priority 1000 giving 20% off the order when total is at least 2000
    And a promotion "P-LOW" with priority 100 giving 10% off the order when total is at least 2000
    And both promotions are stackable
    And a cart with a single line totalling 2000
    When the cart is calculated
    Then promotion "P-HIGH" should be applied before "P-LOW"

  Scenario: Exclusive rule group fires at most one member
    Given a rule group "WELCOME" marked exclusive
    And promotions "WELCOME10" and "WELCOME15" both belong to group "WELCOME"
    And both would otherwise qualify
    And a cart with a single line totalling 5000
    When the cart is calculated
    Then exactly 1 promotion should have fired
    And it should be the higher-priority one

  Scenario: max_runs_per_order caps repeated application
    Given a promotion "BOGO-TEE" that for every 2 of "TEE-BLK-L" makes 1 free
    And promotion "BOGO-TEE" has max runs per order of 1
    And a cart containing 6 units of "TEE-BLK-L" at 900 each
    When the cart is calculated
    Then the discount total should be 900.00
    # Without the cap this would be 2700

  Scenario: A consumed unit is never consumed twice
    Given a promotion "BOGO-TEE" that for every 2 of "TEE-BLK-L" makes 1 free
    And a promotion "TEE50" that gives 50% off "TEE-BLK-L"
    And both promotions are stackable
    And a cart containing 2 units of "TEE-BLK-L" at 900 each
    When the cart is calculated
    Then the total consumed quantity for "TEE-BLK-L" should not exceed 2
    And the grand total should not be negative
    # THE central invariant of the consumed-entry model


Feature: Store, segment and schedule scoping

  Scenario: Promotion scoped to one store does not fire in another
    Given a promotion "MUMBAI15" scoped to store "mumbai-in" giving 15% off the order
    And a cart in store "flagship-in" with a single line totalling 5000
    When the cart is calculated
    Then no promotion should have fired

  Scenario: Segment-targeted promotion fires only for members
    Given a promotion "VIP20" targeting segment "VIP" giving 20% off the order
    And a customer "asha" who is not in segment "VIP"
    And a cart for "asha" with a single line totalling 5000
    When the cart is calculated
    Then no promotion should have fired

  Scenario Outline: Promotion schedule window
    Given a promotion "DIWALI" active from "2026-10-01" to "2026-10-20" giving 10% off the order
    And the current date is "<today>"
    And a cart with a single line totalling 5000
    When the cart is calculated
    Then promotion "DIWALI" should have fired <times> time(s)

    Examples:
      | today      | times |
      | 2026-09-30 | 0     |
      | 2026-10-01 | 1     |
      | 2026-10-20 | 1     |
      | 2026-10-21 | 0     |


Feature: Coupons

  # A coupon is an identity/eligibility object, never itself a discount.
  # It fires a promotion via the qualifying_coupons condition.

  Scenario: Valid coupon activates its promotion
    Given a promotion "COUPON20" giving 20% off the order, gated on coupon "WELCOME20"
    And a single-code coupon "WELCOME20" that is active
    And a cart with a single line totalling 2000
    When coupon code "WELCOME20" is applied
    And the cart is calculated
    Then the discount total should be 400.00
    And the cart should have 1 applied coupon row

  Scenario: Promotion does not fire without its coupon
    Given a promotion "COUPON20" giving 20% off the order, gated on coupon "WELCOME20"
    And a single-code coupon "WELCOME20" that is active
    And a cart with a single line totalling 2000
    When the cart is calculated
    Then no promotion should have fired

  Scenario Outline: Coupon validity rejections
    Given a single-code coupon "<code>" that is <state>
    And a cart with a single line totalling 2000
    When coupon code "<code>" is applied
    Then the application should be rejected with reason "<reason>"
    And the cart should have 0 applied coupon rows

    Examples:
      | code      | state                  | reason            |
      | EXPIRED10 | past its end date      | COUPON_EXPIRED    |
      | FUTURE10  | not yet started        | COUPON_NOT_ACTIVE |
      | DISABLED  | inactive               | COUPON_NOT_ACTIVE  |
      | NOSUCH    | non-existent           | COUPON_NOT_FOUND  |

  Scenario: Total redemption limit is enforced
    Given a single-code coupon "FIRST100" with a total redemption limit of 100
    And coupon "FIRST100" has already been redeemed 100 times
    When coupon code "FIRST100" is applied
    Then the application should be rejected with reason "COUPON_LIMIT_REACHED"

  Scenario: Per-customer redemption limit is enforced
    Given a single-code coupon "ONEPER" with a per-customer limit of 1
    And customer "asha" has already redeemed "ONEPER" once
    When customer "asha" applies coupon code "ONEPER"
    Then the application should be rejected with reason "COUPON_CUSTOMER_LIMIT_REACHED"

  Scenario: A different customer may still redeem it
    Given a single-code coupon "ONEPER" with a per-customer limit of 1
    And customer "asha" has already redeemed "ONEPER" once
    When customer "ravi" applies coupon code "ONEPER"
    Then the application should be accepted

  Scenario: Multi-code coupon verifies by signature without a database lookup
    Given a multi-code coupon "DIWALI" with 10000 generated codes
    When a structurally valid but unissued code "DIWALI-AAAA-BBBB-CCCC" is applied
    Then the application should be rejected with reason "COUPON_NOT_FOUND"
    And no database lookup should have been required to reject it

  Scenario: Redemption is written only at order placement
    Given a valid coupon "WELCOME20" applied to a cart
    When the cart is calculated
    Then no coupon redemption row should exist
    When the order is placed
    Then exactly 1 coupon redemption row should exist for "WELCOME20"

  Scenario: Order cancellation reverses the redemption
    Given an order placed with coupon "WELCOME20" redeemed
    When the order is cancelled
    Then no coupon redemption row should exist for "WELCOME20"
    And customer "asha" should be able to redeem "WELCOME20" again

  Scenario: An invalidated coupon is silently released on recalculation
    Given a valid coupon "MIN2000" requiring a cart total of at least 2000, applied to a cart totalling 2500
    When the cart contents are reduced to a total of 1500
    And the cart is calculated
    Then the cart should have 0 applied coupon rows
    And a cart modification notice should be returned to the caller

  Scenario: A promotion awards a coupon for future use
    Given a promotion "SPEND5000" that awards a "NEXT10" coupon when cart total is at least 5000
    And a cart with a single line totalling 5000
    When the cart is calculated
    And the order is placed
    Then a new "NEXT10" coupon code should be issued to customer "asha"
    And that code should not be redeemable on the same order


Feature: Cart mutation and re-evaluation

  Scenario: Adding an item brings a promotion into qualification
    Given a promotion "SAVE10" giving 10% off the order when total is at least 3000
    And a cart containing 1 unit of "KURTA-RED-M" at 1800
    And the cart has been calculated
    When 1 more unit of "KURTA-RED-M" is added
    And the cart is calculated
    Then promotion "SAVE10" should have fired once
    And the discount total should be 360.00

  Scenario: Removing an item withdraws a promotion cleanly
    Given a promotion "SAVE10" giving 10% off the order when total is at least 3000
    And a cart containing 2 units of "KURTA-RED-M" at 1800 each
    And the cart has been calculated
    When 1 unit of "KURTA-RED-M" is removed
    And the cart is calculated
    Then no promotion should have fired
    And the discount total should be 0.00
    And no orphaned promotion result should remain on the cart

  Scenario: Repeated calculation is idempotent
    Given a promotion "SAVE10" giving 10% off the order when total is at least 3000
    And a cart with a single line totalling 4000
    When the cart is calculated 3 times
    Then the discount total should be 400.00
    And promotion "SAVE10" should have fired once
    # Guards against discount accumulation on recalculation - a severe money bug


Feature: Versioning and audit

  Scenario: Results pin to the promotion version that produced them
    Given a promotion "SAVE10" at version 1 giving 10% off the order when total is at least 3000
    And an order was placed under version 1 with a discount of 400.00
    When promotion "SAVE10" is edited to give 25% off and published as version 2
    Then the historical order discount should still be 400.00
    And its promotion result should reference version 1

  Scenario: Consumed entries record the full audit trail
    Given a promotion "BOGO-TEE" that for every 2 of "TEE-BLK-L" makes 1 free
    And a cart containing 2 units of "TEE-BLK-L" at 900 each
    When the cart is calculated
    And the order is placed
    Then a consumed-entry row should record:
      | order entry | quantity | adjusted unit price |
      | TEE-BLK-L   | 2        | 450.00              |
    # This audit trail is what makes partial-return refund maths tractable (spike B4)


Feature: Refund interaction with promotions
  # Cross-references Wave-1 design spike B4. These are the money-leak scenarios.

  Scenario: Partial return withdraws a threshold benefit that no longer qualifies
    Given a promotion "SAVE500" giving 500 off the order when total is at least 3000
    And an order containing:
      | sku         | qty | unit price |
      | KURTA-RED-M | 1   | 1800       |
      | TEE-BLK-L   | 1   | 1400       |
    And the order total after discount was 2700.00
    When the customer returns 1 unit of "TEE-BLK-L"
    Then the retained lines should no longer qualify for "SAVE500"
    And the refund should be 900.00
    # NOT 1400 - the withdrawn 500 benefit is deducted from the refund,
    # never clawed back from the customer

  Scenario: Full return reverses coupon redemption
    Given an order placed with coupon "WELCOME20" redeemed
    When every line of the order is returned and QC passes
    Then no coupon redemption row should exist for "WELCOME20"
    And the customer should be able to redeem "WELCOME20" again

  Scenario: Partial return retains coupon redemption
    Given an order with 2 lines placed with coupon "WELCOME20" redeemed
    When only 1 line is returned and QC passes
    Then the coupon redemption row should still exist for "WELCOME20"

  Scenario: Delivery cost is refunded only on a full return
    Given an order with 2 lines and a delivery cost of 99.00
    When only 1 line is returned and QC passes
    Then the refund should not include the delivery cost
    When the remaining line is also returned and QC passes
    Then the delivery cost of 99.00 should be refunded


Feature: Guard rails
  # Defects that would be expensive to discover in production

  Scenario: A promotion can never drive the order total negative
    Given a promotion "FLAT5000" giving 5000 off the order with no threshold
    And a cart with a single line totalling 1200
    When the cart is calculated
    Then the grand total should be 0.00
    And the discount total should be 1200.00

  Scenario: A malformed condition tree fails safe
    Given a promotion "BROKEN" whose condition tree references an unknown definition code
    And a cart with a single line totalling 5000
    When the cart is calculated
    Then promotion "BROKEN" should not fire
    And the cart should still calculate successfully
    And an error should be logged identifying promotion "BROKEN"
    # A single bad promotion must never take down cart calculation for every shopper

  Scenario: Evaluation completes within the performance budget
    Given 200 active promotions for store "flagship-in"
    And a cart containing 20 lines
    When the cart is calculated
    Then evaluation should complete within the agreed cart-recalculation budget
    # Ties to the roadmap performance budget; the interpreter is the hot path
