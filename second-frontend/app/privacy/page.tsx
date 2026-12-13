import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { ServiceHead } from "@/components/service/OrderParts";
import "@/components/service/service.css";
import { pageMetadata } from "@/lib/seo";

// What the shop keeps about a shopper and why, in plain words. It describes what this storefront really does:
// sign-in cookies, the cart in the browser, orders, messages and the newsletter; no ad or tracking scripts.
export const metadata = pageMetadata("Privacy", "What Adventure Dose keeps about you, why, who else sees it and how long, in plain words.", "/privacy");

const EMAIL = "ride@adventuredose.com";
const UPDATED = "5 December 2026";

function Privacy() {
  return (
    <div className="sv sv-narrow">
      <ServiceHead kicker="Privacy" title="Your data, plainly." lede={`What we keep about you, why, and how to have it changed or removed. Last updated ${UPDATED}.`} />

      <div className="sv-prose">
        <h2>What we keep</h2>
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

        <h2>Why we keep it</h2>
        <p>
          To deliver your order, let you see and track it, answer your messages, and send the newsletter you asked
          for. Nothing else. We don&apos;t sell or rent your data to anyone.
        </p>

        <h2>Who else sees it</h2>
        <p>
          Only the people who help us get your order to you: the courier gets your name, address and phone number.
          When online payment is offered, the payment provider handles your card or UPI details; they never reach
          us.
        </p>

        <h2>Cookies and your browser</h2>
        <p>
          We use two cookies to keep you signed in, and nothing that follows you around the web: no ad trackers,
          no third-party analytics. Your browser also remembers your cart before you sign in, your light or dark
          choice and whether you closed the newsletter box. That stays on your device.
        </p>

        <h2>How long we keep it</h2>
        <p>
          Your account stays until you ask us to remove it. Orders are kept as a record of the sale, which we need
          for our accounts and for returns.
        </p>

        <h2>Your choices</h2>
        <p>
          You can ask to see, correct or delete what we hold about you, and unsubscribe from the newsletter at any
          time. Write to <a href={`mailto:${EMAIL}`}>{EMAIL}</a> or use the <Link href="/contact">contact form</Link>{" "}
          and we&apos;ll sort it out.
        </p>

        <h2>Changes</h2>
        <p>If this page changes, the date at the top changes with it.</p>
      </div>
    </div>
  );
}

export default function PrivacyPage() {
  return (
    <>
      <div className="lg:hidden">
        <Shell>
          <Privacy />
        </Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <Privacy />
        <DesktopFooter />
      </div>
    </>
  );
}
