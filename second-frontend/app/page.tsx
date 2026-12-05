import { Shell } from "@/components/layout/Shell";
import { Marquee } from "@/components/layout/Marquee";
import { HeroExperience } from "@/components/hero/HeroExperience";
import { FlightLog } from "@/components/flight/FlightLog";
import { StoryBand } from "@/components/home/StoryBand";
import { AssuranceStrip } from "@/components/home/AssuranceStrip";
import { Reveal } from "@/components/Reveal";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { DesktopStory } from "@/components/home/DesktopStory";
import { newsTicker } from "@/lib/stubs/home-desktop";
import { getGearCategories, getGearPage } from "@/lib/server/catalog";
import { CategoryGrid } from "@/components/home/CategoryGrid";

// Storefront data is fetched per request from the backend (falls back to design
// stubs when the API is unavailable), so render this route dynamically.
export const dynamic = "force-dynamic";

export default async function Home() {
  // the gear grid opens on the first category in staff's order, eight tiles a page
  const categories = await getGearCategories();
  const initial = categories[0] ? await getGearPage({ categoryId: categories[0].id, size: 8 }) : null;

  return (
    <>
      {/* Mobile composition (< lg): 430px shell, the hero from the very top (only a floating menu button), no tab bar */}
      <div className="lg:hidden">
        <Shell tabBar={false} heroTop>
          <HeroExperience />
          <FlightLog />
          <CategoryGrid categories={categories} initial={initial} />
          <Marquee />
          <StoryBand />
          <AssuranceStrip />
        </Shell>
      </div>

      {/* Desktop composition (≥ lg): wide hero from the very top (the nav arrives when it ends), filterable grid */}
      <div className="dk hidden lg:block">
        <DesktopHeader afterHero />
        <HeroExperience />
        <FlightLog />
        <CategoryGrid categories={categories} initial={initial} />
        <Marquee items={newsTicker} label="Store news" />
        <DesktopStory />
        <DesktopFooter />
      </div>

      <Reveal />
    </>
  );
}
