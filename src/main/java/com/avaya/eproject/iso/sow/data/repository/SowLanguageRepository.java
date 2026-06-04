package com.avaya.eproject.iso.sow.data.repository;

import com.avaya.eproject.iso.sow.data.entity.SowLanguage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Replaces {@code project.configurator.SOWLanguageSelect} / {@code GetTranslatedHeader}. */
@Repository
public interface SowLanguageRepository extends JpaRepository<SowLanguage, Long> {

    List<SowLanguage> findByLanguage(String language);
}
