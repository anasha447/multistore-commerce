import { Shell } from "@/components/layout/Shell";
import { Marquee } from "@/components/layout/Marquee";
import { HeroExperience } from "@/components/hero/HeroExperience";
import { FlightLog } from "@/components/flight/FlightLog";
import { NoRiskNoStory } from "@/components/home/NoRiskNoStory";
import { Reveal } from "@/components/Reveal";
import { HomeLoader } from "@/components/layout/HomeLoader";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { getGearCategories, getGearPage } from "@/lib/server/catalog";
import { CategoryGrid } from "@/components/home/CategoryGrid";
import { JsonLd } from "@/components/JsonLd";
import { siteUrl } from "@/lib/server/siteUrl";

export const metadata = { alternates: { canonical: "/" } };

// Storefront data is fetched per request from the backend (falls back to design
// stubs when the API is unavailable), so render this route dynamically.
export const dynamic = "force-dynamic";

export default async function Home() {
  // the gear grid opens on the first category in staff's order, eight tiles a page
  const categories = await getGearCategories();
  const initial = categories[0] ? await getGearPage({ categoryId: categories[0].id, size: 8 }) : null;
  const base = await siteUrl();

  return (
    <>
      <HomeLoader />
      <JsonLd
        data={{
          "@context": "https://schema.org",
          "@type": "Organization",
          name: "Adventure Dose",
          url: base.toString(),
          logo: new URL("/icon.png", base).toString(),
          slogan: "Chasing altitude. Covering miles.",
        }}
      />
      {/* Mobile composition (< lg): 430px shell, the hero from the very top (only a floating menu button) */}
      <div className="lg:hidden">
        <Shell heroTop>
          <HeroExperience />
          <NoRiskNoStory />
          <FlightLog />
          <CategoryGrid categories={categories} initial={initial} />
          <Marquee />
        </Shell>
      </div>

      {/* Desktop composition (≥ lg): wide hero from the very top (the nav arrives when it ends), filterable grid */}
      <div className="dk hidden lg:block">
        <DesktopHeader afterHero />
        <HeroExperience />
        <NoRiskNoStory />
        <FlightLog />
        <CategoryGrid categories={categories} initial={initial} />
        <Marquee />
        <DesktopFooter />
      </div>

      <Reveal />
    </>
  );
}
