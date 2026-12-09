// The store's UPI payee, read on the server at request time (ADR-0021): UPI_ID and UPI_PAYEE_NAME. Null when UPI_ID is
// missing or malformed, and then the checkout does not offer UPI. Server-only; the ID is public (it is in every QR code).
import { UPI_ID, type UpiPayee } from "@/lib/upi";

export function upiPayee(): UpiPayee | null {
  const id = process.env.UPI_ID?.trim();
  if (!id) return null;
  if (!UPI_ID.test(id)) {
    console.warn("UPI_ID is not a UPI ID: UPI is not offered");
    return null;
  }
  const name = process.env.UPI_PAYEE_NAME?.trim() || "Adventure Dose";
  return { id, name: name.slice(0, 50) };
}
