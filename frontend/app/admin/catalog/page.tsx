import { CatalogView } from "@/components/admin/CatalogView";
import { getAdminCatalog, type CatalogStatus } from "@/lib/server/adminCatalog";

export const dynamic = "force-dynamic";

export default async function AdminCatalogPage({
  searchParams,
}: {
  searchParams: Promise<{ category?: string; status?: string }>;
}) {
  const { category, status } = await searchParams;
  const categoryId = category && /^\d+$/.test(category) ? Number(category) : undefined;
  const wanted: CatalogStatus = status === "active" || status === "inactive" ? status : "all";
  const data = await getAdminCatalog(categoryId, wanted);
  return <CatalogView data={data} />;
}
