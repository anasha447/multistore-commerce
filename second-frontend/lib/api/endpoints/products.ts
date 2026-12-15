// Products (API.md §4.3). Public reads; staff create/update/delete (soft).
import { http } from '../http';
import type { Page, PageParams } from '@/lib/types/common';
import type { ProductRequest, ProductResponse } from '@/lib/types/catalog';

export type ProductListParams = PageParams & {
  categoryId?: number;
  /** With categoryId: its active subcategories' products too, at any depth (ADR-0023). */
  includeSubcategories?: boolean;
};

/** Pages a visitor can really turn to are kept for everybody. Later ones are asked for each time: the cache never
 *  drops an entry, and a visitor can ask for any page number. */
const SHARED_PAGES = 20;

export const productsApi = {
  list: (params?: ProductListParams) =>
    http.get<Page<ProductResponse>>('/api/products', {
      query: params,
      auth: false,
      shared: (params?.page ?? 0) < SHARED_PAGES,
    }),

  get: (id: number) => http.get<ProductResponse>(`/api/products/${id}`, { auth: false, shared: true }),

  getBySlug: (slug: string) =>
    http.get<ProductResponse>(`/api/products/slug/${encodeURIComponent(slug)}`, { auth: false, shared: true }),

  // ---- staff ----
  create: (body: ProductRequest) => http.post<ProductResponse>('/api/products', body),

  update: (id: number, body: ProductRequest) =>
    http.put<ProductResponse>(`/api/products/${id}`, body),

  remove: (id: number) => http.del<void>(`/api/products/${id}`),
};
