// What a cancelled order means for the shopper's money: paid online, it comes back within 5–7 business days; cash on
// delivery (or never paid), nothing to wait for. Shown on the order page and the track page.
import type { OrderResponse } from "@/lib/api";
import { formatMoney } from "@/lib/utils/money";

export function CancelledNotice({ order }: { order: Pick<OrderResponse, "status" | "paymentStatus" | "total"> }) {
  if (order.status !== "CANCELLED") return null;
  return (
    <div role="status" className="mt-8 rounded-[22px] border-l-4 border-orange bg-white p-6 shadow-lg">
      <p className="font-heading text-xl font-bold text-darkgreen">Your order has been cancelled.</p>
      {order.paymentStatus === "REFUNDED" && (
        <p className="mt-2 font-body text-gray-600">
          You paid {formatMoney(order.total)} online, so we will refund it to the way you paid within 5–7 business days.
        </p>
      )}
    </div>
  );
}
