import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { ServiceHead } from "@/components/service/OrderParts";
import { SectionJump } from "@/components/policy/SectionJump";
import "@/components/service/service.css";
import "@/components/policy/policy.css";
import { pageMetadata } from "@/lib/seo";
import { REFUND_DAYS, RETURN_DAYS, RETURNS_EMAIL, SHIPPING_DAYS } from "@/lib/policy";

// The shop's fine print on one page: shipping, returns, refunds and privacy, in plain words. The privacy part
// describes what this storefront really does: sign-in cookies, the cart in the browser, orders, messages and the
// newsletter; no ad or tracking scripts. Each part is reachable as /privacy#shipping, #returns, #refunds, #privacy.
export const metadata = pageMetadata(
  "Shipping, returns & privacy",
  `Free shipping within ${SHIPPING_DAYS}, returns within ${RETURN_DAYS} days, and what Adventure Dose keeps about you, in plain words.`,
  "/privacy",
);

const EMAIL = "ride@adventuredose.com";
const UPDATED = "14 December 2026";
const returnMail = `mailto:${RETURNS_EMAIL}?subject=${encodeURIComponent("Return request")}`;

const PARTS = [
  { id: "shipping", label: "Shipping" },
  { id: "returns", label: "Returns" },
  { id: "refunds", label: "Refunds" },
  { id: "privacy", label: "Privacy" },
] as const;

function Part({ id, n, title, children }: { id: string; n: number; title: string; children: React.ReactNode }) {
  return (
    <section className="pol-part" data-section={id}>
      <span className="pol-index">{String(n).padStart(2, "0")} — {PARTS[n - 1].label}</span>
      <h2 className="pol-title">{title}</h2>
      <div className="sv-prose">{children}</div>
    </section>
  );
}

function Policies() {
  return (
    <div className="sv sv-narrow">
      <ServiceHead
        kicker="The fine print"
        title="Shipping, returns & privacy."
        lede={`How your gear gets to you, how to send it back, and what we keep about you. Plain words, no surprises. Last updated ${UPDATED}.`}
      />

      <ul className="pol-glance" aria-label="At a glance">
        <li>
          <b>Free</b>
          <span>shipping on every order</span>
        </li>
        <li>
          <b>{SHIPPING_DAYS}</b>
          <span>to ship your order</span>
        </li>
        <li>
          <b>{RETURN_DAYS} days</b>
          <span>to send it back</span>
        </li>
      </ul>

      <nav className="pol-jump" aria-label="On this page">
        {PARTS.map((p) => (
          <a key={p.id} href={`#${p.id}`}>
            {p.label}
          </a>
        ))}
      </nav>

      <Part id="shipping" n={1} title="Out the door">
        <ul>
          <li>
            <b>Free</b> on every order.
          </li>
          <li>
            <b>Ships within {SHIPPING_DAYS}</b> of your order. Some pieces are printed for you after you order; that
            time is already inside these days.
          </li>
          <li>
            <b>Tracking:</b> once it ships, the tracking number shows on <Link href="/orders">My orders</Link>. Ordered
            as a guest? Use <Link href="/track">Track an order</Link> with your order number and email.
          </li>
          <li>
            <b>Changed your mind before it ships?</b> Cancel it from the order&apos;s page.
          </li>
        </ul>
      </Part>

      <Part id="returns" n={2} title="Back if it's wrong">
        <p>
          You have <b>{RETURN_DAYS} days from delivery</b>. The piece should be unworn, unwashed, with its tags, in the
          box it came in.
        </p>
        <ol className="pol-steps">
          <li>
            <b>Write to us</b> at <a href={returnMail}>{RETURNS_EMAIL}</a>.
          </li>
          <li>
            <b>Tell us</b> your order number and the reason. Wrong size or a fault? Add a photo if something is damaged.
          </li>
          <li>
            <b>We reply</b> with the next steps.
          </li>
        </ol>
        <a className="pol-cta" href={returnMail}>
          Email us about a return
        </a>
      </Part>

      <Part id="refunds" n={3} title="Your money back">
        <p>
          Within {REFUND_DAYS} of the return reaching us, to the way you paid. Cancelled an order paid online before
          it shipped? Same time. Paid cash on delivery? We ask where to send it when we reply.
        </p>
      </Part>

      <Part id="privacy" n={4} title="Your data, plainly">
        <h3>What we keep</h3>
        <ul>
          <li>
            <b>Your account:</b> your name and email. Your password is stored only as a one-way hash, so nobody here
            can read it.
          </li>
          <li>
            <b>Your orders:</b> what you bought, the delivery address and phone number you gave, and how you paid.
          </li>
          <li>
            <b>Messages you send us</b> through the contact form, with the email to reply to.
          </li>
          <li>
            <b>The newsletter:</b> your email, only if you sign up.
          </li>
        </ul>

        <h3>Why we keep it</h3>
        <p>
          To deliver your order, let you see and track it, answer your messages, and send the newsletter you asked
          for. Nothing else. We don&apos;t sell or rent your data to anyone.
        </p>

        <h3>Who else sees it</h3>
        <p>
          Only the people who help us get your order to you: the courier and our print partner get your name, address
          and phone number. When online payment is offered, the payment provider handles your card or UPI details;
          they never reach us.
        </p>

        <h3>Cookies and your browser</h3>
        <p>
          We use two cookies to keep you signed in, and nothing that follows you around the web: no ad trackers, no
          third-party analytics. Your browser also remembers your cart before you sign in, your light or dark choice
          and whether you closed the newsletter box. That stays on your device.
        </p>

        <h3>How long we keep it</h3>
        <p>
          Your account stays until you ask us to remove it. Orders are kept as a record of the sale, which we need for
          our accounts and for returns.
        </p>

        <h3>Your choices</h3>
        <p>
          You can ask to see, correct or delete what we hold about you, and unsubscribe from the newsletter at any
          time. Write to <a href={`mailto:${EMAIL}`}>{EMAIL}</a> or use the <Link href="/contact">contact form</Link>{" "}
          and we&apos;ll sort it out.
        </p>
      </Part>

      <p className="pol-foot">
        Still a question? Use the <Link href="/contact">contact form</Link>. Real riders read every message. If this
        page changes, the date at the top changes with it.
      </p>
    </div>
  );
}

export default function PrivacyPage() {
  return (
    <>
      <SectionJump />
      <div className="lg:hidden">
        <Shell>
          <Policies />
        </Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <Policies />
        <DesktopFooter />
      </div>
    </>
  );
}
