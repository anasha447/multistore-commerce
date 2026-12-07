"use client";

// How to pay a UPI order (ADR-0021): a QR code to scan from any UPI app and, on a phone, a button that opens one. Both
// carry the store's UPI ID, the exact order total (the app cannot change it) and the order number as the note. Nothing
// here says the payment arrived: staff check it, and the order shows "Paid" once they have.

import { useId, useMemo } from "react";
import QRCode from "qrcode";
import { upiLink, type UpiPayee } from "@/lib/upi";
import { formatMoney } from "@/lib/utils/money";
import "./upi.css";

/** The QR code as one SVG path, dark on white with the quiet zone the standard asks for, so every camera reads it. */
function QrCode({ text, label }: { text: string; label: string }) {
  const { size, path } = useMemo(() => {
    const { modules } = QRCode.create(text, { errorCorrectionLevel: "M" });
    let d = "";
    for (let row = 0; row < modules.size; row++) {
      for (let col = 0; col < modules.size; col++) {
        if (modules.get(row, col)) d += `M${col + 4} ${row + 4}h1v1h-1z`;
      }
    }
    return { size: modules.size + 8, path: d };
  }, [text]);
  return (
    <svg className="upi-qr" viewBox={`0 0 ${size} ${size}`} role="img" aria-label={label} shapeRendering="crispEdges">
      <rect width={size} height={size} fill="#fff" />
      <path d={path} fill="#000" />
    </svg>
  );
}

export function UpiPay({ payee, total, orderNumber }: { payee: UpiPayee; total: number; orderNumber: string }) {
  const link = upiLink(payee, total, orderNumber);
  const amount = formatMoney(total);
  const titleId = useId();
  return (
    <section className="upi" aria-labelledby={titleId}>
      <div className="upi-head">
        <h2 id={titleId}>Pay by UPI</h2>
        <span className="upi-amount">{amount}</span>
      </div>

      <div className="upi-body">
        <QrCode text={link} label={`UPI QR code: pay ${amount} to ${payee.name}`} />
        <ol className="upi-steps">
          <li>Scan the code with Google Pay, PhonePe, Paytm or any UPI app.</li>
          <li>
            The amount is filled in for you: check it reads <b>{amount}</b>.
          </li>
          <li>
            Keep <b className="mono">{orderNumber}</b> in the note, then pay.
          </li>
        </ol>
      </div>

      <a className="btn btn-primary upi-app" href={link}>
        Pay with a UPI app
      </a>

      <dl className="upi-to">
        <div>
          <dt>Paying</dt>
          <dd>{payee.name}</dd>
        </div>
        <div>
          <dt>UPI ID</dt>
          <dd className="mono">{payee.id}</dd>
        </div>
      </dl>

      <p className="upi-note">
        We check every payment ourselves and then send your order; it shows as paid here once we have. Please pay within 24 hours
        of ordering: an unpaid order is cancelled and its gear goes back on the shelf.
      </p>
    </section>
  );
}
