import { Shell } from "@/components/layout/Shell";
import { Marquee } from "@/components/layout/Marquee";
import { HeroExperience } from "@/components/hero/HeroExperience";
import { FlightLog } from "@/components/flight/FlightLog";
import { HelmetDrop } from "@/components/home/HelmetDrop";
import { StoryBand } from "@/components/home/StoryBand";
import { AssuranceStrip } from "@/components/home/AssuranceStrip";
import { Reveal } from "@/components/Reveal";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { DesktopStory } from "@/components/home/DesktopStory";
import { newsTicker } from "@/lib/stubs/home-desktop";
import { getGearShelves } from "@/lib/server/catalog";
import { GearShelves } from "@/components/shop/GearShelves";

// Storefront data is fetched per request from the backend (falls back to design
// stubs when the API is unavailable), so render this route dynamically.
export const dynamic = "force-dynamic";

export default async function Home() {
  const shelves = await getGearShelves();

  return (
    <>
      {/* Mobile composition (< lg): 430px shell, the hero from the very top (only a floating menu button), no tab bar */}
      <div className="lg:hidden">
        <Shell tabBar={false} heroTop>
          <HeroExperience />
          <FlightLog />
          <GearShelves {...shelves} />
          <Marquee />
          <HelmetDrop />
          <StoryBand />
          <AssuranceStrip />
        </Shell>
      </div>

      {/* Desktop composition (≥ lg): wide hero from the very top (the nav arrives when it ends), filterable grid */}
      <div className="dk hidden lg:block">
        <DesktopHeader afterHero />
        <HeroExperience />
        <FlightLog />
        <GearShelves {...shelves} />
        <Marquee items={newsTicker} label="Store news" />
        <DesktopStory />
        <DesktopFooter />
      </div>

      <Reveal />
    </>
  );
}
