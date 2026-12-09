import { redirect } from "next/navigation";
import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { ServiceHead } from "@/components/service/OrderParts";
import { ProfileForm } from "@/components/account/ProfileForm";
import { getCurrentUser } from "@/lib/server/session";
import "@/components/service/service.css";

export const dynamic = "force-dynamic";
export const metadata = { title: "Your details", robots: { index: false, follow: false } };

export default async function ProfilePage() {
  const user = await getCurrentUser();
  if (!user) redirect("/login?next=/account/profile");
  if (user.roles.includes("ADMIN") || user.roles.includes("MANAGER")) redirect("/admin");

  const content = (
    <div className="sv sv-narrow">
      <ServiceHead kicker="My account" title="Your details" lede="The name we put on your orders and emails." />
      <section className="sv-card" aria-label="Your details">
        <ProfileForm user={user} />
      </section>
      <p className="sv-help">
        <Link href="/account">Back to my account</Link>
      </p>
    </div>
  );

  return (
    <>
      <div className="lg:hidden">
        <Shell>{content}</Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        {content}
        <DesktopFooter />
      </div>
    </>
  );
}
