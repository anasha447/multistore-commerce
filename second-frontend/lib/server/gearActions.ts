"use server";

// Switching a category or a page in the home gear grid: one call to this server, which reads the public
// catalog (shared cache) and answers the tiles. The browser never assembles a page from many API calls.
import { getGearPage, type GearPage } from "./catalog";

/** Tiles per page on the home grid: two rows of four on a computer, four rows of two on a phone. */
const HOME_PAGE_SIZE = 8;

export async function loadHomeGearPage(categoryId: number, page: number): Promise<GearPage> {
  if (!Number.isSafeInteger(categoryId) || categoryId <= 0 || !Number.isSafeInteger(page) || page < 0 || page > 999) {
    return { items: [], page: 0, totalPages: 0, total: 0 };
  }
  return getGearPage({ categoryId, page, size: HOME_PAGE_SIZE });
}
