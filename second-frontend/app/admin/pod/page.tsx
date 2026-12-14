import { redirect } from "next/navigation";
import { PodView } from "@/components/admin/PodView";
import { getCurrentUser } from "@/lib/server/session";
import { getPodProducts, type PodFilter } from "@/lib/server/fulfilment";

export const dynamic = "force-dynamic";

export default async function AdminPodPage({
  searchParams,
}: {
  searchParams: Promise<{ show?: string; q?: string; page?: string }>;
}) {
  const { show, q, page } = await searchParams;
  const user = await getCurrentUser();
  if (!user) redirect("/login?next=/admin/pod");
  if (!user.roles.includes("ADMIN")) redirect("/admin"); // a wrong link sends a real order to Qikink: ADMIN only

  const filter: PodFilter = show === "todo" || show === "done" ? show : "all";
  const search = q?.trim().slice(0, 100) || undefined;
  const pageNum = page && /^\d+$/.test(page) ? Number(page) : 0;
  const data = await getPodProducts({ filter, search, page: pageNum });

  return <PodView data={data} filter={filter} search={search ?? ""} />;
}
