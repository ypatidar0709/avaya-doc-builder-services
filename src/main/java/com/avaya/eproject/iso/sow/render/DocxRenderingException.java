package com.avaya.eproject.iso.sow.render;

/** Raised when the docx4j render pipeline fails (legacy {@code logHtml(e)} + rethrow). */
public class DocxRenderingException extends RuntimeException {

    public DocxRenderingException(String message, Throwable cause) {
        super(message, cause);
    }
}
