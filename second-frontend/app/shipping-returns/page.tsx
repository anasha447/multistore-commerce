import { permanentRedirect } from "next/navigation";

// Shipping & returns now lives on the one fine-print page; old links land on its shipping part.
export default function ShippingReturnsPage() {
  permanentRedirect("/privacy#shipping");
}
