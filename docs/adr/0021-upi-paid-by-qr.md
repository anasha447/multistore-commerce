# ADR-0021: Adventure Dose takes UPI to its own UPI ID, and staff confirm it

Status: accepted, 7 December 2026.

## Context

Adventure Dose wants customers to pay before an order ships, and has no payment gateway: no Razorpay, Cashfree or
PhonePe account. It has a Google Pay for Business account, which gives it a UPI ID, and any UPI app (Google Pay,
PhonePe, Paytm, a bank's app) can pay a UPI ID.

What exists for a merchant without a gateway:

- Google's web route for Google Pay India (the browser's Payment Request API with `https://tez.google.com/pay`) works
  only on a phone with the Google Pay app, and its answer in the browser is not proof: Google says to check the
  transaction with the merchant's PSP bank, and a Google Pay for Business account has no API for that.
- A UPI link (NPCI's UPI linking specification), `upi://pay?pa=…&pn=…&am=…&cu=INR&tn=…&tr=…`, opens any UPI app
  with everything filled in. Shown as a QR code it can be scanned from a computer screen. NPCI's rule: the amount is
  editable only when the link has no `am`, or has a minimum amount `mam`. A link with `am` and no `mam` fixes it.
- Nothing tells the store that the money arrived. Only the Google Pay Business app shows it.

The Google Business Profile API was also read: it manages the Maps and Search listing and has nothing for payments.

## Decision

1. **A new payment method, `UPI`.** `PaymentMethod` gains `UPI` (a contract change, CONTRACT-DTOS). It is offered
   only where `store.payments.upi` (`UPI_PAYMENTS`) is on, and the app refuses to start with it on in any store but
   `adventure`: Matessa's frozen storefront cannot show a QR code.
2. **The order waits, like cash on delivery.** A UPI order is placed PENDING with payment PENDING, its stock and
   coupon taken, and `hold_expires_at` set to now plus `store.payments.upi-hold` (`UPI_HOLD`, 24 hours).
3. **The storefront owns how to pay.** The adventure storefront builds the link from its own settings (`UPI_ID`,
   `UPI_PAYEE_NAME`, read on the server at request time) and the order: `am` is the order total from the backend,
   `cu` is INR, `tn` (the note) is the order number, `tr` (the reference) is the order number without the dash. It
   never sends `mam`. The confirmation, order and track pages show it as a QR code (drawn in the page, no outside
   script) and as a "Pay with a UPI app" button. The backend never knows the UPI ID: it does not need it, and one
   owner means one place to change it. Checkout offers UPI only when the backend lists it **and** the storefront has a
   UPI ID.
4. **Staff confirm the payment.** Staff find the payment in the Google Pay Business app by the order number and the
   amount, then open the order in the console and press "Payment received", which is the existing PENDING to PAID
   move: the payment becomes COMPLETED and a Qikink order goes out, as Prepaid (ADR-0020). In the orders list a
   pending order links to its page instead of moving in one click, so a UPI order is never moved without its amount
   in view.
5. **An unpaid order lets go.** Every five minutes a job cancels PENDING orders whose hold has passed, one
   transaction each, through the normal cancel: stock and coupon go back, history and the cancellation mail follow,
   and the mail says the payment did not arrive and to reply if it was made. Cash on delivery has no hold and is never
   touched by it.
6. **Mails.** The order mail of a UPI order says to pay the exact amount from the order page within the hold, with the
   order number in the note. The staff alert address gets the order number and the amount to look for.

## Consequences

- No fee and no account anywhere else, but a person checks every payment. A payment that arrives after the hold
  (or with a wrong amount, or without the order number) is sorted out by staff by hand, and refunds are made from the
  Google Pay app; the site moves no money.
- Staff must check the app at least twice a day, or a late payer's order is cancelled by the job.
- Some UPI apps refuse a payment link opened from a browser for some payees; the QR code is always shown beside the
  button for that reason. The first real payment (₹1) proves the owner's UPI ID with Google Pay.
- A gateway later (Razorpay, CHECKOUT-AND-ORDERS section 8) can replace the staff step with a webhook; the method, the
  hold and the pages stay.

## Amendment, 25 December 2026: no QR code on a phone (#314)

The owner decided that a phone shows only the button that opens a UPI app: a phone cannot scan its own screen. A
computer shows only the QR code. The page picks by the pointer (`hover: none` and `pointer: coarse`), in CSS. This
gives up the code as a second way on a phone when an app refuses a link opened from a browser; if shoppers report
that, the next step is showing the UPI ID with a copy button.
