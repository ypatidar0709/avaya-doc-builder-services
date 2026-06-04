package com.avaya.eproject.iso.sow.data.repository;

import com.avaya.eproject.iso.sow.data.entity.ContentFragment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Replaces the CONTENT family of legacy statements:
 * {@code ContentSelectUnique[/Master/BSD]}, {@code ContentSectionOrderSelect[/BSD]},
 * {@code ContentOrderLinkidSelectByContentName}, {@code ContentSelectUniqueMasterRules}.
 *
 * <p>The legacy ordering computes a dotted {@code sequence} per fragment and sorts ascending;
 * {@code DocumentContentService} performs that sort after fetch.
 */
@Repository
public interface ContentRepository extends JpaRepository<ContentFragment, Long> {

    /** ContentSelectUnique — the unique fragment(s) for a content-order link in a language. */
    List<ContentFragment> findByContentOrderLinkIdAndLanguage(Long contentOrderLinkId, String language);

    /** ContentOrderLinkidSelectByContentName — resolve legacy content by name. */
    List<ContentFragment> findByNameAndLanguage(String name, String language);
}
