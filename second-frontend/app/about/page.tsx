/* eslint-disable @next/next/no-img-element */
import Link from "next/link";
import { TopBar } from "@/components/layout/TopBar";
import { Footer } from "@/components/layout/Footer";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { AboutReveal } from "@/components/about/AboutReveal";
import "@/components/about/about.css";
import { pageMetadata } from "@/lib/seo";

// Who we are, told by the founder in four short chapters on the dark field: the rider, how the gear is made, the mark
// it carries, and the manifesto on a full-width photo from the road, signed. Then only the footer. Nothing here claims
// what we cannot show.
export const metadata = pageMetadata("About", "Why Adventure Dose exists: the need for one more pass, one more launch. Gear made from the miles and the mountains seen from the sky.", "/about");

const DISCIPLINES = [
  {
    name: "The Road",
    what: "Motorcycle touring",
    line: "Long days in the saddle, weather that turns by the hour, and tarmac that gives way to dirt, then rock.",
  },
  {
    name: "The Sky",
    what: "Paragliding",
    line: "Launching off the ridge, where the valley becomes a map and the only sound is the wind in the lines.",
  },
  {
    name: "The Studio",
    what: "Design",
    line: "Where both come home. Real terrain becomes the pattern, so every piece carries the place it came from.",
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
            src="/about/founder-helmet.webp"
            width={960}
            height={1300}
            alt="The founder in a paragliding harness, checking the strap of an Adventure Dose helmet with orange contour lines"
          />
          <div className="ab-ch-text">
            <Head n="02" title="Made from the miles" id="ab-ch-2" />
            <div className="ab-body" data-reveal>
              <p>
                I couldn&apos;t find gear that felt like it belonged on the ridges I ride and fly, so I started drawing
                my own. The contour lines on a helmet are traced from ground I&apos;ve covered. The seams sit where the
                wind actually hits.
              </p>
              <p>
                Nothing leaves the studio until it has been out there with me: on the bike through the passes, in the
                harness at launch, through cold mornings, dust and rain.
              </p>
            </div>
            <p className="ab-quote" data-reveal>
              If I wouldn&apos;t trust it on the <em>ridge,</em> it doesn&apos;t ship.
            </p>
          </div>
        </section>

        <section className="ab-ch ab-ch-3" aria-labelledby="ab-ch-3">
          <Photo
            src="/about/emblem.webp"
            width={1200}
            height={1200}
            alt="The Adventure Dose emblem: a black helmet between two winged arcs, over a compass, a paraglider and map lines"
          />
          <div className="ab-ch-text">
            <Head n="03" title="The mark we ride under" id="ab-ch-3" />
            <div className="ab-body" data-reveal>
              <p>
                The helmet is the road. The wings are the sky. The lines behind them are the maps I draw between the
                two. That is the whole brand in one mark, and every piece is made from the same three places.
              </p>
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
              This is gear for the ones who keep going when the tarmac ends, and keep climbing when the trail does.
              Riders, pilots, wanderers and makers: people who would rather be out there than read about it.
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
