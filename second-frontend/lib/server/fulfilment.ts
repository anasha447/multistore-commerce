// Print on demand page (ADR-0024): products and how many of their variants Qikink makes. ADMIN only.
import { serverGet } from "./session";
import type { FulfilmentProductResponse, Page } from "@/lib/api";

export type PodFilter = "all" | "todo" | "done";

export interface PodProducts {
  items: FulfilmentProductResponse[];
  total: number;
  page: number;
  totalPages: number;
  size: number;
}

export const POD_PAGE_SIZE = 20;

export async function getPodProducts(opts: { filter: PodFilter; search?: string; page: number }): Promise<PodProducts | null> {
  const qs = new URLSearchParams({ page: String(opts.page), size: String(POD_PAGE_SIZE) });
  if (opts.filter !== "all") qs.set("complete", String(opts.filter === "done"));
  if (opts.search) qs.set("search", opts.search);
  const data = await serverGet<Page<FulfilmentProductResponse>>(`/api/fulfilment/products?${qs}`);
  if (!data) return null;
  return {
    items: data.content,
    total: data.page.totalElements,
    page: data.page.number,
    totalPages: data.page.totalPages,
    size: POD_PAGE_SIZE,
  };
}

/** Linked variant counts by product id, for the POD tag in the catalog; empty for a manager or with Qikink off. */
export async function getPodLinkCounts(): Promise<Map<number, number>> {
  const data = await serverGet<Page<FulfilmentProductResponse>>("/api/fulfilment/products?size=2000");
  return new Map((data?.content ?? []).filter((p) => p.linked > 0).map((p) => [p.productId, p.linked]));
}
