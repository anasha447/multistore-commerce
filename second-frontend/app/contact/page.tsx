import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { ContactForm } from "@/components/contact/ContactForm";
import { ServiceHead } from "@/components/service/OrderParts";
import "@/components/service/service.css";
import { pageMetadata } from "@/lib/seo";
import { REFUND_DAYS, RETURN_DAYS, RETURNS_EMAIL, SHIPPING_DAYS } from "@/lib/policy";

export const metadata = pageMetadata("Contact", "Talk to Adventure Dose about an order, sizing or a return. Real riders read every message.", "/contact");

const EMAIL = "ride@adventuredose.com";

// Answers we can stand behind: nothing here promises what the shop does not do.
const faqs: { group: string; items: [string, string][] }[] = [
  {
    group: "Orders & shipping",
    items: [
      ["Where is my order?", "Open My orders and choose the order: you'll see where it is, and its tracking number as soon as it ships. Ordered as a guest? Use Track an order with your order number and email."],
      ["How long does shipping take?", `Shipping is free, and every order ships within ${SHIPPING_DAYS}.`],
      ["Can I cancel an order?", `Yes, any time before it ships: from the order's page, or from Track an order with the order number and your email. If you paid online, we refund it within ${REFUND_DAYS}. Once it has shipped, it can be returned instead.`],
    ],
  },
  {
    group: "Returns & refunds",
    items: [
      ["What's the return window?", `${RETURN_DAYS} days from delivery. Write to ${RETURNS_EMAIL} with your order number and the reason, and we'll reply with the next steps.`],
      ["When do I get my refund?", `Within ${REFUND_DAYS} of the return reaching us, to the way you paid.`],
    ],
  },
  {
    group: "Sizing",
    items: [
      ["How do I find my helmet size?", "Measure around your head just above the eyebrows. Between two sizes? Go for the smaller one: liners break in. Still unsure? Send us your measurement and we'll help."],
    ],
  },
];

const Arrow = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="m9 6 6 6-6 6" />
  </svg>
);

function Contact({ at }: { at: "m" | "d" }) {
  return (
    <div className="sv">
      <ServiceHead kicker="Contact" title="Talk to us." lede="Real riders read every message. We reply within 24 hours." />

      <div className="sv-grid">
        <section className="sv-card" aria-labelledby={`contact-form-title-${at}`}>
          <h2 id={`contact-form-title-${at}`} className="sv-h2">
            Send a message
          </h2>
          <ContactForm />
        </section>

        <div className="sv-aside">
          <section className="sv-card" aria-labelledby={`contact-orders-title-${at}`}>
            <h2 id={`contact-orders-title-${at}`} className="sv-h2">
              Already ordered?
            </h2>
            <ul className="sv-links">
              <li>
                <Link href="/orders">
                  <span className="sv-link-text">
                    <span className="sv-link-title">My orders</span>
                    <span className="sv-link-sub">Status, tracking and cancelling</span>
                  </span>
                  <Arrow />
                </Link>
              </li>
              <li>
                <Link href="/track">
                  <span className="sv-link-text">
                    <span className="sv-link-title">Track an order</span>
                    <span className="sv-link-sub">With your order number, no account needed</span>
                  </span>
                  <Arrow />
                </Link>
              </li>
            </ul>
          </section>
          <section className="sv-card" aria-labelledby={`contact-email-title-${at}`}>
            <h2 id={`contact-email-title-${at}`} className="sv-h2">
              Or email us
            </h2>
            <ul className="sv-links">
              <li>
                <a href={`mailto:${EMAIL}`}>
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <path d="M3 5h18v14H3z" />
                    <path d="m3 7 9 6 9-6" />
                  </svg>
                  <span className="sv-link-text">
                    <span className="sv-link-title">{EMAIL}</span>
                    <span className="sv-link-sub">Reply within 24 hours</span>
                  </span>
                </a>
              </li>
            </ul>
          </section>
        </div>
      </div>

      <section className="sv-faq" aria-labelledby={`faq-title-${at}`}>
        <span className="sv-kicker">FAQ</span>
        <h2 id={`faq-title-${at}`} className="sv-title" style={{ fontSize: "clamp(26px, 3.4vw, 40px)", marginBottom: 24 }}>
          Quick answers
        </h2>
        <div className="sv-faq-groups">
          {faqs.map((g) => (
            <div className="sv-faq-group" key={g.group}>
              <h3>{g.group}</h3>
              <div className="sv-faq-list">
                {g.items.map(([q, a]) => (
                  <details key={q}>
                    <summary>{q}</summary>
                    <p>{a}</p>
                  </details>
                ))}
              </div>
            </div>
          ))}
        </div>
        <p className="sv-faq-more">
          The full rules are on <Link href="/shipping-returns">Shipping &amp; returns</Link>.
        </p>
      </section>
    </div>
  );
}

export default function ContactPage() {
  return (
    <>
      <div className="lg:hidden">
        <Shell>
          <Contact at="m" />
        </Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <Contact at="d" />
        <DesktopFooter />
      </div>
    </>
  );
}
