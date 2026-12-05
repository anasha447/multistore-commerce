/* eslint-disable @next/next/no-img-element */
import Link from "next/link";
import { TopBar } from "@/components/layout/TopBar";
import { Footer } from "@/components/layout/Footer";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { AboutReveal } from "@/components/about/AboutReveal";
import { getGearCategories, type GearCategory } from "@/lib/server/catalog";
import "@/components/about/about.css";

// Who we are, told by the founder in four short chapters, each with one of his own photos: the rider, why the gear
// exists, the three things it comes from, and the manifesto on a full-width photo from the road, signed. Then the
// store's own shelves, in staff's order. Nothing here claims what we cannot show.
export const dynamic = "force-dynamic";
export const metadata = { title: "About — Adventure Dose" };

const DISCIPLINES = [
  {
    name: "The Ground",
    what: "Motorcycle touring",
    line: "Long miles, changing weather, and roads that turn to dirt, then rock.",
  },
  {
    name: "The Sky",
    what: "Paragliding",
    line: "The view from above the ridges, where the land below becomes a map.",
  },
  {
    name: "The Studio",
    what: "Design",
    line: "Where the road and the air become fabric, carbon and graphics. We map real terrain onto every pattern, so each piece carries the journey.",
  },
];

/** A photo in its frame; it opens from the bottom when it reaches the screen. */
function Photo({ src, width, height, alt }: { src: string; width: number; height: number; alt: string }) {
  return (
    <div className="ab-photo" data-reveal>
      <img src={src} width={width} height={height} alt={alt} loading="lazy" decoding="async" />
    </div>
  );
}

/** A chapter's number and title. */
function Head({ n, title, id }: { n: string; title: string; id: string }) {
  return (
    <header className="ab-ch-head" data-reveal>
      <span className="ab-ch-num" aria-hidden="true">
        {n}
      </span>
      <span className="ab-kicker">{`Chapter ${n}`}</span>
      <h2 id={id} className="ab-h2">
        {title}
      </h2>
    </header>
  );
}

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
    <AboutReveal>
      <div className="ab">
        <section className="ab-hero">
          <span className="ab-kicker" data-reveal>
            {"// About Adventure Dose"}
          </span>
          <h1 className="ab-title" data-reveal>
            <span>Built in the air</span>
            <span>
              and on the <em>road.</em>
            </span>
          </h1>
        </section>

        <section className="ab-ch ab-ch-1" aria-labelledby="ab-ch-1">
          <Photo
            src="/memories/memory4.webp"
            width={960}
            height={1280}
            alt="The founder leaning on a railing above green terraced fields, mountains and cloud behind"
          />
          <div className="ab-ch-text">
            <Head n="01" title="The human & the rider" id="ab-ch-1" />
            <div className="ab-body" data-reveal>
              <p>
                Adventure Dose wasn&apos;t born in a boardroom. It was born on empty mountain passes and on paraglider
                launch ledges.
              </p>
              <p>
                I believe gear should do more than protect you. It should reflect the person inside it. Zip the jacket,
                lock the visor, and the noise of everyday life falls away.
              </p>
              <p className="ab-strong">That moment of focus is what I set out to capture.</p>
            </div>
          </div>
        </section>

        <section className="ab-ch ab-ch-2" aria-labelledby="ab-ch-2">
          <Photo
            src="/about/helmet-selfie.webp"
            width={960}
            height={1280}
            alt="A close selfie of the founder in a flying helmet and mirrored sunglasses, a radio on his chest, green hills below"
          />
          <div className="ab-ch-text">
            <Head n="02" title="From the highways to the highest peaks" id="ab-ch-2" />
            <div className="ab-body" data-reveal>
              <p>
                I couldn&apos;t find gear that spoke the language of the places I wanted to go, so we built it from
                scratch: rugged, minimal, and tied to the terrain.
              </p>
              <p>
                Every seam, matte finish and contour line is drawn from the mountains we explore. Jackets are built for
                highland winds, and helmets are mapped with the ground we ride on.
              </p>
            </div>
            <p className="ab-quote" data-reveal>
              We don&apos;t design for the commute. We design for <em>the drop.</em>
            </p>
          </div>
        </section>

        <section className="ab-ch ab-ch-3" aria-labelledby="ab-ch-3">
          <Photo
            src="/about/ridge.webp"
            width={1125}
            height={1400}
            alt="The founder in a riding jacket on a bare ridge, pointing out over the valley and the far mountains"
          />
          <div className="ab-ch-text">
            <Head n="03" title="The trilogy of the search" id="ab-ch-3" />
            <ol className="ab-trilogy">
              {DISCIPLINES.map((d) => (
                <li key={d.name} data-reveal>
                  <span className="ab-tri-name">{d.name}</span>
                  <span className="ab-tri-what">{d.what}</span>
                  <span className="ab-tri-line">{d.line}</span>
                </li>
              ))}
            </ol>
          </div>
        </section>
      </div>

      <section className="ab-drop" aria-labelledby="ab-ch-4">
        <img
          className="ab-drop-bg"
          src="/about/on-road.webp"
          width={1248}
          height={832}
          alt="The founder in the Adventure Dose helmet adjusting the mirror of his motorcycle on a forest road at golden hour"
          loading="lazy"
          decoding="async"
        />
        <div className="ab-drop-in">
          <span className="ab-kicker" data-reveal>
            Chapter 04
          </span>
          <h2 id="ab-ch-4" className="ab-drop-title" data-reveal>
            Built for <em>the drop.</em>
          </h2>
          <div className="ab-body" data-reveal>
            <p>
              Adventure Dose is more than apparel. It&apos;s for the riders, flyers, seekers and makers who don&apos;t
              just watch the horizon but push toward it, and who find their peace where the ground gets steep.
            </p>
            <p className="ab-strong">This is our obsession. Welcome to the Dose.</p>
          </div>
          <div className="ab-sign" data-reveal>
            <img src="/flight/signature.png" width={888} height={393} alt="" />
            <span>
              <strong>Anas Habib</strong>
              Founder, Adventure Dose
            </span>
          </div>
        </div>
      </section>

      <div className="ab">
        <Shelves categories={categories} />

        <section className="ab-signoff">
          <span className="ab-wing" aria-hidden="true" />
          <p>Every piece has a story. Go write yours.</p>
          <Link className="btn btn-primary" href="/shop">
            Shop the gear
          </Link>
        </section>
      </div>
    </AboutReveal>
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
