// Print on demand links (ADR-0024). ADMIN only; 404 where Qikink is off.
import { http } from '../http';
import type { FulfilmentSkuRequest, FulfilmentVariantResponse } from '@/lib/types/fulfilment';

export const fulfilmentApi = {
  /** The product's active variants with both SKUs. */
  variants: (productId: number) =>
    http.get<FulfilmentVariantResponse[]>(`/api/fulfilment/products/${productId}`),

  /** Links the variant to a Qikink SKU, or changes the link. */
  link: (variantId: number, body: FulfilmentSkuRequest) =>
    http.put<FulfilmentVariantResponse>(`/api/variants/${variantId}/fulfilment`, body),

  /** We ship the variant ourselves from now on. */
  unlink: (variantId: number) => http.del<void>(`/api/variants/${variantId}/fulfilment`),
};
