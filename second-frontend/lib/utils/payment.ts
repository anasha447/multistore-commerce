// How the shopper and staff see a payment method and status.
import type { OrderResponse } from "@/lib/api";

const METHOD: Record<string, string> = { COD: "Cash on delivery", UPI: "UPI", ONLINE: "Online", CARD: "Card", PAYPAL: "PayPal" };

export function paymentMethodLabel(method: string): string {
  return METHOD[method] ?? method.charAt(0) + method.slice(1).toLowerCase();
}

/** A UPI order nobody has confirmed paid yet, and still open: it shows how to pay (ADR-0021). */
export function awaitsUpi(order: Pick<OrderResponse, "paymentMethod" | "paymentStatus" | "status">): boolean {
  return order.paymentMethod === "UPI" && order.paymentStatus === "PENDING" && order.status === "PENDING";
}
