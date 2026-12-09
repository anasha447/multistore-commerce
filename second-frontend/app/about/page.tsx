import Link from "next/link";
import { TopBar } from "@/components/layout/TopBar";
import { Footer } from "@/components/layout/Footer";
import { TabBar } from "@/components/layout/TabBar";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { AboutRoute, type AboutStop } from "@/components/about/AboutRoute";
import { getGearCategories, type GearCategory } from "@/lib/server/catalog";
import "@/components/about/about.css";

// Who we are, in the light world. The photos are the ones the home page's Flight log does not show, ending on the
// certificate; the shelves are the store's own categories, in staff's order. Nothing here claims what we cannot show.
export const dynamic = "force-dynamic";
export const metadata = { title: "About — Adventure Dose" };

const STOPS: AboutStop[] = [
  {
    src: "/memories/memory1.webp",
    width: 960,
    height: 1280,
    title: "Gear on",
    line: "Helmet strapped, glasses down, the valley waiting. This is where everything we sell gets worn first.",
    alt: "A rider in a grey flying helmet and mirrored sunglasses, a hazy valley behind",
  },
  {
    src: "/memories/memory4.webp",
    width: 960,
    height: 1280,
    title: "Between flights",
    line: "The days on the ground count too. Mountains in every direction, and the next launch already planned.",
    alt: "A rider standing on a railing above green terraced fields, mountains and cloud behind",
  },
  {
    src: "/flight/flight-07.webp",
    width: 577,
    height: 881,
    title: "Signed off",
    line: "Certified by the people who taught us. The dose became a discipline.",
    alt: "Holding a paragliding certificate with the instructors on the landing field",
    stamp: "Licensed to fly",
  },
];

function Shelves({ categories }: { categories: GearCategory[] }) {
  if (categories.length === 0) return null;
  return (
    <section className="ab-shelves" aria-labelledby="ab-shelves-title">
      <span className="ab-kicker">{"// On the shelf"}</span>
      <h2 id="ab-shelves-title" className="ab-h2">
        What we make
      </h2>
      <ul className="ab-shelf-list">
        {categories.map((c) => (
          <li key={c.id}>
            <Link className="ab-shelf" href={`/shop?category=${c.id}`}>
              <span className="ab-shelf-top">
                <span className="ab-shelf-name">{c.name}</span>
                <span className="ab-shelf-count">{c.count > 0 ? `${c.count} ${c.count === 1 ? "piece" : "pieces"}` : "Coming soon"}</span>
              </span>
              {c.description && <span className="ab-shelf-desc">{c.description}</span>}
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

function About({ categories }: { categories: GearCategory[] }) {
  return (
    <div className="ab">
      <section className="ab-hero">
        <span className="ab-kicker">{"// About Adventure Dose"}</span>
        <h1 className="ab-title">
          <span>Built in the air</span>
          <span>
            and on the <em>road.</em>
          </span>
        </h1>
      </section>

      <section className="ab-copy" aria-label="Who we are">
        <p>
          We&apos;re riders and pilots first. Adventure Dose lives where paragliding, long roads on two wheels and
          FPV flying meet.
        </p>
        <p>
          We wear it before we sell it: on launches, mountain passes and long days in the wind. If it doesn&apos;t
          hold up out there, it doesn&apos;t land in the shop. No studio shelves, no stock-photo heroes. Just the gear
          and the places it&apos;s been.
        </p>
      </section>

      <AboutRoute stops={STOPS} />

      <Shelves categories={categories} />

      <p className="ab-aside">
        And yes, you voluntarily opened the About page. That means a lot. Honestly. <em>*helmet tip*</em>
      </p>

      <section className="ab-signoff">
        <span className="ab-wing" aria-hidden="true" />
        <p>Every piece has a story. Go write yours.</p>
        <Link className="btn btn-primary" href="/shop">
          Shop the gear
        </Link>
      </section>
    </div>
  );
}

export default async function AboutPage() {
  const categories = await getGearCategories();
  return (
    <>
      <div className="lg:hidden">
        <div className="shell ab-page" data-quickadd="off">
          <TopBar />
          <About categories={categories} />
          <Footer />
          <TabBar />
        </div>
      </div>
      <div className="dk hidden lg:block ab-page">
        <DesktopHeader />
        <About categories={categories} />
        <DesktopFooter />
      </div>
    </>
  );
}
