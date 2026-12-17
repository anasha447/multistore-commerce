"use server";

// Switching a category or a page in the home gear grid: one call to this server, which reads the public
// catalog (shared cache) and answers the tiles. The browser never assembles a page from many API calls.
import { getGearCategories, getGearPage, type GearPage } from "./catalog";

/** Tiles per page on the home grid: two rows of four on a computer, four rows of two on a phone. */
const HOME_PAGE_SIZE = 8;

/** Anybody can call this with anything, so it answers only for a category the store has and a page that category has. */
export async function loadHomeGearPage(categoryId: number, page: number): Promise<GearPage> {
  const category = (await getGearCategories()).find((c) => c.id === categoryId);
  if (!category || !Number.isInteger(page) || page < 0) {
    return { items: [], page: 0, totalPages: 0, total: 0 };
  }
  const first = await getGearPage({ categoryId, page: 0, size: HOME_PAGE_SIZE });
  if (page === 0) return first;
  if (page >= first.totalPages) return { items: [], page: 0, totalPages: 0, total: 0 };
  return getGearPage({ categoryId, page, size: HOME_PAGE_SIZE });
}
