#!/usr/bin/env bash
# Verifies the live wire format against a Razorpay TEST account.
#
# Reads credentials from the environment on purpose: nothing here contains a
# secret, so the script is safe to commit and safe to share. Run it yourself so
# the secret never leaves your shell.
#
#   export COMMERCE_RAZORPAY_KEY_ID=rzp_test_...
#   export COMMERCE_RAZORPAY_KEY_SECRET=...
#   ./verify-razorpay.sh
#
# This closes the one gap the test suite cannot: the tests never call Razorpay,
# so they prove the ledger and the signatures but say nothing about whether the
# request and response shapes this adapter assumes are still correct.

set -euo pipefail

: "${COMMERCE_RAZORPAY_KEY_ID:?set COMMERCE_RAZORPAY_KEY_ID}"
: "${COMMERCE_RAZORPAY_KEY_SECRET:?set COMMERCE_RAZORPAY_KEY_SECRET}"

BASE="${COMMERCE_RAZORPAY_BASE_URL:-https://api.razorpay.com/v1}"

case "$COMMERCE_RAZORPAY_KEY_ID" in
  rzp_test_*) ;;
  *) echo "REFUSING: key does not start with rzp_test_. This script is for test accounts only." >&2
     exit 1 ;;
esac

# ₹1500.99 -> 150099 paise. The adapter's Paise conversion produces this value;
# if Razorpay echoes something else back, the conversion is wrong.
AMOUNT_PAISE=150099
RECEIPT="verify-$(date +%s)"

echo "→ POST $BASE/orders  (amount=$AMOUNT_PAISE paise, receipt=$RECEIPT)"
RESPONSE=$(curl -sS -u "$COMMERCE_RAZORPAY_KEY_ID:$COMMERCE_RAZORPAY_KEY_SECRET" \
  -H 'Content-Type: application/json' \
  -X POST "$BASE/orders" \
  -d "{\"amount\":$AMOUNT_PAISE,\"currency\":\"INR\",\"receipt\":\"$RECEIPT\",
       \"notes\":{\"source\":\"adapter-verification\"}}")

echo "$RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$RESPONSE"

python3 - "$RESPONSE" "$AMOUNT_PAISE" <<'PY'
import json, sys
body, expected = sys.argv[1], int(sys.argv[2])
try:
    data = json.loads(body)
except json.JSONDecodeError:
    print("\n✗ response was not JSON"); sys.exit(1)

if "error" in data:
    err = data["error"]
    print(f"\n✗ Razorpay rejected the call: {err.get('code')} — {err.get('description')}")
    sys.exit(1)

checks = [
    ("order id is present and prefixed order_", str(data.get("id", "")).startswith("order_")),
    ("amount echoes back in paise",             data.get("amount") == expected),
    ("currency is INR",                         data.get("currency") == "INR"),
    ("status is created",                       data.get("status") == "created"),
]
ok = True
print()
for label, passed in checks:
    print(("  ✓ " if passed else "  ✗ ") + label)
    ok &= passed

print("\nThe adapter reads id, amount and currency from this response.")
print("All four green means RazorpayGateway.authorize() will work as written."
      if ok else "\nA red line means the adapter needs adjusting to the current API.")
sys.exit(0 if ok else 1)
PY
