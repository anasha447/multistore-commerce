import Image from "next/image";
import { StarIcon } from "@/components/ui/icons";

// What customers say: three customers, their photo, stars and a line in their words (from the old client's review.jsx;
// photos in public/brand). Shown on the home page before the footer and on every product page under the culture band.
// `footerOverlap` leaves room for the home page's footer, which is pulled up over the section before it.
const reviews = [
  {
    name: "Amit Sharma",
    photo: "/brand/custmer1.webp",
    stars: 5,
    review: "Matessa mate with masala became my favorite ritual drink every morning.",
  },
  {
    name: "Ghoro Vishal",
    photo: "/brand/customer3.webp",
    stars: 5,
    review: "Love the refreshing taste of mate and Indian spices together.",
  },
  {
    name: "Rahul Mehta",
    photo: "/brand/customer2.webp",
    stars: 4,
    review: "Great for work sessions, keeps me focused.",
  },
];

export function CustomerReviews({ footerOverlap = false }: { footerOverlap?: boolean }) {
  return (
    <section
      aria-labelledby="customer-reviews-title"
      className="bg-[#F9F7F3]"
      style={{ paddingBottom: footerOverlap ? "calc(100vw * 130 / 1440 + 56px)" : undefined }}
    >
      <div className="mx-auto max-w-[1200px] px-5 py-14 nav:px-8 nav:py-20">
        <div className="mb-10 text-center nav:mb-14">
          <span aria-hidden="true" className="mx-auto mb-5 block h-[3px] w-14 rounded-full bg-orange" />
          <h2
            id="customer-reviews-title"
            className="font-heading font-bold text-darkgreen [font-size:clamp(30px,3.6vw,48px)] leading-[1.14]"
          >
            Customers Reviews
          </h2>
          <p className="mx-auto mt-3 max-w-[46ch] font-body text-[15px] text-gray-600 nav:text-base">
            Real people, real mornings, one gourd at a time.
          </p>
        </div>

        <ul className="grid grid-cols-1 gap-6 md:grid-cols-3 nav:gap-8">
          {reviews.map((r) => (
            <li
              key={r.name}
              className="group flex flex-col overflow-hidden rounded-[1.5rem] bg-white shadow-[0_24px_50px_-30px_rgba(31,45,25,0.45)] ring-1 ring-darkgreen/5 transition-transform duration-300 hover:-translate-y-1"
            >
              <div className="relative aspect-[4/5] w-full overflow-hidden">
                <Image
                  src={r.photo}
                  alt={r.name}
                  fill
                  sizes="(max-width: 768px) 100vw, 33vw"
                  className="object-cover transition-transform duration-500 group-hover:scale-[1.04]"
                />
              </div>
              <figure className="flex flex-1 flex-col px-6 pb-7 pt-6">
                <div className="flex gap-0.5" role="img" aria-label={`${r.stars} out of 5 stars`}>
                  {Array.from({ length: 5 }).map((_, i) => (
                    <span key={i} className={i < r.stars ? "text-orange" : "text-gray-300"}>
                      <StarIcon size={18} filled={i < r.stars} />
                    </span>
                  ))}
                </div>
                <blockquote className="mt-4 flex-1 font-body text-[15px] leading-relaxed text-gray-700">
                  &ldquo;{r.review}&rdquo;
                </blockquote>
                <figcaption className="mt-5 font-heading text-lg font-bold text-darkgreen">{r.name}</figcaption>
              </figure>
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}
