package com.ecommerce.store.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	@Query("select c from Category c where c.active order by c.displayOrder, c.name")
	List<Category> findActive();

	@Query("select c from Category c where c.active and c.parentId is null order by c.displayOrder, c.name")
	List<Category> findActiveTopLevel();

	@Query("select c from Category c where c.active and c.parentId = :parentId order by c.displayOrder, c.name")
	List<Category> findActiveChildren(Long parentId);

	boolean existsBySlugAndIdNot(String slug, Long id);

	boolean existsBySlug(String slug);

	@Query("select c.parentId from Category c where c.id = :id")
	Long findParentId(Long id);

	/** The category and every category above it, nearest first. The tree has no loops (lockTree). */
	@Query(nativeQuery = true, value = """
			with recursive path (id, parent_id, depth) as (
			    select id, parent_id, 0 from categories where id = :id
			    union all
			    select c.id, c.parent_id, p.depth + 1 from categories c join path p on c.id = p.parent_id)
			select id from path order by depth""")
	List<Long> findPath(Long id);

	/** Moves in the tree wait for each other until commit, so two moves cannot close a loop together. */
	@Query(nativeQuery = true, value = "select 1 from (select pg_advisory_xact_lock(7311001)) tree")
	int lockTree();

}
