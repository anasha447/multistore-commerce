// A UPI payment link as NPCI's UPI linking specification describes it (ADR-0021). Every UPI app opens it with the
// payee, the amount and the note filled in. With `am` and no `mam` the amount cannot be changed, so the link never
// carries `mam`. The amount is the order total from the server: this file never works money out.

export interface UpiPayee {
  /** The store's UPI ID, e.g. name@okbizaxis. */
  id: string;
  /** The name the UPI app shows. */
  name: string;
}

/** A UPI ID: a handle, @, and the bank's code. */
export const UPI_ID = /^[a-zA-Z0-9._-]{2,256}@[a-zA-Z][a-zA-Z0-9]{1,63}$/;

/** Rupees with paise, as `am` wants them: 1599 → "1599.00". */
export function upiAmount(total: number): string {
  return (Math.round(total * 100) / 100).toFixed(2);
}

export function upiLink(payee: UpiPayee, total: number, orderNumber: string): string {
  const params = [
    ["pa", payee.id],
    ["pn", payee.name],
    ["am", upiAmount(total)],
    ["cu", "INR"],
    // the note the store sees beside the payment, and the reference (letters and digits only)
    ["tn", orderNumber],
    ["tr", orderNumber.replace(/[^A-Za-z0-9]/g, "")],
  ];
  // "@" stays as it is: not every UPI app decodes %40 in a UPI ID
  return "upi://pay?" + params.map(([k, v]) => `${k}=${encodeURIComponent(v).replace(/%40/g, "@")}`).join("&");
}
