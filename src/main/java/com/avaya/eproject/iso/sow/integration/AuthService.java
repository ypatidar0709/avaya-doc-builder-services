package com.avaya.eproject.iso.sow.integration;

import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * AUTH-only writes: {@code SaveASDSSAuthInfo} (auth linkage on ASD_SS_SOW_REQUEST) and
 * {@code MaybeCreateASDSSTaskRequest} (conditional task/PSN request). Run inside the AUTH transaction.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Legacy {@code saveAuthInfo(id, attachmentid)} → SaveASDSSAuthInfo. */
    public void saveAuthInfo(long objectId, String configId, Long attachmentObjectId) {
        // TODO(port): SaveASDSSAuthInfo(objectid, configid, fa_oid).
        log.info("saveAuthInfo id={} configId={} faOid={}", objectId, configId, attachmentObjectId);
    }

    /** Legacy {@code maybeCreateRequest(rec)} → MaybeCreateASDSSTaskRequest. */
    public void maybeCreateTaskRequest(AsdSsSowRequest rec) {
        // TODO(port): MaybeCreateASDSSTaskRequest(rec).
        log.info("maybeCreateTaskRequest id={}", rec.getObjectId());
    }
}
