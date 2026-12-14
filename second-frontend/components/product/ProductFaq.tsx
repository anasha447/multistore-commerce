// Questions on every product page (issue #253): tap one to open its answer. The promises come from lib/policy, the
// same ones the Shipping & returns page and the contact page state.

import Link from "next/link";
import { REFUND_DAYS, RETURN_DAYS, RETURNS_EMAIL, SHIPPING_DAYS } from "@/lib/policy";

// On a phone it follows the description; on desktop (`wide`) it is its own band under the product, heading on the
// left and the questions on the right, like "More from" below it.
export function ProductFaq({ hasSizeGuide, id, wide = false }: { hasSizeGuide: boolean; id: string; wide?: boolean }) {
  const items: [string, React.ReactNode][] = [
    [
      "When will it ship?",
      <>Shipping is free, and your order ships within {SHIPPING_DAYS}. Pieces printed for you are made inside those days.</>,
    ],
    [
      "How do I choose my size?",
      hasSizeGuide ? (
        <>Open the Size guide next to the sizes and measure yourself against it. Between two sizes? <Link href="/contact">Send us your measurement</Link> and we&apos;ll help.</>
      ) : (
        <><Link href="/contact">Send us your measurement</Link> and we&apos;ll tell you which size fits.</>
      ),
    ],
    [
      "Can I return it?",
      <>
        Yes, within {RETURN_DAYS} days of delivery. Write to <a href={`mailto:${RETURNS_EMAIL}`}>{RETURNS_EMAIL}</a>{" "}
        with your order number and the reason, and we reply with the next steps. The refund comes within {REFUND_DAYS}{" "}
        of the return reaching us.
      </>,
    ],
    [
      "Can I cancel my order?",
      <>Yes, any time before it ships, from the order&apos;s page or from <Link href="/track">Track an order</Link>.</>,
    ],
  ];

  const list = (
    <div className="pdp-faq-list">
      {items.map(([q, a]) => (
        <details key={q}>
          <summary>{q}</summary>
          <p>{a}</p>
        </details>
      ))}
    </div>
  );
  const more = (
    <p className="pdp-faq-more">
      More on <Link href="/privacy#shipping">Shipping &amp; returns</Link>
    </p>
  );

  if (wide) {
    return (
      <section className="pdp-faq pdp-faq-wide" aria-labelledby={id}>
        <div className="pdp-faq-side">
          <h2 id={id} className="pdp-more-title">
            Good to <em>know</em>
          </h2>
          <p className="pdp-faq-intro">Shipping, sizes, returns and cancelling, answered before you ask.</p>
          {more}
        </div>
        {list}
      </section>
    );
  }
  return (
    <section className="pdp-faq" aria-labelledby={id}>
      <h2 id={id} className="pdp-label">
        Questions
      </h2>
      {list}
      {more}
    </section>
  );
}
