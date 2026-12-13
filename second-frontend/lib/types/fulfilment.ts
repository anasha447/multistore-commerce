// Print on demand (ADR-0024): which variants Qikink makes. Adventure only; ADMIN only.

export interface FulfilmentProductResponse {
  productId: number;
  name: string;
  imageUrl: string | null;
  active: boolean;
  /** Active variants. */
  variants: number;
  /** Active variants with a Qikink SKU. */
  linked: number;
}

export interface FulfilmentVariantResponse {
  variantId: number;
  productId: number;
  sku: string;
  size: string | null;
  color: string | null;
  /** Null when we ship it ourselves. */
  qikinkSku: string | null;
  /** A Qikink catalogue item sent unprinted. */
  plain: boolean;
}

export interface FulfilmentSkuRequest {
  qikinkSku: string;
  plain?: boolean | null;
}
