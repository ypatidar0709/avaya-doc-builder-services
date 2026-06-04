package com.avaya.eproject.iso.sow.lifecycle;

import com.avaya.eproject.iso.sow.api.RequestResultDto;
import org.springframework.stereotype.Component;

import java.sql.SQLException;

/**
 * Ports asdsscommon.handleError: unwrap to the root cause; for {@link SQLException} use the Oracle
 * error code and the first line of the message; otherwise {@code code 1}. Message is capped at 1024
 * by {@link RequestResultDto}.
 */
@Component
public class SqlErrorTranslator {

    public RequestResultDto translate(long sowId, Throwable error) {
        Throwable cause = rootCause(error);
        if (cause instanceof SQLException sqlException) {
            int code = sqlException.getErrorCode();
            String msg = firstLine(sqlException.getMessage());
            return new RequestResultDto(code == 0 ? RequestResultDto.BUSINESS_ERROR : code, msg, sowId);
        }
        String msg = cause != null ? cause.toString() : error.toString();
        return new RequestResultDto(RequestResultDto.BUSINESS_ERROR, msg, sowId);
    }

    private Throwable rootCause(Throwable e) {
        Throwable cur = e;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur;
    }

    private String firstLine(String message) {
        if (message == null) {
            return "";
        }
        String trimmed = message.trim();
        int nl = trimmed.indexOf('\n');
        return nl > 0 ? trimmed.substring(0, nl) : trimmed;
    }
}
