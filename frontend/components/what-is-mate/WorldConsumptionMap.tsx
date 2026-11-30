"use client";

// "Yerba Mate Consumption Map" (design: src/world-map.jsx) rebuilt with d3-geo +
// topojson-client (no react-simple-maps — React 19 peer). Countries are tinted by a
// consumption value; India is highlighted orange.
//
// A mouse shows a country's flag and story while hovering. A tap (phone, tablet) opens it and
// keeps it open; a tap anywhere else, scrolling the page or Escape closes it. Before, a tap
// also fired the mouse-leave a phone sends right after, so the card vanished in milliseconds
// (ADR-0016, seventh amendment). The card is kept inside the screen on any width.

import { useEffect, useMemo, useState, type PointerEvent as ReactPointerEvent } from "react";
import { geoNaturalEarth1, geoPath } from "d3-geo";
import { scaleLinear } from "d3-scale";
import { feature } from "topojson-client";
import type { Topology, GeometryCollection } from "topojson-specification";
import type { FeatureCollection, Geometry } from "geojson";
import world from "@/lib/data/countries-110m.json";

interface CountryProps {
  name: string;
}

const COUNTRY_DATA: Record<string, { value: number; story: string; color?: string }> = {
  ARG: { value: 199, story: "Mate is the national drink of Argentina." },
  BRA: { value: 120, story: "Brazil enjoys chimarrão." },
  URY: { value: 190, story: "Uruguay has one of the highest per-capita consumptions." },
  PRY: { value: 160, story: "Paraguay drinks tereré in summer." },
  SYR: { value: 150, story: "Imported by immigrant communities, now part of Syrian tea culture." },
  BOL: { value: 180, story: "Bolivia drinks mate for both culture and health." },
  CHL: { value: 150, story: "Chile has a strong mate culture." },
  USA: { value: 30, story: "Mate is trendy in US wellness circles." },
  ESP: { value: 60, story: "Spain is the largest importer in Europe." },
  ITA: { value: 30, story: "Mate is imported for health-conscious consumers." },
  DEU: { value: 50, story: "Germany has a growing interest in mate." },
  ARE: { value: 40, story: "The UAE enjoys mate as a trendy beverage." },
  COL: { value: 60, story: "Colombia has a small but growing mate market." },
  LBN: { value: 100, story: "Lebanon has a unique blend of mate with local herbs." },
  GBR: { value: 25, story: "In the UK, mate is niche but growing among herbal-tea enthusiasts." },
  IND: {
    value: 15,
    story: "India is discovering yerba mate — the magic of spices as a healthy alternative to tea and coffee.",
    color: "#F26323",
  },
};

const ID_TO_ISO: Record<string, string> = {
  "032": "ARG", "068": "BOL", "076": "BRA", "152": "CHL", "600": "PRY",
  "760": "SYR", "858": "URY", "840": "USA", "724": "ESP", "380": "ITA",
  "276": "DEU", "784": "ARE", "170": "COL", "422": "LBN", "356": "IND", "826": "GBR",
};
const ISO_TO_2: Record<string, string> = {
  ARG: "ar", BRA: "br", URY: "uy", PRY: "py", SYR: "sy", BOL: "bo", CHL: "cl", USA: "us",
  ESP: "es", ITA: "it", DEU: "de", ARE: "ae", COL: "co", LBN: "lb", IND: "in", GBR: "gb",
};

const WIDTH = 980;
const HEIGHT = 520;
const CARD_W = 280;

type Tip = { name: string; story: string | null; flag: string | null; x: number; y: number; pinned: boolean };

