// The flight log: the founder's two seasons in the air, in the order he chose (photo1 … photo6, the certificate last).
// He flew in April 2024 and came back in March 2025; every stop is dated in one of those two months.
// No places or heights are given on purpose: only what really happened.

export interface FlightStop {
  src: string;
  width: number;
  height: number;
  date: string;
  title: string;
  line: string;
  alt: string;
  /** a stamp that lands on the photo when it is the current stop */
  stamp?: string;
}

export const FLIGHT_STOPS: FlightStop[] = [
  {
    src: "/flight/flight-01.webp",
    width: 960,
    height: 1280,
    date: "Apr 2024",
    title: "The climb",
    line: "Helmet on, radio checked. Nobody flies without walking up first.",
    alt: "The founder in a flying helmet and sunglasses, a radio on his chest, green hills behind him",
  },
  {
    src: "/flight/flight-02.webp",
    width: 1280,
    height: 960,
    date: "Apr 2024",
    title: "The edge",
    line: "Arms out at launch, the whole valley under my boots.",
    alt: "The founder from behind with his arms spread wide on a grassy launch ridge above a hazy valley",
  },
  {
    src: "/flight/flight-03.webp",
    width: 540,
    height: 726,
    date: "Apr 2024",
    title: "First air",
    line: "Feet off the ground. Other wings in the sky beside me.",
    alt: "A close selfie of the founder in a helmet and sunglasses, a yellow paraglider in the blue sky behind",
  },
  {
    src: "/flight/flight-04.webp",
    width: 960,
    height: 1280,
    date: "Mar 2025",
    title: "Back for more",
    line: "A year on, the wing in my hands again.",
    alt: "The founder on the take-off field gathering a red and white paraglider wing in his arms",
  },
  {
    src: "/flight/flight-05.webp",
    width: 1195,
    height: 1600,
    date: "Mar 2025",
    title: "The dose",
    line: "Between flights, the feeling got a name. Then a shirt.",
    alt: "The founder sitting on white steps in an Adventure Dose t-shirt, a paraglider in the sky behind him",
  },
  {
    src: "/flight/flight-06.webp",
    width: 575,
    height: 1280,
    date: "Mar 2025",
    title: "The next line",
    line: "On the ridge, already pointing at the next one.",
    alt: "The founder on a rocky ridge with his flying bag, pointing out over the clouds",
  },
  {
    src: "/flight/flight-07.webp",
    width: 577,
    height: 881,
    date: "Mar 2025",
    title: "Licensed to fly",
    line: "Signed and certified. The dose became a discipline.",
    alt: "The founder holding his paragliding certificate with his instructors on the landing field",
    stamp: "Licensed to fly",
  },
];

export const FLIGHT_COPY = {
  eyebrow: "Flight log · Apr 2024 / Mar 2025",
  headline: ["Every drop", "starts with a climb."],
  intro: "Two seasons in the air. Seven moments that turned into a brand.",
  quote: "Everything we make has been up there with me first.",
  signatureLabel: "The founder's signature",
};
