// The flight log: the founder's two seasons in the air, in the order he chose (photo1 … photo6, the certificate last).
// No dates, places or heights are given on purpose: only what really happened.

export interface FlightStop {
  src: string;
  width: number;
  height: number;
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
    title: "The climb",
    line: "Helmet on, radio checked. Nobody flies without walking up first.",
    alt: "The founder in a flying helmet and sunglasses, a radio on his chest, green hills behind him",
  },
  {
    src: "/flight/flight-02.webp",
    width: 572,
    height: 627,
    title: "The edge",
    line: "A few running steps, the wing fills overhead, and the ground runs out.",
    alt: "The founder running down a grassy launch field as a red paraglider wing fills above him",
  },
  {
    src: "/flight/flight-03.webp",
    width: 540,
    height: 726,
    title: "First air",
    line: "Feet off the ground. Other wings in the sky beside me.",
    alt: "A close selfie of the founder in a helmet and sunglasses, a yellow paraglider in the blue sky behind",
  },
  {
    src: "/flight/flight-04.webp",
    width: 960,
    height: 1280,
    title: "Back for more",
    line: "One flight was never going to be enough.",
    alt: "The founder on the take-off field gathering a red and white paraglider wing in his arms",
  },
  {
    src: "/flight/flight-05.webp",
    width: 1195,
    height: 1600,
    title: "The dose",
    line: "Between flights, the feeling got a name. Then a shirt.",
    alt: "The founder sitting on white steps in an Adventure Dose t-shirt, a paraglider in the sky behind him",
  },
  {
    src: "/flight/flight-06.webp",
    width: 960,
    height: 1195,
    title: "The next line",
    line: "On the ridge, already pointing at the next one.",
    alt: "The founder on a rocky ridge with his flying bag, pointing out over the valley",
  },
  {
    src: "/flight/flight-07.webp",
    width: 577,
    height: 881,
    title: "Licensed to fly",
    line: "Signed and certified. The dose became a discipline.",
    alt: "The founder holding his paragliding certificate with his instructors on the landing field",
    stamp: "Licensed to fly",
  },
];

export const FLIGHT_COPY = {
  quote: "Every journey leaves a mark, we turn those marks into printed art.",
  signatureLabel: "The founder's signature",
};
