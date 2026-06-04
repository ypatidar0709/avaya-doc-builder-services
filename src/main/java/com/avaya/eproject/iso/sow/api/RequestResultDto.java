package com.avaya.eproject.iso.sow.api;

/**
 * Mirrors the legacy result-code contract written back to {@code ASD_SS_SOW_REQUEST.CODE/MESSAGE}
 * (asdsscommon.setResponse). The upstream avaya-asd-web-services polls these values.
 *
 * <ul>
 *   <li>{@code code == 0} → success</li>
 *   <li>{@code code == 1} → import/validation/business error (message = first import error)</li>
 *   <li>{@code code > 1}  → Oracle SQL error code (handleError)</li>
 * </ul>
 *
 * @param code    result code (0 success / 1 business error / Oracle code)
 * @param message human-readable message, truncated to 1024 chars (legacy cap)
 * @param sowId   the ASD_SS_SOW_REQUEST.OBJECTID that was processed
 */
public record RequestResultDto(int code, String message, Long sowId) {

    public static final int SUCCESS = 0;
    public static final int BUSINESS_ERROR = 1;
    private static final int MAX_MESSAGE = 1024;

    public RequestResultDto {
        if (message != null && message.length() > MAX_MESSAGE) {
            message = message.substring(0, MAX_MESSAGE);
        }
    }

    public static RequestResultDto success(long sowId) {
        return new RequestResultDto(SUCCESS, "success", sowId);
    }

    public static RequestResultDto businessError(long sowId, String message) {
        return new RequestResultDto(BUSINESS_ERROR, message, sowId);
    }

    public boolean isSuccess() {
        return code == SUCCESS;
    }
}
