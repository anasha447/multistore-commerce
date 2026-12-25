"use client";

// How to pay a UPI order (ADR-0021): on a computer a QR code to scan with the phone, on a phone only a button that opens
// the UPI app (a phone cannot scan its own screen). CSS picks one by the pointer, so neither flashes first. Both
// carry the store's UPI ID, the exact order total (the app cannot change it) and the order number as the note, so the
// page says little more than the order number. Staff confirm the payment; the order then shows "Paid".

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
        <div className="upi-side">
          <span className="upi-label">Order</span>
          <b className="upi-order">{orderNumber}</b>
          <p className="upi-note upi-on-computer">Scan with any UPI app to pay. The amount is filled in for you.</p>
          <p className="upi-note upi-on-phone">Opens your UPI app with the amount filled in for you.</p>
        </div>
      </div>

      <a className="btn btn-primary upi-app" href={link}>
        Pay with a UPI app
      </a>
    </section>
  );
}
