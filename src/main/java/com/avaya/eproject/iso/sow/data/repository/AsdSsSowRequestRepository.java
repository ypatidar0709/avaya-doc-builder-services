package com.avaya.eproject.iso.sow.data.repository;

import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Replaces the legacy named statements that all target {@code ASD_SS_SOW_REQUEST}:
 * <ul>
 *   <li>{@code GetASD{type}Request} → {@link #findById(Object)}</li>
 *   <li>{@code Set{type}RequestResultCode} → set CODE/MESSAGE + {@code save}</li>
 *   <li>{@code ASD{type}RequestUpdate} → set DOCUMENT + {@code save}</li>
 * </ul>
 * Because all three legacy statements wrote the same row, a single JPA repository covers them;
 * the type-discrimination the legacy needed (statement name per type) is no longer required.
 */
@Repository
public interface AsdSsSowRequestRepository extends JpaRepository<AsdSsSowRequest, Long> {
}
