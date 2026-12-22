package com.ecommerce.store.repository.catalog;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.catalog.Category;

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

	/** The category and every active category below it, at any depth. The tree has no loops (lockTree). */
	@Query(nativeQuery = true, value = """
			with recursive tree (id) as (
			    select id from categories where id = :id
			    union all
			    select c.id from categories c join tree t on c.parent_id = t.id where c.active)
			select id from tree""")
	List<Long> findSubtree(Long id);

	/** For each category: itself and every category above it, as (start, id) rows. */
	@Query(nativeQuery = true, value = """
			with recursive path (start, id, parent_id) as (
			    select id, id, parent_id from categories where id in (:ids)
			    union all
			    select p.start, c.id, c.parent_id from categories c join path p on c.id = p.parent_id)
			select start, id from path""")
	List<PathStep> findPaths(Collection<Long> ids);

	interface PathStep {

		Long getStart();

		Long getId();

	}

	/** Moves in the tree wait for each other until commit, so two moves cannot close a loop together. */
	@Query(nativeQuery = true, value = "select 1 from (select pg_advisory_xact_lock(7311001)) tree")
	int lockTree();

}
