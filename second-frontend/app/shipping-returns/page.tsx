import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { ServiceHead } from "@/components/service/OrderParts";
import "@/components/service/service.css";
import { pageMetadata } from "@/lib/seo";
import { REFUND_DAYS, RETURN_DAYS, RETURNS_EMAIL, SHIPPING_DAYS } from "@/lib/policy";

export const metadata = pageMetadata(
  "Shipping & returns",
  `Free shipping within ${SHIPPING_DAYS}. Returns within ${RETURN_DAYS} days of delivery: write to us with your order number and the reason.`,
  "/shipping-returns",
);

const subject = encodeURIComponent("Return request");

function ShippingReturns() {
  return (
    <div className="sv sv-narrow">
      <ServiceHead
        kicker="Shipping & returns"
        title="Out the door, and back if it's wrong."
        lede={`Free shipping within ${SHIPPING_DAYS}. ${RETURN_DAYS} days to send it back.`}
      />

      <div className="sv-prose">
        <h2>Shipping</h2>
        <ul>
          <li>
            <b>Free</b> on every order.
          </li>
          <li>
            <b>Ships within {SHIPPING_DAYS}</b> of your order. Some pieces are printed for you after you order; that
            time is already inside these days.
          </li>
          <li>
            <b>Tracking:</b> once it ships, the tracking number shows on <Link href="/orders">My orders</Link>. Ordered as
            a guest? Use <Link href="/track">Track an order</Link> with your order number and email.
          </li>
          <li>
            <b>Changed your mind before it ships?</b> Cancel it from the order&apos;s page. If you paid online, the money
            comes back within {REFUND_DAYS}.
          </li>
        </ul>

        <h2>Returns</h2>
        <ul>
          <li>
            <b>Within {RETURN_DAYS} days of delivery.</b> Unworn, unwashed, with its tags, in the box it came in.
          </li>
          <li>
            <b>How:</b> write to{" "}
            <a href={`mailto:${RETURNS_EMAIL}?subject=${subject}`}>{RETURNS_EMAIL}</a> with your order number and the
            reason for the return. We reply with the next steps.
          </li>
          <li>
            <b>Wrong size or a fault?</b> Say so in the mail, with a photo if something is damaged. We&apos;ll make it
            right.
          </li>
        </ul>

        <h2>Refunds</h2>
        <p>
          Within {REFUND_DAYS} of the return reaching us, to the way you paid. Paid cash on delivery? We ask where to
          send it when we reply.
        </p>

        <h2>Still a question?</h2>
        <p>
          Use the <Link href="/contact">contact form</Link>. Real riders read every message.
        </p>
      </div>
    </div>
  );
}

export default function ShippingReturnsPage() {
  return (
    <>
      <div className="lg:hidden">
        <Shell>
          <ShippingReturns />
        </Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <ShippingReturns />
        <DesktopFooter />
      </div>
    </>
  );
}
