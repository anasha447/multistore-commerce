/* eslint-disable @next/next/no-img-element */
import Link from "next/link";
import { TopBar } from "@/components/layout/TopBar";
import { Footer } from "@/components/layout/Footer";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { AboutReveal } from "@/components/about/AboutReveal";
import "@/components/about/about.css";
import { pageMetadata } from "@/lib/seo";

// Who we are, told by the founder in four short chapters on the dark field: why it began, how the gear is made, the mark
// it carries, and the manifesto on a full-width photo from the road, signed. Then only the footer. Nothing here claims
// what we cannot show.
export const metadata = pageMetadata("About", "Why Adventure Dose exists: the need for one more pass, one more launch. Gear made from the miles and the mountains seen from the sky.", "/about");

const DISCIPLINES = [
  {
    name: "The Road",
    what: "The helmet",
    line: "Long days in the saddle, from tarmac to dirt.",
  },
  {
    name: "The Sky",
    what: "The wings",
    line: "The ridge launch, and nothing but wind.",
  },
  {
    name: "The Map",
    what: "The lines",
    line: "Every mile between, traced into the design.",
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

/** A chapter's number, on its own line above the title, and the title. */
function Head({ n, title, id }: { n: string; title: string; id: string }) {
  return (
    <header className="ab-ch-head" data-reveal>
      <span className="ab-ch-num" aria-hidden="true">
        <b>{n}</b>
      </span>
      <h2 id={id} className="ab-h2">
        {title}
      </h2>
    </header>
  );
}

function About() {
  return (
    <AboutReveal>
      <div className="ab">
        <section className="ab-hero">
          <h1 className="ab-title" data-reveal>
            <span>Chasing altitude.</span>
            <span>
              Covering <em>miles.</em>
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
            <Head n="01" title="The dose I was missing" id="ab-ch-1" />
            <div className="ab-body" data-reveal>
              <p>
                Every ride and every flight left me wanting more. One more pass, one more launch, one more road I
                hadn&apos;t seen yet. Adventure Dose started there, from the need for that extra rush of adrenaline that
                keeps the journey going.
              </p>
              <p className="ab-strong">Ride further. Fly higher. Come back with a story.</p>
            </div>
          </div>
        </section>

        <section className="ab-ch ab-ch-2" aria-labelledby="ab-ch-2">
          <Photo
            src="/about/founder-helmet.webp"
            width={960}
            height={1300}
            alt="The founder in a paragliding harness, checking the strap of an Adventure Dose helmet with orange contour lines"
          />
          <div className="ab-ch-text">
            <Head n="02" title="Made from the miles" id="ab-ch-2" />
            <div className="ab-body" data-reveal>
              <p>
                I couldn&apos;t find gear that felt like the ridges I ride and fly, so I started drawing my own. The
                lines on every helmet come from the miles I&apos;ve covered and the mountains I&apos;ve seen from the
                sky.
              </p>
              <p>Nothing ships until it has been out there with me: through the passes, at launch, in dust and rain.</p>
            </div>
            <p className="ab-quote" data-reveal>
              If I wouldn&apos;t trust it on the <em>ridge,</em> it doesn&apos;t ship.
            </p>
          </div>
        </section>

        <section className="ab-ch ab-ch-3" aria-labelledby="ab-ch-3">
          <Photo
            src="/assets/about.logo.webp"
            width={1503}
            height={1512}
            alt="The Adventure Dose mark: a black helmet with orange-edged wings over a compass, a paraglider and map lines, the name below"
          />
          <div className="ab-ch-text">
            <Head n="03" title="The mark we ride under" id="ab-ch-3" />
            <div className="ab-body" data-reveal>
              <p>One mark, three places. Every piece we make comes from them.</p>
            </div>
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
          <span className="ab-ch-num" aria-hidden="true" data-reveal>
            <b>04</b>
          </span>
          <h2 id="ab-ch-4" className="ab-drop-title" data-reveal>
            Where the road <em>runs out.</em>
          </h2>
          <div className="ab-body" data-reveal>
            <p>
              This gear is for people who keep going when the road ends, and keep climbing when the trail stops.
              Riders, pilots and travellers. People who would rather live it than read about it.
            </p>
            <p className="ab-strong">This is what we love. Welcome to the Dose.</p>
          </div>
          <div className="ab-sign" data-reveal>
            <img src="/flight/signature.png" width={888} height={393} alt="" />
            <span>
              <strong>Anas Habib</strong>
              Founder, Adventure Dose
            </span>
          </div>
          <div className="ab-drop-cta" data-reveal>
            <Link className="btn btn-primary" href="/shop">
              Shop the gear
            </Link>
          </div>
        </div>
      </section>
    </AboutReveal>
  );
}

export default function AboutPage() {
  return (
    <>
      <div className="lg:hidden">
        <div className="shell ab-page">
          <TopBar />
          <About />
          <Footer />
        </div>
      </div>
      <div className="dk hidden lg:block ab-page">
        <DesktopHeader />
        <About />
        <DesktopFooter />
      </div>
    </>
  );
}