export function WorldConsumptionMap() {
  const [tip, setTip] = useState<Tip | null>(null);

  const { features, path } = useMemo(() => {
    const topo = world as unknown as Topology<{ countries: GeometryCollection<CountryProps> }>;
    const fc = feature(topo, topo.objects.countries) as FeatureCollection<Geometry, CountryProps>;
    const projection = geoNaturalEarth1().fitSize([WIDTH, HEIGHT], fc);
    return { features: fc.features, path: geoPath(projection) };
  }, []);

  const scale = useMemo(() => scaleLinear<string>().domain([0, 200]).range(["#7A9D3E", "#2F3B28"]), []);

  const fillFor = (id: string | number | undefined): string => {
    const iso = ID_TO_ISO[String(id)];
    const data = iso ? COUNTRY_DATA[iso] : undefined;
    if (data?.color) return data.color;
    return data ? scale(data.value) : "#F3EAD0";
  };

  const tipFor = (f: (typeof features)[number], x: number, y: number, pinned: boolean): Tip => {
    const iso = ID_TO_ISO[String(f.id)];
    return {
      name: f.properties.name,
      story: (iso && COUNTRY_DATA[iso]?.story) || null,
      flag: iso ? `https://flagcdn.com/w40/${ISO_TO_2[iso]}.webp` : null,
      x,
      y,
      pinned,
    };
  };

  // An open card closes on a tap or click anywhere but a country, on scrolling the page, and on Escape.
  useEffect(() => {
    if (!tip?.pinned) return;
    const close = () => setTip(null);
    const onDown = (e: PointerEvent) => {
      if (!(e.target as Element | null)?.closest?.("[data-map-country]")) close();
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") close();
    };
    // a real scroll, not the last pixels of a momentum scroll or the address bar sliding away
    const openedAt = window.scrollY;
    const onScroll = () => {
      if (Math.abs(window.scrollY - openedAt) > 24) close();
    };
    document.addEventListener("pointerdown", onDown);
    window.addEventListener("scroll", onScroll, { passive: true });
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("pointerdown", onDown);
      window.removeEventListener("scroll", onScroll);
      document.removeEventListener("keydown", onKey);
    };
  }, [tip?.pinned]);

  const isMouse = (e: ReactPointerEvent) => e.pointerType === "mouse";

  // Inside the screen, on any width: beside the pointer when there is room, else above or below it.
  const cardLeft = (x: number) =>
    typeof window === "undefined" ? x : Math.max(8, Math.min(x + 14, window.innerWidth - CARD_W - 8));
  const cardTop = (y: number) =>
    typeof window === "undefined" ? y : y + 150 > window.innerHeight ? Math.max(8, y - 130) : y + 14;

  return (
    <section className="relative w-full overflow-hidden bg-white py-8">
      <div className="relative mx-auto max-w-6xl px-4">
        <svg
            viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
            className="h-auto w-full"
            role="img"
            aria-label="World map shaded by yerba mate consumption"
          >
            {features.map((f, i) => (
              <path
                key={i}
                data-map-country=""
                d={path(f) ?? undefined}
                fill={fillFor(f.id)}
                stroke="#FFFFFF"
                strokeWidth={0.5}
                className="cursor-pointer transition-[fill] duration-300 hover:fill-craemy"
                onPointerEnter={(e) => {
                  if (isMouse(e)) setTip((p) => (p?.pinned ? p : tipFor(f, e.clientX, e.clientY, false)));
                }}
                onPointerMove={(e) => {
                  if (isMouse(e)) setTip((p) => (p && !p.pinned ? { ...p, x: e.clientX, y: e.clientY } : p));
                }}
                onPointerLeave={(e) => {
                  if (isMouse(e)) setTip((p) => (p?.pinned ? p : null));
                }}
                onClick={(e) => {
                  // a mouse already sees the card while hovering; a tap opens it until the next tap or scroll
                  if ((e.nativeEvent as PointerEvent).pointerType === "mouse") return;
                  setTip(tipFor(f, e.clientX, e.clientY, true));
                }}
              />
            ))}
          </svg>
      </div>

      {tip && (
        <div
          role="status"
          className="pointer-events-none fixed z-50 rounded-lg border border-gray-200 bg-white p-3 shadow-xl"
          style={{ left: cardLeft(tip.x), top: cardTop(tip.y), width: CARD_W }}
        >
          <div className="mb-1 flex items-center gap-2">
            {tip.flag && (
              // eslint-disable-next-line @next/next/no-img-element
              <img src={tip.flag} alt="" className="h-4 w-6 rounded-sm object-cover shadow-sm" />
            )}
            <strong className="font-body text-sm font-bold text-darkgreen">{tip.name}</strong>
          </div>
          {tip.story && <p className="font-body text-[13px] leading-snug text-gray-600">{tip.story}</p>}
        </div>
      )}
    </section>
  );
}
